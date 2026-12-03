# Regras do R8 para o PlumaNote.
# As bibliotecas (Room, Compose, Coil, Media3, ML Kit) já trazem as próprias regras.
# As classes citadas no AndroidManifest (activities, serviços, receivers) são mantidas sozinhas.

# Mantém nomes de arquivo e linha nos relatórios de erro (ajuda a estudar um crash).
-keepattributes SourceFile,LineNumberTable
