package app.toryu.plumanote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.toryu.plumanote.data.Item
import app.toryu.plumanote.data.Tipo
import app.toryu.plumanote.logic.RegrasDaRevisao
import app.toryu.plumanote.logic.RegrasDeTexto
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Revisão do dia (seções 7.7 e 8.4; decisão 3: só manual, sem lembrete).
 * Lista o que foi criado hoje, sem os fixados. Deslizar para a esquerda = lixeira;
 * para a direita = manter. Nada é apagado de vez: tudo vai para a lixeira e dá para desfazer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaRevisao(act: MainActivity) {
    val escopo = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    val inicio = remember { RegrasDaRevisao.inicioDoDia(System.currentTimeMillis()) }
    val deHoje by remember { repo.dao.observarDeHoje(inicio) }.collectAsState(initial = emptyList())
    val fixados by remember { repo.dao.fixadosDeHoje(inicio) }.collectAsState(initial = 0)
    var selecionados by remember { mutableStateOf(setOf<String>()) }
    var mantidos by remember { mutableStateOf(setOf<String>()) }
    var confirmar by remember { mutableStateOf(false) }
    val hoje = remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ptBR)).replaceFirstChar { it.uppercase() } }

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text("Revisão do dia") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = { IconButton(onClick = { act.voltar() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp)) {
            Text(hoje, fontSize = 18.sp)
            Text(
                "${deHoje.size} ${if (deHoje.size == 1) "item" else "itens"} de hoje, " +
                    if (fixados == 0) "nenhum fixado" else "$fixados ${if (fixados == 1) "fixado preservado" else "fixados preservados"}",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.padding(vertical = 6.dp)) {
                TextButton(onClick = { selecionados = if (selecionados.size == deHoje.size) emptySet() else deHoje.map { it.id }.toSet() }) {
                    Text(if (selecionados.size == deHoje.size && deHoje.isNotEmpty()) "Limpar seleção" else "Selecionar todos")
                }
            }
            Dica("Deslize para a esquerda: lixeira · para a direita: manter")
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(deHoje, key = { it.id }) { item ->
                    val estado = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
                        when (v) {
                            SwipeToDismissBoxValue.EndToStart -> {
                                escopo.launch { repo.paraLixeira(listOf(item.id)); desfazer(snack, escopo, listOf(item.id)) }
                                true
                            }
                            SwipeToDismissBoxValue.StartToEnd -> { mantidos = mantidos + item.id; false }
                            else -> false
                        }
                    })
                    SwipeToDismissBox(estado, backgroundContent = {
                        val esquerda = estado.dismissDirection == SwipeToDismissBoxValue.EndToStart
                        Box(
                            Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(if (esquerda) Color(0xFF5A1A1A) else Color(0xFF1A4A2A)).padding(horizontal = 16.dp),
                            contentAlignment = if (esquerda) Alignment.CenterEnd else Alignment.CenterStart,
                        ) { Text(if (esquerda) "lixeira" else "manter") }
                    }) {
                        LinhaDaRevisao(item, item.id in selecionados, item.id in mantidos) {
                            selecionados = if (item.id in selecionados) selecionados - item.id else selecionados + item.id
                        }
                    }
                }
            }
            Button(
                enabled = deHoje.isNotEmpty(), onClick = { confirmar = true },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            ) { Text("Manter selecionados, apagar o restante de hoje") }
        }
    }

    if (confirmar) {
        val ids = RegrasDaRevisao.paraALixeira(deHoje.map { it.id }, selecionados, mantidos)
        AlertDialog(
            onDismissRequest = { confirmar = false },
            title = { Text("Mandar ${ids.size} para a lixeira?") },
            text = { Text("Ficam: os selecionados, os mantidos e os fixados. O resto de hoje vai para a lixeira (dá para desfazer por 30 dias).") },
            confirmButton = {
                TextButton(onClick = {
                    confirmar = false
                    escopo.launch { repo.paraLixeira(ids); selecionados = emptySet(); desfazer(snack, escopo, ids) }
                }) { Text("Apagar o resto") }
            },
            dismissButton = { TextButton(onClick = { confirmar = false }) { Text("Cancelar") } },
        )
    }
}

/** Snackbar com "Desfazer" por alguns segundos. */
private fun desfazer(snack: SnackbarHostState, escopo: CoroutineScope, ids: List<String>) {
    if (ids.isEmpty()) return
    escopo.launch {
        val r = snack.showSnackbar(if (ids.size == 1) "1 item na lixeira" else "${ids.size} itens na lixeira", "Desfazer", duration = SnackbarDuration.Short)
        if (r == SnackbarResult.ActionPerformed) repo.restaurar(ids)
    }
}

@Composable
private fun LinhaDaRevisao(item: Item, selecionado: Boolean, mantido: Boolean, aoTocar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surface).clickable { aoTocar() }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(selecionado, { aoTocar() })
        if (item.ehMidia) {
            AsyncImage(repo.arquivo(item.thumbPath ?: item.filePath), null, Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Crop)
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            val tipo = when (item.type) { Tipo.TEXT -> "texto"; Tipo.VIDEO -> "vídeo"; else -> "imagem" }
            Text(tipo + "  ·  " + quando(item.createdAt) + if (mantido) "  ·  ✓ mantido" else "", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (item.body.isNotBlank()) Text(RegrasDeTexto.resumo(item.body, 80), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
