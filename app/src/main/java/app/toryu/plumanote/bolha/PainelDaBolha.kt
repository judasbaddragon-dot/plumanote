package app.toryu.plumanote.bolha

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.toryu.plumanote.data.Aba
import app.toryu.plumanote.data.Item
import app.toryu.plumanote.data.Tipo
import app.toryu.plumanote.logic.RegrasDeTexto
import app.toryu.plumanote.ui.FundoDoApp
import app.toryu.plumanote.ui.LinhaDeMidia
import app.toryu.plumanote.ui.LinhaDeTexto
import app.toryu.plumanote.ui.Miniatura
import app.toryu.plumanote.ui.Pilula
import app.toryu.plumanote.ui.repo
import kotlinx.coroutines.launch

/** O que a barra de baixo do painel está mostrando (sem diálogos: a janela é flutuante). */
private sealed class Modo {
    data object NovaAba : Modo()
    data class Renomear(val aba: Aba) : Modo()
    data class Acoes(val item: Item) : Modo()
    data class Mover(val item: Item) : Modo()
}

/**
 * Painel da bolha: uma folha arredondada que sobe de baixo, com o mesmo visual do app (e o
 * mesmo fundo personalizado). Abas Texto, Mídia e as do usuário; a lista não tem limite.
 *
 * Toque = colar no campo focado. Toque longo = ações (compartilhar, mover de aba, fixar, lixeira).
 * Toque longo numa aba do usuário = renomear ou apagar. "+" = nova aba.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PainelDaBolha(
    acessivel: Boolean,
    abaInicial: String,
    recado: String?,
    aoMudarAba: (String) -> Unit,
    aoFechar: () -> Unit,
    aoColar: (Item) -> Unit,
    aoCompartilhar: (Item) -> Unit,
    aoSalvarCopiado: (aba: String?) -> Unit,
) {
    var aba by remember { mutableStateOf(abaInicial) }
    var modo by remember { mutableStateOf<Modo?>(null) }
    val abas by repo.dao.observarAbas().collectAsState(initial = emptyList())
    if (aba != "texto" && aba != "midia" && abas.isNotEmpty() && abas.none { it.id == aba }) aba = "texto"
    val itens by remember(aba) {
        when (aba) {
            "texto" -> repo.dao.observarAba(listOf(Tipo.TEXT), null, 0L, false)
            "midia" -> repo.dao.observarAba(listOf(Tipo.IMAGE, Tipo.VIDEO), null, 0L, false)
            else -> repo.dao.observarAbaDoUsuario(aba)
        }
    }.collectAsState(initial = null)
    val abaDoUsuario = aba.takeIf { it != "texto" && it != "midia" }
    // Quando entra um item novo (ex.: "Salvar copiado"), a lista volta ao topo para mostrá-lo.
    val rolagem = rememberLazyListState()
    val primeiro = itens?.firstOrNull()?.id
    LaunchedEffect(primeiro) { if (primeiro != null) rolagem.animateScrollToItem(0) }

    // A folha sobe com uma animação curta ao abrir.
    val entrada = remember { MutableTransitionState(false).apply { targetState = true } }
    val semEfeito = remember { MutableInteractionSource() }

    Box(Modifier.fillMaxSize()) {
        // Véu por cima do app de baixo: tocar fora fecha.
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)).clickable(semEfeito, null) { aoFechar() })
        AnimatedVisibility(
            entrada, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(260)) { it / 3 } + fadeIn(tween(200)),
        ) {
            FundoDoApp(
                Modifier.fillMaxWidth().fillMaxHeight(0.64f).clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                    .clickable(semEfeito, null) { },
            ) {
                Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
                    // Alça
                    Box(
                        Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally).size(36.dp, 4.dp)
                            .clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.outlineVariant),
                    )
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Pluma", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = { aoSalvarCopiado(abaDoUsuario) }) { Text("Salvar copiado") }
                        IconButton(onClick = aoFechar) { Icon(Icons.Outlined.Close, "Fechar") }
                    }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 8.dp, top = 2.dp)) {
                        Pilula("Texto", aba == "texto") { aba = "texto"; aoMudarAba("texto"); modo = null }
                        Pilula("Mídia", aba == "midia") { aba = "midia"; aoMudarAba("midia"); modo = null }
                        abas.forEach { a ->
                            Pilula(a.name, aba == a.id, aoSegurar = { modo = Modo.Renomear(a) }) { aba = a.id; aoMudarAba(a.id); modo = null }
                        }
                        Pilula("+", false) { modo = Modo.NovaAba }
                    }

                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Crossfade(aba, label = "abaDoPainel") { a ->
                            val lista = itens
                            when {
                                lista == null -> Box(Modifier.fillMaxSize())
                                lista.isEmpty() -> Text(
                                    if (a == "texto" || a == "midia") "Nada aqui ainda." else "Aba vazia. Segure um item e mova para cá.",
                                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.Center).padding(32.dp),
                                )
                                a == "midia" -> LazyVerticalGrid(
                                    GridCells.Adaptive(92.dp), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(lista, key = { it.id }) { i ->
                                        Box(
                                            Modifier.aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                .combinedClickable(onLongClick = { modo = Modo.Acoes(i) }) { aoColar(i) },
                                        ) { Miniatura(i, Modifier.fillMaxSize(), 280) }
                                    }
                                }
                                else -> LazyColumn(state = rolagem, contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(lista, key = { it.id }) { i ->
                                        if (i.ehMidia) LinhaDeMidia(i, Modifier.animateItem(), { modo = Modo.Acoes(i) }) { aoColar(i) }
                                        else LinhaDeTexto(i, Modifier.animateItem(), { modo = Modo.Acoes(i) }) { aoColar(i) }
                                    }
                                }
                            }
                        }
                    }

                    // Barra de baixo: ações, nova aba, renomear (no lugar de diálogos).
                    modo?.let { m -> BarraDoModo(m, abas, aoFechar = { modo = null }, aoMudarModo = { modo = it }, aoCompartilhar = aoCompartilhar, aoCriada = { aba = it; aoMudarAba(it) }) }

                    val rodape = recado ?: if (!acessivel) "Para colar direto, ligue a acessibilidade da Pluma. Por enquanto, tocar copia." else null
                    if (rodape != null && modo == null) Text(
                        rodape, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BarraDoModo(
    m: Modo, abas: List<Aba>, aoFechar: () -> Unit, aoMudarModo: (Modo) -> Unit, aoCompartilhar: (Item) -> Unit, aoCriada: (String) -> Unit,
) {
    val escopo = rememberCoroutineScope()
    Column(
        Modifier.fillMaxWidth().padding(12.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(12.dp),
    ) {
        when (m) {
            is Modo.NovaAba, is Modo.Renomear -> {
                val original = (m as? Modo.Renomear)?.aba
                var nome by remember(m) { mutableStateOf(original?.name ?: "") }
                val foco = remember { FocusRequester() }
                LaunchedEffect(m) { runCatching { foco.requestFocus() } }
                OutlinedTextField(
                    nome, { nome = it }, singleLine = true, shape = RoundedCornerShape(16.dp),
                    placeholder = { Text(if (original == null) "Nome da nova aba" else "Novo nome") },
                    modifier = Modifier.fillMaxWidth().focusRequester(foco),
                )
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                    if (original != null) TextButton(onClick = { escopo.launch { repo.apagarAba(original.id) }; aoFechar() }) {
                        Text("Apagar aba", color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = aoFechar) { Text("Cancelar") }
                    TextButton(enabled = nome.isNotBlank(), onClick = {
                        escopo.launch {
                            if (original == null) repo.criarAba(nome)?.let { aoCriada(it.id) } else repo.renomearAba(original, nome)
                        }
                        aoFechar()
                    }) { Text(if (original == null) "Criar" else "Salvar") }
                }
            }
            is Modo.Acoes -> {
                val i = m.item
                Text(
                    i.title ?: RegrasDeTexto.resumo(i.body.ifBlank { if (i.ehMidia) "Mídia" else "" }, 50),
                    style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
                )
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    Pilula("Compartilhar", false) { aoFechar(); aoCompartilhar(i) }
                    Pilula("Mover para aba", false) { aoMudarModo(Modo.Mover(i)) }
                    Pilula(if (i.pinned) "Desafixar" else "Fixar", false) { escopo.launch { repo.fixar(i.id, !i.pinned) }; aoFechar() }
                    Pilula("Lixeira", false) { escopo.launch { repo.paraLixeira(listOf(i.id)) }; aoFechar() }
                    Pilula("Cancelar", false) { aoFechar() }
                }
            }
            is Modo.Mover -> {
                val i = m.item
                Text("Mover para…", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp, bottom = 6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    Pilula(if (i.ehMidia) "Mídia" else "Texto", i.tabId == null) { escopo.launch { repo.moverParaAba(i.id, null) }; aoFechar() }
                    abas.forEach { a -> Pilula(a.name, i.tabId == a.id) { escopo.launch { repo.moverParaAba(i.id, a.id) }; aoFechar() } }
                    Pilula("+ Nova aba", false) { aoMudarModo(Modo.NovaAba) }
                }
            }
        }
    }
}
