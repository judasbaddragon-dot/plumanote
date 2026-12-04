import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.chaquo.python")
}

// A chave de assinatura NÃO fica no repositório. Se existir um keystore.properties
// (ignorado pelo git) na raiz, o build de release é assinado com ele.
// Sem esse arquivo (por exemplo no CI), só o build de debug é gerado.
val keystore = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val temChave = keystore.getProperty("storeFile")?.let { file(it).exists() } == true

android {
    namespace = "app.toryu.plumanote"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.toryu.plumanote"
        // Android 11: é a partir dele que o serviço de acessibilidade pode tirar print (takeScreenshot).
        minSdk = 30
        targetSdk = 35
        versionCode = 6
        versionName = "1.4.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // 1.3: um APK por arquitetura, para o app ficar leve (o Python e o OCR têm partes nativas).
    // "arm64" é o do Galaxy A54; "x86_64" serve só para o emulador do computador.
    flavorDimensions += "abi"
    productFlavors {
        create("arm64") { dimension = "abi"; ndk { abiFilters += "arm64-v8a" } }
        create("x86_64") { dimension = "abi"; ndk { abiFilters += "x86_64" } }
    }

    signingConfigs {
        if (temChave) create("release") {
            storeFile = file(keystore.getProperty("storeFile"))
            storePassword = keystore.getProperty("storePassword")
            keyAlias = keystore.getProperty("keyAlias")
            keyPassword = keystore.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            // R8 encolhe e otimiza o código: APK menor e abertura mais rápida.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (temChave) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }

    lint {
        // Relatório em texto, fácil de ler no CI. Erros de lint derrubam o build.
        textReport = true
        abortOnError = true
        // Avisos sobre versões novas de bibliotecas não são erro: as versões são fixadas de propósito.
        // O app é só em pt-BR (textos direto no código, mais fácil de estudar).
        disable += listOf("SetTextI18n", "GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion", "OldTargetApi")
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        // 1.4: o dicionário do Kuromoji (13 MB) não vai no APK; é baixado quando o usuário pede.
        // As licenças dele estão no NOTICE do app.
        resources.excludes += listOf("com/atilika/kuromoji/ipadic/*.bin", "META-INF/LICENSE.md", "META-INF/NOTICE.md", "META-INF/CONTRIBUTORS.md")
        // 1.3: bibliotecas nativas comprimidas dentro do APK (arquivo menor para baixar e instalar por fora da loja).
        jniLibs.useLegacyPackaging = true
    }
}

// 1.3: Python embutido (Chaquopy). Sem pacotes pip: o yt-dlp é baixado pelo próprio app
// na primeira vez (e atualizado pelo botão nos Ajustes), direto do PyPI, com conferência de SHA-256.
chaquopy {
    defaultConfig {
        version = "3.13"
        // .pyc pré-compilados abrem mais rápido; o código-fonte do nosso módulo também vai junto.
        pyc { src = false }
    }
}

// O esquema do banco é exportado em app/schemas/ (bom para estudar e para migrações futuras).
ksp {
    arg("room.generateKotlin", "true")
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Base do Android + Compose (interface)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.webkit:webkit:1.12.1") // 1.3.1: login (WebView) sem o cabeçalho X-Requested-With e sem escurecimento forçado
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Banco de dados local (Room)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Imagens (Coil) e vídeo local (Media3 / ExoPlayer)
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.media3:media3-exoplayer:1.5.0")
    implementation("androidx.media3:media3-ui:1.5.0")

    // OCR no aparelho, com os modelos dentro do APK (funciona sem internet)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")

    // 1.4: japonês. Kuromoji (Apache-2.0) só com o código: o dicionário IPADIC é tirado do APK
    // (ver packaging) e baixado sob demanda. Tradução ja→pt no aparelho com o ML Kit (modelos sob demanda).
    implementation("com.atilika.kuromoji:kuromoji-ipadic:0.9.0")
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    // Testes
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core-ktx:1.6.1")
}
