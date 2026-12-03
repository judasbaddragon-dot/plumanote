"""
Ponte entre a Pluma (Kotlin) e o yt-dlp (PlumaNote 1.3).

O yt-dlp NÃO vem dentro do APK: na primeira vez o app baixa o pacote oficial (wheel) do PyPI,
confere o SHA-256 publicado pelo PyPI e guarda no armazenamento privado. O botão
"Atualizar o yt-dlp" dos Ajustes faz o mesmo com a versão mais nova.

Sem ffmpeg: quando o site entrega vídeo e áudio separados (YouTube), cada parte é baixada
num arquivo e o app junta as duas com o MediaMuxer do próprio Android.
"""
import hashlib
import html
import json
import os
import re
import sys
import urllib.request
import zipfile

PYPI = "https://pypi.org/pypi/yt-dlp/json"
UA = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"


class Cancelado(Exception):
    pass


def _preparar(wheel):
    """Coloca o wheel no sys.path. Se outro wheel já estava carregado, descarrega o antigo."""
    for p in [p for p in sys.path if p.endswith(".whl") and p != wheel]:
        sys.path.remove(p)
        for nome in [m for m in sys.modules if m == "yt_dlp" or m.startswith("yt_dlp.")]:
            del sys.modules[nome]
    if wheel not in sys.path:
        sys.path.insert(0, wheel)


def versao(wheel):
    _preparar(wheel)
    from yt_dlp.version import __version__
    return __version__


def wheel_valido(caminho):
    try:
        with zipfile.ZipFile(caminho) as z:
            return "yt_dlp/__init__.py" in z.namelist() and z.testzip() is None
    except Exception:
        return False


def atualizar(pasta, versao_atual=""):
    """Baixa o wheel mais novo do PyPI (se for diferente do atual). Devolve JSON {versao, arquivo, mudou}."""
    os.makedirs(pasta, exist_ok=True)
    req = urllib.request.Request(PYPI, headers={"User-Agent": "PlumaNote"})
    with urllib.request.urlopen(req, timeout=30) as r:
        dados = json.load(r)
    nova = dados["info"]["version"]
    if nova == versao_atual:
        return json.dumps({"versao": nova, "arquivo": "", "mudou": False})
    arq = next(u for u in dados["urls"] if u["packagetype"] == "bdist_wheel" and u["filename"].endswith("py3-none-any.whl"))
    destino = os.path.join(pasta, arq["filename"])
    parcial = destino + ".part"
    h = hashlib.sha256()
    req = urllib.request.Request(arq["url"], headers={"User-Agent": "PlumaNote"})
    with urllib.request.urlopen(req, timeout=60) as r, open(parcial, "wb") as f:
        while True:
            bloco = r.read(256 * 1024)
            if not bloco:
                break
            h.update(bloco)
            f.write(bloco)
    if h.hexdigest() != arq["digests"]["sha256"]:
        os.remove(parcial)
        raise ValueError("SHA-256 do yt-dlp não confere; download descartado")
    if not wheel_valido(parcial):
        os.remove(parcial)
        raise ValueError("pacote do yt-dlp inválido")
    os.replace(parcial, destino)
    return json.dumps({"versao": nova, "arquivo": destino, "mudou": True})


class _Log:
    """Guarda avisos e erros do yt-dlp (para explicar uma falha), sem imprimir nada."""

    def __init__(self):
        self.erros = []

    def debug(self, msg):
        pass

    def info(self, msg):
        pass

    def warning(self, msg):
        pass

    def error(self, msg):
        self.erros.append(str(msg))


def baixar(wheel, url, pasta, formato, cookies, ouvinte):
    """
    Baixa a mídia de [url] para [pasta]. [ouvinte] é um objeto Kotlin com
    progresso(baixado, total) e cancelado(). Devolve JSON com título, site e as partes baixadas.
    """
    _preparar(wheel)
    import yt_dlp

    os.makedirs(pasta, exist_ok=True)
    feitos = []

    def gancho(d):
        if ouvinte.cancelado():
            raise Cancelado()
        if d.get("status") == "downloading":
            total = d.get("total_bytes") or d.get("total_bytes_estimate") or 0
            ouvinte.progresso(int(d.get("downloaded_bytes") or 0), int(total))
        elif d.get("status") == "finished":
            feitos.append(d.get("filename"))

    log = _Log()
    opcoes = {
        "format": formato,
        "outtmpl": os.path.join(pasta, "%(id).60B.f%(format_id).20B.%(ext)s"),
        "noplaylist": True,
        "playlist_items": "1",
        "quiet": True,
        "no_warnings": True,
        "noprogress": True,
        "logger": log,
        "progress_hooks": [gancho],
        "restrictfilenames": True,
        "fixup": "never",
        "cachedir": os.path.join(pasta, "cache"),
        "retries": 3,
        "fragment_retries": 5,
        "socket_timeout": 30,
        "concurrent_fragment_downloads": 4,
        "writethumbnail": False,
    }
    if cookies:
        opcoes["cookiefile"] = cookies
    try:
        with yt_dlp.YoutubeDL(opcoes) as ydl:
            info = ydl.extract_info(url, download=False)
            if info.get("_type") in ("playlist", "multi_video"):
                info = next(e for e in info.get("entries") or [] if e)
            partes = info.get("requested_formats") or [info]
            saida = []
            for f in partes:
                fi = dict(info)
                fi.pop("requested_formats", None)
                fi.update(f)
                antes = len(feitos)
                ydl.process_info(fi)
                nome = feitos[-1] if len(feitos) > antes else ydl.prepare_filename(fi)
                saida.append({
                    "arquivo": nome,
                    "ext": f.get("ext"),
                    "vcodec": f.get("vcodec") or "",
                    "acodec": f.get("acodec") or "",
                    "protocolo": f.get("protocol") or "",
                })
            capa = _baixar_capa(info, pasta)
            return json.dumps({
                "ok": True,
                "id": info.get("id"),
                "titulo": info.get("title") or "",
                "site": info.get("extractor_key") or "",
                "autor": info.get("uploader") or "",
                "partes": saida,
                "capa": capa,
            })
    except Cancelado:
        return json.dumps({"ok": False, "cancelado": True, "erro": "cancelado"})
    except Exception as e:
        texto = " | ".join(log.erros[-2:]) or str(e)
        return json.dumps({"ok": False, "cancelado": False, "erro": texto})


def _baixar_capa(info, pasta):
    """Miniatura do vídeo (usada como capa do item, principalmente no só-áudio)."""
    url = info.get("thumbnail")
    if not url:
        return ""
    try:
        destino = os.path.join(pasta, "capa.img")
        req = urllib.request.Request(url, headers={"User-Agent": UA})
        with urllib.request.urlopen(req, timeout=20) as r, open(destino, "wb") as f:
            f.write(r.read(8 * 1024 * 1024))
        return destino
    except Exception:
        return ""


def imagem_da_pagina(url, pasta):
    """
    Plano B para posts só de FOTO (o yt-dlp só baixa vídeo): lê a prévia pública da página
    (og:image, a mesma que aparece quando o link é colado num chat) e baixa essa imagem.
    """
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "facebookexternalhit/1.1", "Accept-Language": "pt-BR,pt;q=0.9"})
        with urllib.request.urlopen(req, timeout=20) as r:
            pagina = r.read(2 * 1024 * 1024).decode("utf-8", "replace")
        m = re.search(r'<meta[^>]+property=["\']og:image(?::url)?["\'][^>]+content=["\']([^"\']+)', pagina) or \
            re.search(r'<meta[^>]+content=["\']([^"\']+)["\'][^>]+property=["\']og:image', pagina)
        if not m:
            return json.dumps({"ok": False})
        img = html.unescape(m.group(1))
        t = re.search(r'<meta[^>]+property=["\']og:(?:title|description)["\'][^>]+content=["\']([^"\']*)', pagina)
        os.makedirs(pasta, exist_ok=True)
        destino = os.path.join(pasta, "foto.img")
        req = urllib.request.Request(img, headers={"User-Agent": UA})
        with urllib.request.urlopen(req, timeout=30) as r, open(destino, "wb") as f:
            f.write(r.read(40 * 1024 * 1024))
        return json.dumps({"ok": True, "arquivo": destino, "titulo": html.unescape(t.group(1)) if t else ""})
    except Exception as e:
        return json.dumps({"ok": False, "erro": str(e)})
