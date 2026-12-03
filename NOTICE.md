# Avisos de terceiros — PlumaNote

O PlumaNote é distribuído sob a licença **MIT** (ver `LICENSE`). A partir da 1.3 ele usa as peças
abaixo. Nenhuma delas é GPL; todas permitem distribuir junto com um app MIT, desde que estes avisos
acompanhem o app.

## Baixado pelo próprio app (não vem dentro do APK)

- **yt-dlp** — https://github.com/yt-dlp/yt-dlp — **Unlicense** (domínio público).
  O app baixa o pacote oficial do PyPI (`yt_dlp-*-py3-none-any.whl`), que segundo o próprio
  projeto "only contain[s] code licensed under the Unlicense", e confere o SHA-256 publicado pelo PyPI.
  Não usamos os executáveis PyInstaller do yt-dlp (esses incluem código GPLv3+).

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
- **ML Kit Text Recognition** (Google) — Termos de Serviço do ML Kit / Google APIs.

## O que NÃO é usado (de propósito)

- **ffmpeg / ffmpeg-kit**: não vão no app. O ffmpeg-kit foi arquivado pelo autor e os builds
  "full-gpl" seriam GPL. Para juntar vídeo e áudio a Pluma usa o `MediaMuxer` do próprio Android.
- **youtubedl-android** e **Seal**: são GPL-3.0; nenhum código deles foi usado.
