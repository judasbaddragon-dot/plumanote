// Plugins usados pelo módulo :app (as versões ficam todas aqui, num lugar só).
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    id("com.google.devtools.ksp") version "2.0.21-1.0.28" apply false
    // 1.3: Python no Android (MIT), para rodar o yt-dlp no próprio aparelho.
    id("com.chaquo.python") version "17.2.0" apply false
}
