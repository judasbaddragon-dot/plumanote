# PlumaNote 🪶

App Android pessoal, **local e offline**, que substitui o clipboard fixado do teclado.
Tudo o que você captura cai sozinho na aba certa (**Texto** ou **Mídia**), e no fim do dia a
**Revisão do dia** ajuda a apagar o que não presta. Sem conta, sem nuvem, sem rastreamento.
Desde a 1.3 o app usa internet **só** para o baixador de vídeos (o link que você compartilhou e a
atualização do yt-dlp no PyPI); nada seu é enviado para servidor nenhum.

Feito para o Samsung Galaxy A54 (One UI), instalado por sideload. Funciona em qualquer Android 11+.

## O que ele faz

**Novo na 1.4.0**
- **Segurar a bolha = recortar a tela**: o mesmo recorte de antes (tela congelada, retângulo, texto
  da tela + OCR). Toque simples continua abrindo o painel; arrastar continua movendo.
  A barra lateral laranja (puxador) e o ajuste dela **saíram**; o serviço de acessibilidade continua
  (é ele que tira o print e lê o texto).
- **Bloco "Recortar" no painel rápido** (Quick Settings): um toque recolhe a cortina e abre o recorte,
  mesmo com a bolha desligada. Ativo com a acessibilidade ligada; inativo ("Desligado") sem ela, e aí
  o toque abre os ajustes de acessibilidade. Para pôr o bloco: puxe o painel rápido → lápis → arraste
  **Recortar** (pena) para cima.
- **Japonês → romaji e tradução**: ao abrir um item com kana/kanji (texto ou o OCR de uma mídia),
  aparece embaixo o **romaji** (Hepburn, com mácron: *Tōkyō e ikimasu*) e a **tradução em português**.
  Tudo no aparelho. Na primeira vez, um aviso pede para baixar o dicionário japonês (~13 MB, Maven
  Central, conferido por SHA-256) e os modelos de tradução do Google ML Kit (japonês e português,
  ~110 MB no aparelho). Depois funciona sem internet. O resultado fica guardado por item.
- **Enviar ao assistente**: no toque longo de um item (primeira opção) e no ⋮ das fichas. Vai direto
  para o app **Grok** (`ai.x.grok`): texto/link como `text/plain`, imagem/vídeo como arquivo pelo
  FileProvider (só leitura). Sem o Grok (ou se ele não aceitar o tipo), abre a escolha de app.
- O chip **Salvar** ao selecionar texto não mudou.

**Novo na 1.3.1: login das contas corrigido**
- *Ajustes → Downloads → Entrar numa conta* abria uma tela toda preta (branca no tema claro). A causa
  era a WebView dentro de um `AndroidView` do Compose: a página recebia altura 0 para `height: 100%`
  e Instagram, Facebook e X desenhavam só o fundo. Agora a WebView fica num layout de Views comum,
  sem escurecimento forçado, com user-agent de Chrome (sem `; wv`), barra fina de progresso e
  mensagem de erro com **Tentar de novo**.
- **Plano B**: *Ajustes → Downloads → Como importar o cookies.txt* (passo a passo curto, com a extensão
  "Get cookies.txt LOCALLY" no computador). O mesmo caminho aparece na mensagem de erro do login.

**Novo na 1.3: baixador de vídeos**
- Compartilhe (ou salve pelo item **Pluma** / pelo chip do balão) um link do **YouTube, Kick,
  Instagram, X ou Facebook** e a Pluma **baixa o vídeo para Mídia** em vez de guardar só o link.
  O título e o link ficam no texto do item. O progresso aparece numa notificação discreta
  (com *Cancelar*). Se não der para baixar, o link é salvo em **Texto** e a notificação diz o motivo.
- *Ajustes → Downloads*: liga/desliga o baixador, **qualidade** (padrão *Melhor até 1080p*; 720p;
  480p) e **Só áudio** (M4A ou WebM, com a capa do vídeo).
- **Atualizar o yt-dlp**: os sites mudam muito; o botão baixa a versão nova do yt-dlp do PyPI
  (conferida pelo SHA-256 publicado lá).
- **Importar cookies.txt** (formato Netscape) ou **Entrar numa conta** (Instagram, Facebook, X, na
  página oficial do site dentro da Pluma) para Stories, Reels e vídeos que exigem login. Os cookies
  ficam só no aparelho, **criptografados** (AES-256-GCM, chave no Android Keystore), fora do backup.
  *Apagar cookies e sair das contas* limpa tudo. YouTube: use cookies.txt (o Google bloqueia login
  dentro de apps).
- Motor: [yt-dlp](https://github.com/yt-dlp/yt-dlp) rodando num Python embutido
  ([Chaquopy](https://github.com/chaquo/chaquopy), MIT). O yt-dlp **não vem no APK**: é baixado
  na primeira vez que você usar (≈3 MB) e fica no armazenamento privado. Sem ffmpeg: vídeo e áudio
  são juntados pelo próprio Android (MediaMuxer). Licenças em *Ajustes → Avançado → Licenças de
  terceiros* e no [NOTICE.md](NOTICE.md).

**Limites do baixador**
- Instagram e Facebook quase sempre pedem login: sem cookies, o download falha e o link vai para Texto.
- O YouTube às vezes pede "confirme que não é um robô" (mais comum em algumas redes); cookies resolvem.
  A Pluma não tem motor de JavaScript, então alguns formatos do YouTube podem faltar e, se o YouTube
  apertar as regras, pode ser preciso atualizar o yt-dlp.
- Posts só com foto (X/Instagram): a Pluma salva a imagem de prévia da página (a primeira foto).
- Sem conversão para MP3: o áudio sai como M4A (ou WebM/Opus), que o Android toca normalmente.
- Link de playlist: só o primeiro vídeo é baixado.

**Novo na 1.2**
- **Balão ao selecionar texto**: selecione um texto em qualquer app e um chip pequeno **Salvar** com a
  pena aparece logo acima da seleção. Um toque salva o trecho como nota (toast "Salvo na Pluma ✓" e
  uma vibração curta). O chip some sozinho em 4 s, ao desfazer a seleção, ao rolar ou ao trocar de app.
  Precisa da acessibilidade da Pluma ligada; dá para desligar em *Ajustes → Seleção de texto*.
  Campos de senha são ignorados. Limite: só funciona onde o app avisa a seleção ao Android
  (campos de texto nativos e campos editáveis de páginas web). Em texto **fixo** de páginas web,
  em apps Flutter/jogos e em alguns apps com menu próprio, o chip não aparece; use o item **Pluma**
  do menu de seleção ou o Compartilhar.
- O item do menu de seleção agora se chama só **Pluma** (rótulo curto cabe na barrinha do One UI,
  sem ficar escondido no ⋮).

**Novo na 1.1**
- **Pluma** (antes "Salvar na Pluma") no menu do texto selecionado: selecione uma palavra em qualquer
  app e toque em *Pluma* (às vezes dentro do ⋮ do menu). Salva em silêncio, como o Compartilhar.
- **Bolha flutuante** (ligue em *Ajustes → Bolha*): uma bolinha discreta na borda. Um toque abre um
  painel tipo clipboard do teclado, com Texto, Mídia e **abas suas** (crie no *+*, segure para
  renomear ou apagar), sem limite de itens. **Tocar num item cola direto no campo** em que você
  estava (pelo serviço de acessibilidade). Imagem: a Pluma tenta colar; se o app não aceitar,
  toque em *Não colou? Compartilhar*. O botão **Salvar copiado** guarda o que está copiado agora.
- **Visual novo**: Material You (cores do papel de parede), cantos arredondados, tema claro/escuro
  do sistema. A tela principal tem só as abas e a lista; o resto fica no ⋮, no toque longo e em
  *Ajustes → Avançado*. Miniaturas em cache para rolar leve.

**Desde a 1.0**
- **Compartilhar silencioso**: em qualquer app, *segurar → Compartilhar → PlumaNote*.
  Texto, link, imagem, vídeo ou vários arquivos de uma vez. O app não abre; só aparece um toast.
  Imagem + legenda no mesmo envio ficam **ligadas**. Duplicados são ignorados
  (o mesmo texto em até 2 minutos, ou a mesma mídia pelo hash SHA-256).
- **Recorte da tela** (estilo Seleção inteligente): segure a bolha (ou toque no bloco *Recortar*
  do painel rápido), a tela **congela**,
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
  ler em segundo plano). Também há *⋮ → Salvar o copiado* e o botão do painel da bolha.
- **Cópia de segurança** local em `.zip` (textos, mídias e notas) e restauração (mesclar ou substituir).
- **Personalizar** (padrão do Laboratório): trocar ícone e nome do app (presets), nome livre
  dentro do app, atalho na tela inicial com nome e foto seus, e **fundo do app** com cor sólida ou
  imagem da galeria e **escurecimento ajustável**.

## Como compilar

Requisitos: JDK 17 ou mais novo, Android SDK (platform 35, build-tools 35). O plugin do Chaquopy
baixa o Python do Android sozinho no primeiro build.

Desde a 1.3 há um APK **por arquitetura** (sabores `arm64` e `x86_64`), para o app ficar leve:
o Galaxy A54 usa o **arm64** (`arm64-v8a`); o `x86_64` é para o emulador.

```sh
./gradlew testArm64DebugUnitTest lintArm64Debug   # testes e lint
./gradlew assembleArm64Debug                      # APK em app/build/outputs/apk/arm64/debug/
```

**APK de release assinado**: crie um `keystore.properties` na raiz (ele está no `.gitignore` e
**nunca** vai para o git):

```properties
storeFile=/caminho/para/sua-chave.jks
storePassword=...
keyAlias=...
keyPassword=...
```

e rode `./gradlew assembleArm64Release` (APK em `app/build/outputs/apk/arm64/release/app-arm64-release.apk`).
Sem esse arquivo, o release sai sem assinatura.

O CI do GitHub (`.github/workflows/ci.yml`) roda testes, lint e gera o APK de debug a cada push.

## Como instalar no celular (sideload)

1. Baixe o `PlumaNote-1.4.0-arm64.apk` (Releases do GitHub ou a pasta do Drive) no celular.
   Ele instala **por cima** da versão anterior, sem perder nada.
2. Toque no arquivo. Se o Android pedir, permita **instalar apps desconhecidos** para o app
   que abriu o arquivo (Meus Arquivos, Chrome, Drive…).
3. Abra o PlumaNote e siga as boas-vindas.

**Para o recorte da tela** (opcional): como o app veio de fora da loja, o Android 13+ esconde o interruptor
de acessibilidade. Faça nesta ordem:
1. *Configurações → Aplicativos → PlumaNote → ⋮ → Permitir configurações restritas*.
2. *Configurações → Acessibilidade → Apps instalados → PlumaNote → ligar*.

**Para o balão de seleção**: basta a mesma acessibilidade da Pluma (passos acima). Ele já vem
ligado em *Ajustes → Seleção de texto → Balão ao selecionar texto*.

**Para a bolha** (opcional): ligue em *Ajustes → Bolha* e permita **Aparecer sobre outros apps**.
Para ela **colar direto**, a acessibilidade da Pluma (passos acima) precisa estar ligada; sem ela,
tocar num item só copia. A bolha mostra uma notificação silenciosa enquanto está ligada (o Android
exige); dá para desligar a bolha pela própria notificação.

Se a bolha ou o recorte pararem depois de um tempo, deixe o PlumaNote **sem restrições** em *Bateria*.

**Para o baixador**: nada a configurar. No primeiro link, a notificação mostra "Preparando o
baixador (só na primeira vez)…" enquanto o yt-dlp é baixado. Para Instagram/Facebook, faça antes
*Ajustes → Downloads → Entrar numa conta* (ou importe um cookies.txt). Se a notificação de progresso
não aparecer, permita as notificações da Pluma.

**Dica Samsung**: no painel Compartilhar, mantenha pressionado o ícone do PlumaNote e escolha
**Fixar** para ele ficar sempre no topo.

## Organização do código

```
app/src/main/java/app/toryu/plumanote/
├── PlumaApp.kt            # início do processo: banco, repositório, ajustes
├── logic/                 # regras puras (testadas no computador): roteamento, texto, revisão
├── data/                  # Room (Entidades, ItemDao, PlumaDb), Repositorio, cópia de segurança
├── baixar/                # baixador (1.3): serviço, motor yt-dlp, juntador, cofre de cookies, login
├── share/                 # Compartilhar silencioso e "Salvar na Pluma" (texto selecionado)
├── bolha/                 # bolha flutuante e o painel tipo clipboard (1.1)
├── clipboard/             # ler e escrever a área de transferência
├── a11y/                  # serviço de acessibilidade (recorte, colar, balão) + bloco do painel rápido
├── japones/               # romaji (Kuromoji + dicionário sob demanda) e tradução (ML Kit), com cache
├── assistente/            # "Enviar ao assistente" (Grok ou escolha de app)
├── capture/               # overlay de recorte (tela congelada, retângulo, painel)
├── ocr/                   # ML Kit (japonês + latino), offline
├── screenshots/           # importação das capturas de tela (job do sistema)
├── custom/                # Personalizar: ícone, nome, atalho e fundo
└── ui/                    # telas em Jetpack Compose
```

Testes de unidade em `app/src/test/` e um teste instrumentado em `app/src/androidTest/`.
O esquema do banco fica em `app/schemas/`. O lado Python do baixador está em `app/src/main/python/`.

## Privacidade

- Internet (1.3) só para o baixador: o link que você mandou baixar e o PyPI (atualizar o yt-dlp).
  1.4: e, só quando você toca em *Baixar* na seção de japonês, o dicionário (Maven Central) e os
  modelos do ML Kit (servidores do Google). A tradução e o romaji em si rodam no aparelho.
  *Enviar ao assistente* só entrega o item ao app que você escolher; a Pluma não fala com o Grok.
  Sem análise, sem anúncios, sem conta da Pluma. Cookies e logins ficam criptografados no aparelho.
- Tudo fica no armazenamento privado do app; nada vai para a galeria pública nem para o backup do Google.
- O serviço de acessibilidade só age quando você pede (segurar a bolha, bloco Recortar, item da bolha): não lê o que você
  digita e não roda sozinho. Na bolha, ele só encontra o campo focado e cola o item escolhido.
- Balão (1.2): o serviço recebe só três avisos do Android (seleção mudou, rolagem, troca de janela).
  O trecho selecionado só é guardado se você tocar em **Salvar**; senhas são ignoradas e o que
  você digita continua não chegando ao serviço.

## Licença

[MIT](LICENSE). Componentes de terceiros e suas licenças: [NOTICE.md](NOTICE.md). A Pluma
continua MIT porque não embute código GPL: o yt-dlp (Unlicense, só o pacote *wheel* do PyPI) é
baixado em tempo de uso, o Python vem do Chaquopy (MIT) e não há ffmpeg.
