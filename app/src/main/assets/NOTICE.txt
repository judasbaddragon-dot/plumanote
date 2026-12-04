# Avisos de terceiros — PlumaNote

O PlumaNote é distribuído sob a licença **MIT** (ver `LICENSE`). A partir da 1.3 ele usa as peças
abaixo (1.4: Kuromoji, IPADIC e ML Kit Translation). Nenhuma delas é GPL; todas permitem distribuir junto com um app MIT, desde que estes avisos
acompanhem o app.

## Baixado pelo próprio app (não vem dentro do APK)

- **yt-dlp** — https://github.com/yt-dlp/yt-dlp — **Unlicense** (domínio público).
  O app baixa o pacote oficial do PyPI (`yt_dlp-*-py3-none-any.whl`), que segundo o próprio
  projeto "only contain[s] code licensed under the Unlicense", e confere o SHA-256 publicado pelo PyPI.
  Não usamos os executáveis PyInstaller do yt-dlp (esses incluem código GPLv3+).
- **Dicionário IPADIC do Kuromoji** (1.4) — arquivo `kuromoji-ipadic-0.9.0.jar` do Maven Central,
  baixado só quando o usuário pede o romaji, conferido por SHA-256 fixo
  (24909fd751c0b439f7af5131b080eb65bc85062f0c4977ca4a71c76abe74e0b6).
  Contém dados do **mecab-ipadic-2.7.0-20070801**: Copyright NAIST (Nara Institute of Science and
  Technology), com entradas originárias do ICOT Free Software; licença permissiva (redistribuição
  livre, desde que o aviso "NO WARRANTY" acompanhe). O código do arquivo é Apache License 2.0.
- **Modelos de tradução do ML Kit** (1.4) — japonês e português, baixados pelo próprio ML Kit dos
  servidores do Google quando o usuário pede a tradução. Termos de Serviço do ML Kit.

  mecab-ipadic NO WARRANTY: "The program was produced on an experimental basis in the course of the
  research and development conducted during the project and is provided to users as so produced on
  an experimental basis. Accordingly, the program is provided without any warranty whatsoever,
  whether express, implied, statutory or otherwise." (texto completo do aviso no META-INF/NOTICE.md
  do próprio .jar baixado).

## Dentro do APK

- **Chaquopy** (Python para Android) — https://github.com/chaquo/chaquopy — **MIT**,
  Copyright (c) 2017-2025 Chaquo Ltd and contributors.
- **CPython 3.13** — https://www.python.org — **PSF License Version 2** (Python Software Foundation License).
  Partes incluídas no runtime do Python:
  - **OpenSSL 3** — Apache License 2.0
  - **SQLite** — domínio público
  - **libffi** — MIT
  - **zlib** — licença zlib
  - **bzip2** — licença bzip2 (estilo BSD)
  - **xz / liblzma** — domínio público / 0BSD
  - **expat** — MIT
  - **mpdecimal** — BSD-2-Clause
- **Certificados raiz (cacert.pem)**, vindos do projeto certifi / Mozilla — **MPL 2.0**.
  Usados sem modificação; fonte em https://github.com/certifi/python-certifi
- **AndroidX, Jetpack Compose, Room, Media3, Kotlin, kotlinx.coroutines** — Apache License 2.0.
- **Coil** — Apache License 2.0.
- **Kuromoji 0.9.0** (1.4, só o código; tokenizador japonês) — https://github.com/atilika/kuromoji —
  **Apache License 2.0**, Copyright 2010-2015 Atilika Inc. and contributors.
- **kotlinx-coroutines-play-services** (1.4) — Apache License 2.0.
- **ML Kit Text Recognition** e **ML Kit Translation** (1.4, inclui a biblioteca nativa
  `libtranslate_jni.so`) (Google) — Termos de Serviço do ML Kit / Google APIs.
- A romanização (kana → romaji, Hepburn) é código próprio do PlumaNote (MIT).

## O que NÃO é usado (de propósito)

- **ffmpeg / ffmpeg-kit**: não vão no app. O ffmpeg-kit foi arquivado pelo autor e os builds
  "full-gpl" seriam GPL. Para juntar vídeo e áudio a Pluma usa o `MediaMuxer` do próprio Android.
- **youtubedl-android** e **Seal**: são GPL-3.0; nenhum código deles foi usado.
- **pykakasi** (romaji): GPL-3.0; não usado. **UniDic** não foi usado (o IPADIC basta e é menor).
