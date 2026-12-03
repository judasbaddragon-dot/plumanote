# PlumaNote 🪶

App Android pessoal, **local e offline**, que substitui o clipboard fixado do teclado.
Tudo o que você captura cai sozinho na aba certa (**Texto** ou **Mídia**), e no fim do dia a
**Revisão do dia** ajuda a apagar o que não presta. Sem conta, sem nuvem, sem rastreamento:
o app **não tem permissão de internet**.

Feito para o Samsung Galaxy A54 (One UI), instalado por sideload. Funciona em qualquer Android 11+.

## O que ele faz

- **Compartilhar silencioso**: em qualquer app, *segurar → Compartilhar → PlumaNote*.
  Texto, link, imagem, vídeo ou vários arquivos de uma vez. O app não abre; só aparece um toast.
  Imagem + legenda no mesmo envio ficam **ligadas**. Duplicados são ignorados
  (o mesmo texto em até 2 minutos, ou a mesma mídia pelo hash SHA-256).
- **Puxador na borda** (estilo Seleção inteligente): toque na abinha laranja, a tela **congela**,
  você arrasta um retângulo e solta. O recorte vai para **Mídia** e o texto vai para **Texto**.
  O texto vem em duas camadas: primeiro o texto exato da tela (acessibilidade, resolve caixas
  que não deixam selecionar); se vier pouco, **OCR no aparelho** (ML Kit, latino + japonês,
  modelos dentro do APK). O texto aparece editável antes de salvar.
- **Notas escondidas** nas mídias: texto e **desenho à mão** (caneta com cores, traço fino/grosso,
  borracha, desfazer/refazer). Só aparecem quando você **segura** a mídia; somem ao soltar.
  O arquivo original nunca é alterado.
- **Abas Texto e Mídia**, pastas (Solto, Japonês, Pix, Ideias + as suas), etiquetas, cor,
  fixar no topo, filtro *Hoje*, e **busca** em texto, OCR e etiquetas.
- Texto com japonês ganha a etiqueta **日本語** e pode ser **exportado para cartões** (CSV frente,verso).
- **Revisão do dia** (só manual, sem lembrete): lista o que é de hoje (sem os fixados), seleção,
  deslizar para a lixeira/manter, e "Manter selecionados, apagar o restante de hoje", com **Desfazer**.
- **Lixeira** de 30 dias; depois os arquivos somem de vez.
- **Capturas de tela**: opção (desligada por padrão) que importa sozinha as capturas novas da
  pasta *Screenshots* para Mídia.
- **Área de transferência**: com o app aberto, o que estiver copiado é salvo (o Android não deixa
  ler em segundo plano). Também há o botão **Colar**.
- **Cópia de segurança** local em `.zip` (textos, mídias e notas) e restauração (mesclar ou substituir).
- **Personalizar** (padrão do Laboratório): trocar ícone e nome do app (presets), nome livre
  dentro do app, atalho na tela inicial com nome e foto seus, e **fundo do app** com cor sólida ou
  imagem da galeria e **escurecimento ajustável**.

## Como compilar

Requisitos: JDK 17 ou mais novo, Android SDK (platform 35, build-tools 35).

```sh
./gradlew testDebugUnitTest lintDebug   # testes e lint
./gradlew assembleDebug                 # APK em app/build/outputs/apk/debug/app-debug.apk
```

**APK de release assinado**: crie um `keystore.properties` na raiz (ele está no `.gitignore` e
**nunca** vai para o git):

```properties
storeFile=/caminho/para/sua-chave.jks
storePassword=...
keyAlias=...
keyPassword=...
```

e rode `./gradlew assembleRelease` (APK em `app/build/outputs/apk/release/app-release.apk`).
Sem esse arquivo, o release sai sem assinatura.

O CI do GitHub (`.github/workflows/ci.yml`) roda testes, lint e gera o APK de debug a cada push.

## Como instalar no celular (sideload)

1. Baixe o `PlumaNote-1.0.0.apk` (Releases do GitHub ou a pasta do Drive) no celular.
2. Toque no arquivo. Se o Android pedir, permita **instalar apps desconhecidos** para o app
   que abriu o arquivo (Meus Arquivos, Chrome, Drive…).
3. Abra o PlumaNote e siga as boas-vindas.

**Para o puxador** (opcional): como o app veio de fora da loja, o Android 13+ esconde o interruptor
de acessibilidade. Faça nesta ordem:
1. *Configurações → Aplicativos → PlumaNote → ⋮ → Permitir configurações restritas*.
2. *Configurações → Acessibilidade → Apps instalados → PlumaNote → ligar*.

Se o puxador sumir depois de um tempo, deixe o PlumaNote **sem restrições** em *Bateria*.

**Dica Samsung**: no painel Compartilhar, mantenha pressionado o ícone do PlumaNote e escolha
**Fixar** para ele ficar sempre no topo.

## Organização do código

```
app/src/main/java/app/toryu/plumanote/
├── PlumaApp.kt            # início do processo: banco, repositório, ajustes
├── logic/                 # regras puras (testadas no computador): roteamento, texto, revisão
├── data/                  # Room (Entidades, ItemDao, PlumaDb), Repositorio, cópia de segurança
├── share/                 # ShareReceiverActivity (Compartilhar silencioso)
├── a11y/                  # serviço de acessibilidade + puxador + leitura dos textos da tela
├── capture/               # overlay de recorte (tela congelada, retângulo, painel)
├── ocr/                   # ML Kit (japonês + latino), offline
├── screenshots/           # importação das capturas de tela (job do sistema)
├── custom/                # Personalizar: ícone, nome, atalho e fundo
└── ui/                    # telas em Jetpack Compose
```

Testes de unidade em `app/src/test/` e um teste instrumentado em `app/src/androidTest/`.
O esquema do banco fica em `app/schemas/`.

## Privacidade

- Nenhuma permissão de internet (as do ML Kit são removidas no manifesto).
- Tudo fica no armazenamento privado do app; nada vai para a galeria pública nem para o backup do Google.
- O serviço de acessibilidade só age no toque do puxador: não lê o que você digita e não roda sozinho.

## Licença

[MIT](LICENSE).
