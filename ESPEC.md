# PlumaNote — Especificação de design

**Versão:** 0.1 (MVP)  
**Data:** 3 de dezembro de 2026 (America/Sao_Paulo)  
**Idioma da interface:** pt-BR  
**Público:** app pessoal do 橙竜さま (Tōryū), no Samsung Galaxy A54  
**Quem constrói:** Luna, a partir deste documento  
**Licença sugerida:** a decidir (pergunta 4) — o projeto é 100% código aberto

Este documento é a referência de implementação. Onde houver decisão já tomada, a Luna segue. Onde houver pergunta em aberto, ela usa o fallback indicado até o 橙竜さま responder.

---

## 1. Objetivo

O PlumaNote substitui o clipboard fixado do Gboard, que o 橙竜さま usa muito e acha limitado. Tudo o que ele captura cai sozinho na aba certa, sem a dança de copiar, abrir a área de transferência e fixar.

Há duas entradas principais no dia a dia:

1. **Compartilhar** (fluxo central do MVP). Em qualquer app, ele segura uma mídia ou um texto, escolhe **Compartilhar > PlumaNote**, e o item é salvo em silêncio na aba certa, com um toast curto. O app não abre.
2. **Puxador lateral**, no estilo da Seleção inteligente da Samsung. Ele toca, arrasta um retângulo, o recorte vai para **Mídia** e o texto de dentro vai para **Texto**. Resolve caixas de texto infernais, das quais não dá para selecionar o conteúdo.

No fim do dia, na **Revisão do dia**, ele apaga o que não presta. As observações e escritas que ele coloca numa imagem só aparecem quando ele segura a imagem. Tudo fica no aparelho: sem conta, sem nuvem, sem rastreamento.

O nome combina com a Ibis: primeiro o pássaro, agora a pena.

---

## 2. Princípios

- **Local e offline.** Nenhum dado sai do aparelho. Sem analytics, sem anúncios, sem conta, sem permissão de internet no MVP (a permissão `INTERNET` nem entra no manifesto, para ficar evidente).
- **Interface limpa e escura**, com acento だいだいいろ (laranja). Mínima, diferente dos apps de terceiros cheios de ruído.
- **Rápido de capturar, calmo de organizar.** Salvar é um toque. Organizar e limpar é no fim do dia, ou quando ele quiser.
- **Código aberto**, instalado por sideload no começo (não passa pela Play Store). O A54 já permite isso.
- **Não inventar dado.** OCR e leitura de acessibilidade podem errar; a interface deixa isso claro e o texto é editável.

---

## 3. Pessoa, aparelho e identificação

| Item | Valor |
| --- | --- |
| Usuário | Tōryū (橙竜さま) |
| Aparelho | Samsung Galaxy A54, One UI |
| Android do A54 | lançado no 13; em 2026 deve estar no 14 ou 15. O app exige no mínimo o 11. |
| Instalação | sideload de APK assinado (debug e release). Depois, se quiser, F-Droid. Play Store fica para bem mais tarde, com ressalvas (seção 11). |
| ID do aplicativo | `app.toryu.plumanote` |
| Nome exibido | PlumaNote |
| Versão do MVP | `0.1.0` |

---

## 4. Disponibilidade do nome (checagem em 3 de dezembro de 2026)

O nome exato **PlumaNote** está livre nos três lugares pedidos. Nenhum repositório foi criado nesta checagem.

- **Google Play:** a busca por `PlumaNote` devolveu *“No results for PlumaNote”*.  
  [play.google.com/store/search?q=PlumaNote&c=apps](https://play.google.com/store/search?q=PlumaNote&c=apps)
- **GitHub:** `gh search repos plumanote` e `GET /search/repositories?q=PlumaNote+in:name`, com o `gh` autenticado no box, devolveram **0** repositórios. A busca na interface também: *“Your search did not match any repositories”*.  
  [github.com/search?q=PlumaNote&type=repositories](https://github.com/search?q=PlumaNote&type=repositories)
- **F-Droid:** *“It looks like F-Droid does not have any apps matching your search string ‘PlumaNote’”* (o mesmo para `plumanote`).  
  [search.f-droid.org/?q=PlumaNote](https://search.f-droid.org/?q=PlumaNote)

Nomes parecidos, para não surpreender depois (não bloqueiam o uso do nome):

- **Plumnote / PlumNote** — app de notas com IA (`com.plumnote.app`, site [plumnote.app](https://plumnote.app/)). Esteve na Play Store e foi **removido em 28 de agosto de 2026**. A busca atual por `PlumNote` não lista mais esse app.
- **Plume Note**, da Vigu Labs — bloco de notas offline e proprietário para Android. [alternativeto.net/software/plume-note](https://alternativeto.net/software/plume-note/about/)
- No GitHub, sem o “a”: [starillume/plumnote](https://github.com/starillume/plumnote) (notas em Go), [sose1/PlumNotes](https://github.com/sose1/PlumNotes), [incorvia/plumnotes](https://github.com/incorvia/plumnotes), [matsuoshi/plumnote](https://github.com/matsuoshi/plumnote) (tema Tumblr).
- **Pluma** é nome comum (navegador na Play Store, editor do MATE, etc.), mas não é PlumaNote.

Recomendação: manter **PlumaNote**, escrito assim, e o pacote `app.toryu.plumanote`. Se um dia for à loja, vale lembrar da proximidade com PlumNote / Plume Note, só por clareza.

---

## 5. Abas e organização

Duas abas na tela inicial:

- **Texto** — trechos, links, frases, texto lido da tela ou reconhecido por OCR.
- **Mídia** — recortes, imagens e vídeos. O nome deixou de ser só “Imagens” porque o Compartilhar também recebe vídeo.

Organização, sempre opcional e leve:

- **Pastas** simples (ex.: Japonês, Pix, Ideias, Solto). Todo item nasce em **Solto**, a menos que ele escolha outra.
- **Etiquetas** (tags), em quantidade livre.
- **Cor** de um ponto ao lado do item. A cor padrão e favorita é o だいだいいろ (`#F08300`). Paleta curta: laranja, vermelho, âmbar, verde, azul, lilás, cinza.
- **Fixar** (pin), no topo da aba — é o equivalente do “fixar clipboard” do Gboard, sem limite rígido no MVP.
- **Busca** em título, corpo do texto, etiquetas, e no texto OCR ligado a uma mídia.
- **Lixeira** com desfazer por 30 dias, depois exclusão definitiva dos arquivos.

Itens de uma mesma captura (recorte + texto, ou imagem + legenda recebida no Compartilhar) ficam **ligados**. Na ficha de um, aparece um atalho para o outro.

---

## 6. Visual

- Tema escuro por padrão (seguir o sistema, com escuro como fallback).
- Fundo `#14110E`, superfície `#1C1814`, texto `#F5F0EB`, acento だいだいいろ `#F08300`, acento suave `#FFB060`.
- Tipografia do sistema (Sans serif). Nada de decoração barulhenta.
- Grade de mídia com recortes quadrados, cantos levemente arredondados, sem sombras pesadas.
- O puxador lateral é uma aba fina, laranja, na borda da tela (direita por padrão, arrastável para a esquerda). Deve ser discreto o bastante para não atrapalhar o uso do celular.

---

## 7. Telas (wireframes em texto)

### 7.1 Primeiro uso (onboarding)

```
┌--------------------------------------┐
│  PlumaNote                           │
│  Sua pena. Tudo o que você captura   │
│  fica aqui, só no aparelho.          │
│                                      │
│  1. Compartilhar                     │
│     Em qualquer app: segurar,        │
│     Compartilhar, PlumaNote.         │
│     Salva sem abrir o app.           │
│                                      │
│  2. Puxador na borda                 │
│     Toque, recorte um retângulo.     │
│     A imagem vai para Mídia,         │
│     o texto vai para Texto.          │
│                                      │
│  [ Continuar ]                       │
│                                      │
│  Permissões (uma a uma, com o porquê)│
│  [ ] Aparecer sobre outros apps      │
│  [ ] Serviço de acessibilidade       │
│      (e, no sideload, liberar        │
│       configurações restritas)       │
│  [ ] Notificações (opcional,         │
│      lembrete da Revisão do dia)     │
│                                      │
│  Dica Samsung: no painel Compartilhar│
│  você pode fixar o PlumaNote no topo.│
│  (seção 8.1)                         │
│                                      │
│  [ Começar ]                         │
└--------------------------------------┘
```

Cada permissão tem um botão que abre o ajuste certo do sistema. Nenhuma é obrigatória para o Compartilhar: esse fluxo já funciona só com o app instalado. O puxador é que depende das duas primeiras.

### 7.2 Tela inicial

```
┌--------------------------------------┐
│  PlumaNote              🔍   ⚙       │
│                                      │
│  [ Texto ]     [ Mídia ]             │
│  ─────────                           │
│  filtro: Hoje ▾   Solto ▾   📌      │
│                                      │
│  📌  pix  banco                      │
│      00020126...          だいだい   │
│                                      │
│      frase em japonês                │
│      今日は新しい言葉を…    14:32   │
│                                      │
│      https://...              13:10  │
│                                      │
│                      [ ✂ revisão ]   │
└--------------------------------------┘
```

Na aba **Mídia**, uma grade (3 colunas no A54). Vídeos mostram um ícone de play e a duração no canto. Um ponto laranja discreto indica que a mídia tem nota escondida (a nota em si não aparece até o toque longo).

Barra inferior ou botão flutuante discreto: **Revisão do dia**. O puxador não vive nesta tela; ele vive sobre os outros apps.

### 7.3 Busca e filtros

```
┌--------------------------------------┐
│  ←  Buscar                           │
│  [________________]                  │
│  Abas: Tudo | Texto | Mídia          │
│  Etiquetas: [japonês] [pix] +        │
│                                      │
│  resultados à medida que digita      │
└--------------------------------------┘
```

### 7.4 Ficha de um texto

```
┌--------------------------------------┐
│  ←   Texto              📌  🗑  ⋮   │
│                                      │
│  今日は新しい言葉を勉強しましたか？  │
│                                      │
│  origem: recorte  ·  3 dez 14:32     │
│  [ ver recorte ligado ]              │
│                                      │
│  pasta: Japonês    cor: だいだい     │
│  etiquetas: [estudo] [+]             │
│                                      │
│  [ Copiar ]  [ Compartilhar ]        │
│  [ Exportar para cartões ]           │
└--------------------------------------┘
```

O texto é editável com um toque. **Exportar para cartões** gera um CSV (frente/verso) ou texto puro, via folha de compartilhamento — para o 橙竜さま mandar ao fluxo de flashcards. No MVP, o verso pode ficar em branco ou repetir o mesmo texto; ele completa depois.

### 7.5 Ficha de uma mídia

```
┌--------------------------------------┐
│  ←   Mídia              📌  🗑  ⋮   │
│                                      │
│  ┌--------------------------------┐  │
│  │                                │  │
│  │         (imagem ou vídeo)      │  │
│  │     notas ESCONDIDAS           │  │
│  │                                │  │
│  └--------------------------------┘  │
│  segure para ver as notas            │
│                                      │
│  origem: compartilhar · 3 dez 14:40  │
│  [ ver texto ligado ]                │
│  pasta / cor / etiquetas             │
└--------------------------------------┘
```

Toque simples na imagem: zoom/pan. Toque no vídeo: reproduzir no próprio app, com controles mínimos, sem enviar para a internet. Toque longo: ver seção 8.3.

### 7.6 Overlay de captura (puxador)

Não é uma Activity comum. É uma sobreposição em tela cheia, sobre o app que está aberto.

```
(a tela do app atual CONGELA numa foto)

┌--------------------------------------┐
│  Recortar                      [ ✕ ] │
│                                      │
│       ┌---------------┐              │
│       │               │              │
│       │   (retângulo) │              │
│       └---------------┘              │
│                                      │
│  solte para salvar                   │
└--------------------------------------┘
```

Ao soltar, um sheet baixo (não abre o app inteiro):

```
┌--------------------------------------┐
│  Recorte salvo                       │
│  [miniatura]  texto detectado...     │
│               (editável)             │
│  ☑ salvar texto    ☑ salvar recorte  │
│  [ Ajustar ]              [ OK ]     │
└--------------------------------------┘
```

Se não houver texto, o sheet mostra só o recorte e um campo vazio, caso ele queira anotar na hora. **OK** dispensa o overlay e volta ao app anterior. Um toast confirma: “Salvo no PlumaNote”.

### 7.7 Revisão do dia

```
┌--------------------------------------┐
│  ←  Revisão do dia                   │
│  Quinta, 3 de dezembro               │
│  12 itens de hoje, nenhum fixado     │
│                                      │
│  [ Selecionar ]  [ Apagar o resto ]  │
│                                      │
│  ☑  texto  pix...                    │
│  ☐  imagem (miniatura)               │
│  ☑  texto  今日は...                 │
│                                      │
│  deslize para a esquerda: lixeira    │
│  deslize para a direita: manter      │
│                                      │
│  [ Manter selecionados, apagar o     │
│    restante de hoje ]                │
└--------------------------------------┘
```

Itens **fixados** não entram no “apagar o resto”. Desfazer aparece num snackbar por alguns segundos e continua valendo na lixeira.

### 7.8 Pastas e etiquetas

Tela simples, lista de pastas com contagem, cor e um campo para criar. Nada de árvore profunda no MVP (uma pasta por item).

### 7.9 Ajustes

```
┌--------------------------------------┐
│  ←  Ajustes                          │
│                                      │
│  Puxador                             │
│    [x] Ativo                         │
│    Lado: direita / esquerda          │
│    Tamanho: fino / médio             │
│                                      │
│  Compartilhar                        │
│    Dica: como fixar no topo do       │
│    painel da Samsung (texto curto)   │
│                                      │
│  Capturas de tela                    │
│    [ ] Importar pasta Screenshots    │
│        (opcional; ver MVP vs depois) │
│                                      │
│  Revisão do dia                      │
│    [ ] Lembrete local às [ 21:00 ]   │
│                                      │
│  Dados                               │
│    Exportar cópia de segurança       │
│    Restaurar de um arquivo           │
│    Esvaziar lixeira                  │
│                                      │
│  Sobre                               │
│    versão, licença, código aberto    │
│    “Tudo fica neste aparelho.”       │
└--------------------------------------┘
```

### 7.10 Receptor de Compartilhar (sem tela)

Não há interface cheia. Uma Activity transparente processa o envio, copia o conteúdo para o armazenamento do app, mostra um toast e se encerra. O PlumaNote não vem para a frente, não entra na recência, não interrompe o app de origem.

Toasts:

- texto ou link: “Salvo em Texto”
- imagem ou vídeo: “Salvo em Mídia”
- os dois juntos: “Salvo em Texto e Mídia”
- vários itens: “Salvos n itens no PlumaNote”
- erro: “Não foi possível salvar”

---

## 8. Fluxos

### 8.1 Compartilhar (fluxo central do MVP)

Este fluxo é tão importante quanto o puxador. Precisa funcionar no primeiro dia, mesmo antes das permissões de overlay e acessibilidade.

**Passo a passo do 橙竜さま**

1. Em qualquer app, ele segura um texto, um link, uma imagem ou um vídeo.
2. Escolhe **Compartilhar**.
3. Escolhe **PlumaNote** na lista (no A54, pode deixar o ícone fixado no topo; ver abaixo).
4. O conteúdo é salvo na aba certa. O app de origem permanece aberto. Aparece só o toast.

**Roteamento**

| Conteúdo recebido | Destino |
| --- | --- |
| `text/plain`, `text/html`, `text/*`, URL em `EXTRA_TEXT` ou `text/uri-list` | aba **Texto** (links ficam tocáveis na ficha) |
| `image/*` | aba **Mídia**, tipo IMAGEM |
| `video/*` | aba **Mídia**, tipo VÍDEO (miniatura + duração) |
| `ACTION_SEND` com texto **e** `EXTRA_STREAM` | os dois, **ligados** |
| `ACTION_SEND_MULTIPLE` | um item por arquivo; textos concatenados só se vierem como um único `EXTRA_TEXT` |

**Implementação (para a Luna)**

- Activity `ShareReceiverActivity`:
  - tema `Theme.Translucent.NoTitleBar` (ou equivalente Compose, janela transparente);
  - `android:exported="true"`;
  - `android:excludeFromRecents="true"`;
  - `android:noHistory="true"`;
  - `android:taskAffinity=""` e `android:launchMode="singleInstance"` (não puxa a tarefa principal do app para a frente);
  - `android:finishOnTaskLaunch="true"`.
- Intent filters no manifesto, `DEFAULT` (sem `LAUNCHER` neste componente):

```
ACTION_SEND          text/*, image/*, video/*
ACTION_SEND_MULTIPLE image/*, video/*, text/*
```

- Copiar **imediatamente** o `content://` de `EXTRA_STREAM` para o armazenamento privado do app (`files/media/…`). A permissão da URI costuma valer só enquanto a Activity está viva. Não guardar só o URI de origem.
- Vídeos podem ser grandes: copiar em coroutine, toast “Salvando…” se passar de ~400 ms, e não deixar a Activity morrer antes de terminar a cópia. Se o arquivo passar de 200 MB, avisar no toast e mesmo assim tentar, salvo erro de espaço.
- Não pedir permissões extras para este fluxo. O `FLAG_GRANT_READ_URI_PERMISSION` do remetente basta.
- Deduplicar de forma simples: se o mesmo texto for compartilhado de novo em até 2 minutos, não criar outro item; o toast vira “Já estava em Texto”. Para mídia, hash rápido do arquivo (tamanho + primeiros/últimos bytes, ou SHA-256 se o custo for aceitável).

**Fixar no topo do painel da Samsung (One UI)**

O app **não consegue se fixar sozinho**. É um gesto do usuário, e vale a pena ensinar no onboarding e nos Ajustes, porque ele disse que vai usar isso o tempo todo:

1. Abra o painel **Compartilhar** em qualquer app.
2. No A54 (One UI), mantenha pressionado o ícone do PlumaNote (ou use o lápis / “Editar” do painel, conforme a versão).
3. Escolha **Fixar** / **Pin**. O ícone passa a aparecer no topo, entre os destinos frequentes.

O texto da dica no app deve ser curto e em pt-BR. Se a rótulo exato da One UI no aparelho dele for outro, ajusta-se depois de um teste no A54.

### 8.2 Captura pelo puxador (Seleção inteligente)

1. O puxador fica visível sobre os outros apps, depois de concedidas as permissões de overlay e acessibilidade.
2. Toque no puxador.
3. No mesmo instante o serviço de acessibilidade chama `AccessibilityService.takeScreenshot()` (API 30+), fotografa a árvore de nós (`windows` + `getRootInActiveWindow`) com `getBoundsInScreen`, e o overlay mostra essa foto **congelada**. O 橙竜さま recorta sobre a imagem parada, não sobre uma tela que muda.
4. Ele arrasta o retângulo e solta.
5. O recorte da bitmap vai para **Mídia**.
6. O texto é extraído em duas camadas, nesta ordem:
   1. **Texto exato dos nós de acessibilidade** cujo retângulo na tela intersecta a seleção. Usar `text`, e se vazio `contentDescription`, `hintText` quando fizer sentido. Preservar a ordem de leitura (cima para baixo, esquerda para direita). Esse é o caminho que resolve as caixas das quais não se consegue selecionar o texto.
   2. **OCR no dispositivo com ML Kit**, se a camada 1 vier vazia ou claramente pobre (poucos caracteres em relação à área). Rodar o reconhecedor **japonês** (`JapaneseTextRecognizerOptions`) e o latino, e unir o resultado. Tudo offline. Texto em japonês reconhecido leva a etiqueta automática `日本語` e o botão **Exportar para cartões** já na ficha.
7. Sheet de confirmação (7.6). Salvar. Toast. Voltar ao app anterior.

O puxador não captura a si mesmo: escondê-lo antes do screenshot. Janelas `FLAG_SECURE` (banco, Netflix, etc.) falham com honestidade: “Esta tela não permite recorte.”

### 8.3 Notas por toque longo

1. Na grade ou na ficha, a mídia aparece **limpa**, sem escrita por cima.
2. Um ponto laranja discreto, só se já existir nota, avisa que há algo escondido.
3. Toque longo (≈ 400 ms): as observações e escritas surgem sobre a mídia. Em vídeo, o quadro atual pausa e as notas aparecem por cima.
4. Soltar ou um toque fora: as notas escondem de novo.
5. Com as notas visíveis, um botão **Editar** abre o editor: texto livre e, se a pergunta 1 confirmar, traço à mão com a cor だいだいいろ (e borracha). As escritas **não são queimadas** no arquivo original. Ficam num overlay (tabela `annotations` + opcionalmente um arquivo de traços). Exportar “imagem com notas” é uma ação explícita, depois do MVP se precisar.
6. No MVP, o mínimo obrigatório é a **nota de texto** escondida no toque longo. O desenho sobre a imagem é o desejável; ver pergunta 1.

### 8.4 Revisão do dia

1. Entrada pela tela inicial, ou pelo lembrete local (se ele ligar).
2. Lista só os itens **criados hoje** (fuso do aparelho, America/Sao_Paulo no A54), excluídos os já fixados.
3. Seleção múltipla, deslizar para a lixeira, deslizar para manter, e o atalho **Manter selecionados, apagar o restante de hoje**.
4. Snackbar de desfazer. Nada é apagado de vez no mesmo instante: vai para a lixeira.

### 8.5 Área de transferência (só em primeiro plano)

A partir do Android 10, um app comum **não lê a área de transferência em segundo plano**. Isso vale mesmo com um serviço em primeiro plano ou uma notificação permanente. Por isso o PlumaNote **não promete** gravar tudo o que ele copia com o Gboard enquanto usa outro app.

O que o MVP faz: com o PlumaNote **aberto e visível**, um listener de `ClipboardManager` captura texto e, quando o clip trouxer URI de imagem, a imagem. Um aviso discreto na tela inicial, só na primeira vez: “A área de transferência só é lida enquanto o app está aberto. Para o resto, use Compartilhar ou o puxador.”

### 8.6 Importação da pasta Capturas de tela (opcional, ver MVP vs depois)

Se ativada, um `ContentObserver` no MediaStore observa `DCIM/Screenshots` (caminho típico da Samsung) e importa arquivos novos para **Mídia**, com origem `screenshot`. Precisa da permissão de fotos. No Android 14+, preferir o acesso parcial (`READ_MEDIA_VISUAL_USER_SELECTED`) e pedir a pasta certa. Desligada por padrão.

### 8.7 Cópia de segurança e restauração

- **Exportar:** um arquivo `.plumanote.zip` (ou `.zip` comum) com `manifest.json` (versão do esquema), o dump do Room em JSON e a pasta `media/`. O 橙竜さま guarda onde quiser (Drive, cabo, outro folder). O app não envia sozinho para nuvem nenhuma.
- **Restaurar:** escolhe o arquivo, confirma se mescla ou substitui.
- Sem senha no MVP (ver “depois”).

---

## 9. Permissões e por quê

| Permissão / ajuste | Para quê | Obrigatória? |
| --- | --- | --- |
| Nenhuma especial | Fluxo **Compartilhar** e uso normal do app | — |
| `SYSTEM_ALERT_WINDOW` (“Aparecer sobre outros apps”) | Puxador e overlay de recorte | Só para o puxador |
| Serviço de acessibilidade, com `canTakeScreenshot` e `canRetrieveWindowContent` | Screenshot sem o diálogo de MediaProjection a cada captura; leitura do texto exato dos nós na área recortada | Só para o puxador |
| `POST_NOTIFICATIONS` | Lembrete local da Revisão do dia | Não |
| `READ_MEDIA_IMAGES` / acesso seletivo | Importação da pasta Capturas de tela | Não, e só se essa opção existir na build |
| `FOREGROUND_SERVICE` (tipo especial, se o One UI matar o overlay) | Manter o puxador vivo com uma notificação mínima e silenciosa, só se os testes no A54 exigirem | Evitar no começo; acrescentar se a Samsung matar o puxador |
| `INTERNET` | — | **Não declarar no MVP** |

**Sideload e Android 13+ (importante no A54).** Serviços de acessibilidade de apps instalados fora da loja caem em **Configurações restritas**. O caminho típico:

1. Ajustes > Aplicativos > PlumaNote.
2. Menu ⋮ > **Permitir configurações restritas**.
3. Só então dá para ligar o serviço em Acessibilidade.

O onboarding precisa dizer isso com clareza, em pt-BR, antes de mandá-lo para a tela de acessibilidade. Sem esse passo, o interruptor aparece desabilitado e parece um bug.

**Bateria da Samsung.** Pedir, nos ajustes do app, para o 橙竜さま colocar o PlumaNote como “sem restrições” em segundo plano, se o puxador desaparecer depois de um tempo.

**Por que acessibilidade, e não MediaProjection.** Num app da loja, cada recorte pediria “gravar a tela, você permite?”. Como o app é pessoal e sideload, `AccessibilityService.takeScreenshot()` (Android 11+) evita essa pergunta repetida. O serviço deve se declarar com descrição honesta: ferramenta pessoal de recorte e leitura de texto na tela, não um keylogger. Só captura no momento do toque no puxador, nunca em segundo plano por conta própria.

---

## 10. Arquitetura e stack

Sugestão fechada para o MVP, para a Luna não ter que escolher no escuro:

| Camada | Escolha |
| --- | --- |
| Linguagem | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Navegação | Navigation Compose |
| Min SDK | **30** (Android 11), por causa de `takeScreenshot` |
| Target / compile SDK | 35 ou 36, o que estiver estável no Android Studio do momento |
| Injeção | Hilt (ou Koin, se ela preferir; um só) |
| Banco | Room |
| Preferências | DataStore |
| Fundo | Coroutines + WorkManager (só se houver importação de prints ou lembrete) |
| OCR | ML Kit Text Recognition no dispositivo: artefato latino **e** `text-recognition-japanese`. Sem chamada de rede. Baixar os modelos junto do APK (bundled), não no Play Services dinâmico, para o sideload funcionar offline. |
| Imagens | Coil |
| Vídeo (ficha) | `androidx.media3` (ExoPlayer), playback local |
| Overlay | `WindowManager` + `TYPE_APPLICATION_OVERLAY` |
| Testes | unitários da regra de roteamento do Compartilhar e da interseção de nós; um teste instrumentado do receptor, se couber |

Pacotes sugeridos:

```
app.toryu.plumanote
  ui          telas Compose, tema
  share       ShareReceiverActivity (fluxo silencioso)
  capture     puxador, overlay, recorte
  a11y        AccessibilityService, árvore de nós, screenshot
  ocr         ML Kit (ja + latn)
  data        Room, arquivos, repositório, backup
  review      Revisão do dia
  settings
```

O serviço de acessibilidade é o mais delicado: código curto, sem lógica de interface pesada, e um contrato claro com o overlay (`TakeScreenshotCallback` + snapshot dos nós no mesmo instante).

---

## 11. Armazenamento

Tudo em armazenamento **privado do app** (`context.filesDir` e o banco Room). Nada na galeria pública, para prints e vídeos compartilhados não vazarem para outros apps.

### 11.1 Arquivos

```
files/
  media/          originais (jpg/png/webp, mp4, etc.)
  thumbs/         miniaturas
  annotations/    traços, se existirem
  export/         zips gerados temporariamente
```

Nomes internos: `{itemId}_{sha12}.{ext}`. Apagar o arquivo quando o item sair da lixeira de vez.

### 11.2 Room (esquema mínimo)

**Item**

- `id` (UUID)
- `type`: `TEXT` \| `IMAGE` \| `VIDEO`
- `body` (texto; em mídia, o OCR ou a legenda)
- `filePath`, `thumbPath`, `mime`, `durationMs`, `width`, `height`, `byteSize`
- `source`: `share` \| `capture` \| `clipboard` \| `screenshot`
- `createdAt`, `updatedAt`
- `folderId`, `color`, `pinned`
- `deletedAt` (nulo se ativo)
- `linkedItemId` (o par texto/mídia, se houver)
- `hasHiddenNote` (cache para o ponto laranja)
- `contentHash` (deduplicação)

**Folder**, **Tag**, **ItemTag**

**Annotation**

- `itemId`, `body` (texto da nota), `strokesPath` (opcional), `updatedAt`

Índices: `createdAt`, `type`, `deletedAt`, `pinned`, FTS no `body` (Room FTS4/FTS5) para a busca.

---

## 12. MVP vs depois

### MVP (0.1.0) — o que a Luna constrói agora

- Compartilhar silencioso (texto, link, imagem, vídeo, múltiplos), toast, sem abrir o app.
- Dica de como fixar o ícone no painel da Samsung.
- Puxador + recorte congelado + texto por acessibilidade + OCR (latim e japonês) + sheet de confirmação.
- Abas **Texto** e **Mídia**, pastas, etiquetas, cores, fixar, busca.
- Ligação entre recorte/texto da mesma captura ou do mesmo envio.
- Notas de texto escondidas no toque longo da mídia.
- Revisão do dia (seleção, deslize, apagar o resto; itens fixados preservados).
- Clipboard só com o app em primeiro plano, com o aviso honesto.
- Exportar / restaurar zip local.
- Exportar texto (em especial japonês) para CSV ou texto, via Compartilhar.
- Onboarding das permissões, incluindo configurações restritas.
- APK para sideload no A54. Sem internet no manifesto.

### Depois (não atrasar o MVP)

- Importação automática da pasta Capturas de tela.
- Desenho à mão sobre a imagem (se a pergunta 1 confirmar, pode entrar ainda no MVP).
- Lembrete da revisão (é pequeno; pode entrar no MVP se o resto estiver estável).
- Atalhos de compartilhamento direto (Sharing Shortcuts).
- Cópia de segurança com senha.
- Widget, e um teclado ou expansor, se um dia ele quiser o “copiou, já era” de verdade.
- Publicação no F-Droid.
- Melhorias de deduplicação e organização (álbuns por gesto, etc.).

---

## 13. Riscos e limitações (com honestidade)

- **A área de transferência em segundo plano não é possível** num app comum desde o Android 10. Quem disser o contrário está contornando com teclado, acessibilidade abusiva ou falha do sistema. O PlumaNote não vai por esse caminho. Compartilhar e o puxador são as entradas confiáveis.
- **Configurações restritas** no sideload: se o onboarding não explicar, o puxador “não liga”.
- **One UI e bateria** podem matar o overlay. Testar no A54 de verdade e, se preciso, notificação permanente opcional.
- **`FLAG_SECURE`** e alguns jogos ou apps com canvas próprio: não há screenshot, e a árvore de nós vem vazia. O OCR só funciona se o screenshot existir. Avisar, não fingir.
- **WebView, texto em imagem e fontes decorativas:** a acessibilidade às vezes não vê o texto; o OCR assume. O OCR erra, sobretudo em letra manuscrita, baixo contraste ou furigana pequena. O texto é sempre editável.
- **Vídeos grandes** ocupam o armazenamento privado. A Revisão do dia existe também por isso.
- **Acessibilidade não é keylogger.** O serviço só age no toque do puxador. Qualquer leitura contínua da tela estaria fora do combinado.
- **Play Store, no futuro, é difícil.** A política da Google restringe `AccessibilityService` a apps cuja finalidade principal é acessibilidade (ou categorias muito estreitas). Um recortador pessoal tende a ser recusado na loja. Sideload e F-Droid são os caminhos naturais. Não prometer ida à Play.
- **ML Kit empacotado** aumenta o APK (dezenas de MB com o modelo japonês). É o preço de funcionar offline no sideload.
- **Nomes vizinhos** (PlumNote, Plume Note) não impedem o uso, mas podem confundir numa busca de loja, se um dia houver loja.

---

## 14. Perguntas em aberto para o 橙竜さま

Poucas, só o que muda o que a Luna constrói agora. Em cada uma, o fallback vale até ele responder.

1. **Anotações na mídia:** no toque longo, basta a nota em texto, ou você também quer desenhar / escrever à mão por cima da imagem?  
   *Fallback:* só texto no MVP; o desenho fica preparado no modelo de dados, para entrar em seguida.

2. **Importar sozinho a pasta Capturas de tela da Samsung:** entra neste primeiro pacote, ou depois? Se entrar, nasce desligada?  
   *Fallback:* depois do MVP, e desligada por padrão.

3. **Revisão do dia:** você prefere só entrar no app quando quiser, ou um lembrete local à noite (por exemplo 21:00, ajustável)?  
   *Fallback:* entrada manual no MVP; o interruptor do lembrete pode existir já desligado.

4. **Licença do repositório:** GPL-3.0, ou Apache-2.0 / MIT, mais permissiva?  
   *Fallback:* pendente. A Luna não publica o repositório até isso estar decidido; o código pode nascer localmente.

---

## 15. Critérios de aceite do MVP

O pacote está pronto para o A54 quando tudo abaixo for verdade:

1. Segurar um texto, um link, uma imagem ou um vídeo em outro app, escolher Compartilhar > PlumaNote, e o item aparecer na aba certa **sem o PlumaNote abrir**. Só um toast.
2. Vários arquivos de uma vez (`SEND_MULTIPLE`) salvam todos.
3. O onboarding ensina a fixar o PlumaNote no topo do painel Compartilhar da Samsung.
4. Com overlay e acessibilidade (incluindo configurações restritas) ligados, o puxador recorta a tela, salva a imagem em Mídia e o texto em Texto, inclusive em caixa que não deixa selecionar.
5. Texto em japonês no recorte pode ser lido offline (nós ou OCR) e exportado para cartões.
6. As notas de uma mídia **não aparecem** até o toque longo, e somem quando ele solta.
7. A Revisão do dia lista só o de hoje, preserva os fixados, apaga em lote e permite desfazer.
8. Sem o app aberto, copiar no Gboard **não** grava sozinho — e o app não finge que grava.
9. Exportar e restaurar um zip local recupera textos, mídias e notas.
10. O manifesto não tem `INTERNET`. Não há conta, nuvem ou telemetria.
11. Instalação por sideload no Galaxy A54, em tema escuro com acento だいだいいろ.

---

## 16. Fora de escopo do MVP

Teclado próprio, leitura contínua da área de transferência, sincronização, conta, loja da Google, sobreposição de anúncios, rede social, e qualquer envio automático para a nuvem.

## Decisões do Tōryū (03/12/2026)
1. Notas no toque longo: **texto e desenho à mão** sobre a imagem, já no MVP.
2. Importar a pasta Capturas de tela: **já no primeiro pacote** (com interruptor nos ajustes).
3. Revisão do dia: **só manual**, sem lembrete.
4. Licença: **MIT**.
5. Fundo do app personalizável (pedido em 03/12): nos ajustes, escolher cor sólida ou imagem da galeria como fundo, com escurecimento ajustável para manter a legibilidade.

## Versão 1.1 (pedidos de 03/12/2026)
6. **Salvar na Pluma no menu de seleção**: ao selecionar um texto em qualquer app, o menu mostra "Salvar na Pluma" (`ACTION_PROCESS_TEXT`, text/plain). Salva em silêncio, como o Compartilhar, e não altera o texto do outro app.
7. **Bolha flutuante** (interruptor nos Ajustes, permissão "Aparecer sobre outros apps"): bolha pequena e discreta na borda; o toque abre um painel tipo clipboard de teclado (folha arredondada, rolagem sem limite) com Texto, Mídia e **abas criadas e renomeadas pelo usuário**. Tocar num item cola no campo focado pelo serviço de acessibilidade (`ACTION_PASTE`; se o app ignorar, `ACTION_SET_TEXT` na posição do cursor). Imagem: vai para a área de transferência como Uri e a Pluma tenta colar; como não há confirmação, aparece "Não colou? Compartilhar" por alguns segundos. O painel tem "Salvar copiado" (com o painel em foco, o Android permite ler a área de transferência).
8. **Visual redesenhado**: Material 3 / Material You (cor dinâmica quando disponível), cantos bem arredondados, muito respiro, ícones finos, animações suaves. Tela principal só com abas e lista; o resto em menus, toque longo e Ajustes (com seção "Avançado"). Tema claro/escuro segue o sistema; o fundo personalizável continua (no app e no painel). Miniaturas reduzidas em disco + cache em memória, listas preguiçosas, banco aberto só no primeiro uso.

## Versão 1.2 (pedidos de 03/12/2026)
9. **Balão ao selecionar texto**: ao selecionar texto em qualquer app, um chip pequeno da Pluma (pena + "Salvar") aparece acima da seleção, numa janela `TYPE_ACCESSIBILITY_OVERLAY` do serviço de acessibilidade existente. Eventos assinados: `typeViewTextSelectionChanged`, `typeViewScrolled`, `typeWindowStateChanged` (nunca `typeViewTextChanged`). O trecho vem do texto do nó + `textSelectionStart/End`, com o texto do evento (`fromIndex/toIndex`) como reserva; campos de senha são ignorados. Posição pelos retângulos dos caracteres (`EXTRA_DATA_TEXT_CHARACTER_LOCATION_KEY`), senão pelos limites do nó; o chip fica acima da barrinha Copiar/Colar e é reposicionado se a tela se mexer (teclado subindo). Toque = salvar como em "Salvar na Pluma" (toast + vibração). Some em 4 s, ao desfazer a seleção, ao rolar ou ao trocar de app. Interruptor "Balão ao selecionar texto" (ligado por padrão).
10. **Menu de seleção**: o item passa a se chamar **Pluma** (rótulo curto). O One UI mostra poucos itens na barrinha e manda o resto para o ⋮; rótulos longos e apps com menu próprio (WhatsApp, Instagram, Flutter, jogos) escondem ou não mostram itens de `PROCESS_TEXT`. O balão cobre esses casos onde a seleção é exposta à acessibilidade.

## Versão 1.3 (pedidos de 03/12/2026)
11. **Baixador de vídeos**: link do YouTube, Kick, Instagram, X ou Facebook chegando pelo Compartilhar, pelo item **Pluma** ou pelo chip do balão vira download para Mídia (serviço em primeiro plano `dataSync`, notificação de progresso discreta com Cancelar). Falha → o link é salvo em Texto e a notificação diz o motivo. Ajustes → Downloads: liga/desliga, qualidade (Melhor até 1080p padrão, 720p, 480p), Só áudio, Atualizar o yt-dlp, Importar cookies.txt (Netscape), Entrar numa conta (WebView na página oficial; Instagram, Facebook, X) e Apagar cookies. Cookies guardados só no aparelho, AES-256-GCM com chave no Android Keystore, em `noBackupFilesDir`; para cada download vai um arquivo temporário apagado logo depois.
12. **Licença (decisão de 03/12/2026)**: a Pluma continua **MIT**. Caminho escolhido sem código GPL: yt-dlp em Python (Unlicense; o *wheel* do PyPI só contém código Unlicense, enquanto os executáveis PyInstaller trazem GPLv3+) rodando no Chaquopy (MIT; CPython PSF). **Não** usados: youtubedl-android e Seal (GPL-3.0), ffmpeg-kit (LGPL-3.0, arquivado) e builds de ffmpeg. Sem ffmpeg, áudio e vídeo separados são juntados pelo MediaMuxer do Android (MP4: H.264/HEVC/AV1 + AAC; WebM: VP8/VP9 + Opus/Vorbis); HLS (MPEG-TS/fMP4) é reempacotado em MP4. Detalhes em `NOTICE.md`.
13. **App leve**: um APK por ABI (sabores `arm64` para o Galaxy A54 e `x86_64` para o emulador). O Play Feature Delivery só funciona com instalação pela Play Store, então em sideload o "módulo sob demanda" é o próprio yt-dlp: o wheel (~3 MB) é baixado do PyPI no primeiro uso (ou no botão Atualizar), conferido pelo SHA-256 que o PyPI publica, e guardado em `noBackupFilesDir/ytdlp`. O APK leva só o Python (≈18 MB descompactado, sem pacotes pip).

## Versão 1.3.1 (correção de 03/12/2026)
14. **Login embutido (WebView) corrigido**: a tela preta vinha da WebView hospedada num `AndroidView` do Compose (altura 0 para `height:100%` nas páginas). A WebView agora fica num layout de Views (o Compose só desenha a barra de cima e o aviso de erro). Ajustes da WebView: JavaScript, DOM storage, cookies (inclusive de terceiros), force-dark/escurecimento algorítmico desligados, user-agent derivado do padrão do aparelho sem `; wv`/`Version/4.0`, sem o cabeçalho `X-Requested-With`, WebChromeClient (progresso e popups na mesma tela), redirecionamentos http(s) dentro da WebView e erro com "Tentar de novo". Plano B: passo a passo para importar cookies.txt nos Ajustes e na mensagem de erro. O login só vale com todos os cookies-chave (sessionid; auth_token; c_user e xs).

## Versão 1.4.0 (pedidos de 04/12/2026)
15. **Recorte pela bolha**: toque longo na bolha (tempo padrão do Android, com vibração) abre o mesmo fluxo de recorte (takeScreenshot + overlay + texto da tela/OCR); a bolha some durante o print e volta depois. Toque = painel; arrastar = mover (passar do limiar de toque cancela o toque longo). A **barra lateral (puxador) e seus ajustes foram removidos**; os valores antigos ficam esquecidos nas preferências. A classe do serviço continua `PuxadorService` para o Android manter a acessibilidade já concedida (o interruptor é guardado pelo nome do componente).
16. **Bloco do painel rápido: "Recortar"**. Escolhido porque, sem a barra lateral, é o único jeito de recortar em um toque sem a bolha (que exige sobreposição e serviço em primeiro plano) e funciona por cima de vídeo/jogo em tela cheia. "Salvar o copiado" foi descartado (o Android 10+ não deixa ler a área de transferência a partir de um bloco) e "abrir o app" já é o ícone. Estado: ATIVO com a acessibilidade ligada; INATIVO ("Desligado") sem ela, e o toque abre os ajustes de acessibilidade (`startActivityAndCollapse` com PendingIntent no Android 14+). No toque ativo, o serviço recolhe a cortina (`GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE`) e espera 550 ms antes do print.
17. **Japonês → romaji + tradução pt**: em itens com kana/kanji (texto ou OCR da mídia). Romaji: Kuromoji 0.9.0 (Apache-2.0) com IPADIC; o código vai no APK, o dicionário (13 MB) é **baixado sob demanda** do Maven Central (`kuromoji-ipadic-0.9.0.jar`, SHA-256 fixo) e lido de dentro do .jar; Hepburn modificado em Kotlin próprio (mácron nas vogais longas, *ei* mantido, partículas wa/e/o, *n'*). Tradução: ML Kit Translation (ja→pt, passando pelo inglês), modelos baixados pelo ML Kit quando o usuário toca em *Baixar* (~110 MB no aparelho); depois offline. Cache por item em `files/japones/cache/<id>.json` com hash do texto (editar refaz). Custo no APK: +7,2 MB (quase tudo a biblioteca nativa do ML Kit Translation, `libtranslate_jni.so`); embutir o dicionário somaria +13 MB.
18. **Enviar ao assistente**: toque longo num item (primeira opção da folha) e ⋮ das fichas. Pacote e tipos conferidos no AndroidManifest do Grok 1.2.61 (versionCode 11261200), assinado pela chave do Google Play: `ai.x.grok`, atividade `ai.x.grok.main.GrokActivity`, ACTION_SEND/SEND_MULTIPLE com application/\*, audio/\*, image/\*, text/\*, video/mp4, video/quicktime. No aparelho decide o PackageManager (`queryIntentActivities` com `setPackage`); se não houver alvo, abre a escolha de app (sem a própria Pluma). `<queries><package android:name="ai.x.grok"/>` no manifesto.

### Ideia futura: teclado próprio (IME)
Fica **fora** por enquanto, para o 橙竜さま não precisar trocar de teclado. Se um dia fizer sentido: um teclado leve da Pluma com a mesma faixa de abas do painel, colando direto pelo `InputConnection` (sem acessibilidade e com imagens via `commitContent`), e alternância rápida com o teclado de sempre pelo botão de troca de teclado.
