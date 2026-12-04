# Regras do R8 para o PlumaNote.
# As bibliotecas (Room, Compose, Coil, Media3, ML Kit) já trazem as próprias regras.
# As classes citadas no AndroidManifest (activities, serviços, receivers) são mantidas sozinhas.

# Mantém nomes de arquivo e linha nos relatórios de erro (ajuda a estudar um crash).
-keepattributes SourceFile,LineNumberTable

# 1.3: o Python (Chaquopy) chama estes métodos pelo nome durante o download.
-keep interface app.toryu.plumanote.baixar.MotorYtDlp$Ouvinte { *; }
-keepclassmembers class * implements app.toryu.plumanote.baixar.MotorYtDlp$Ouvinte { *; }

# 1.4: Kuromoji (tokenizador japonês). Mantido inteiro: é pequeno e lê o dicionário por classes próprias.
-keep class com.atilika.kuromoji.** { *; }
-dontwarn com.atilika.kuromoji.**
