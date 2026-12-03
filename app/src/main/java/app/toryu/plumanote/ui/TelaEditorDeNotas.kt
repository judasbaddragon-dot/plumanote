package app.toryu.plumanote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.toryu.plumanote.data.Traco
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

/**
 * Editor das notas escondidas (decisão 1: texto E desenho à mão no MVP).
 * Os traços ficam numa camada separada: o arquivo original da mídia nunca é alterado.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelaEditorDeNotas(act: MainActivity, id: String) {
    val escopo = rememberCoroutineScope()
    val item by remember(id) { repo.dao.observarItem(id) }.collectAsState(initial = null)
    val atual = item ?: return
    val tracos = remember { mutableStateListOf<Traco>() }
    var texto by remember { mutableStateOf("") }
    var carregado by remember { mutableStateOf(false) }
    LaunchedEffect(id) {
        val a = repo.dao.anotacao(id)
        texto = a?.body ?: ""; tracos.clear(); tracos.addAll(repo.lerTracos(a)); carregado = true
    }

    // Ferramentas: caneta (com cor e espessura) ou borracha (apaga o traço inteiro que tocar).
    var cor by remember { mutableStateOf(0xFFF08300.toInt()) }
    var grossa by remember { mutableStateOf(false) }
    var borracha by remember { mutableStateOf(false) }
    val desfeitos = remember { mutableStateListOf<Traco>() }

    fun salvar() = escopo.launch { repo.gravarAnotacao(id, texto, tracos.toList()); act.voltar() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Notas da mídia") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = { IconButton(onClick = { act.voltar() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Voltar sem salvar") } },
                actions = { TextButton(enabled = carregado, onClick = { salvar() }) { Text("Salvar") } },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            val proporcao = if ((atual.width ?: 0) > 0 && (atual.height ?: 0) > 0) atual.width!!.toFloat() / atual.height!! else 1f
            Box(Modifier.fillMaxWidth().heightIn(max = 520.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.aspectRatio(proporcao.coerceIn(0.2f, 5f), matchHeightConstraintsFirst = proporcao < 1f)
                        .pointerInput(borracha, cor, grossa) {
                            fun norm(o: Offset) = (o.x / size.width).coerceIn(0f, 1f) to (o.y / size.height).coerceIn(0f, 1f)
                            fun apagarPerto(o: Offset) {
                                val (x, y) = norm(o); val r = 0.03f
                                tracos.removeAll { t -> t.pontos.any { (px, py) -> kotlin.math.abs(px - x) < r && kotlin.math.abs(py - y) < r } }
                            }
                            if (borracha) {
                                detectDragGestures(onDragStart = { apagarPerto(it) }) { ch, _ -> apagarPerto(ch.position) }
                            } else {
                                val esp = if (grossa) 0.014f else 0.007f
                                detectDragGestures(
                                    onDragStart = { o -> tracos.add(Traco(cor, esp, listOf(norm(o)))); desfeitos.clear() },
                                ) { ch, _ ->
                                    val ult = tracos.lastOrNull() ?: return@detectDragGestures
                                    tracos[tracos.lastIndex] = ult.copy(pontos = ult.pontos + norm(ch.position))
                                }
                            }
                        }
                        .pointerInput(borracha, cor, grossa) {
                            // Um toque simples também marca um ponto (ou apaga, com a borracha).
                            detectTapGestures { o ->
                                val n = (o.x / size.width) to (o.y / size.height)
                                if (borracha) tracos.removeAll { t -> t.pontos.any { (px, py) -> kotlin.math.abs(px - n.first) < 0.03f && kotlin.math.abs(py - n.second) < 0.03f } }
                                else tracos.add(Traco(cor, if (grossa) 0.014f else 0.007f, listOf(n)))
                            }
                        },
                ) {
                    AsyncImage(repo.arquivo(atual.thumbPath ?: atual.filePath), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    DesenhoDosTracos(tracos.toList())
                }
            }
            // Barra de ferramentas
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(0xFFF08300.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFFE5484D.toInt(), 0xFF3E8BFF.toInt()).forEach { c ->
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(Color(c))
                            .border(if (!borracha && cor == c) 3.dp else 1.dp, if (!borracha && cor == c) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                            .clickable { cor = c; borracha = false },
                    )
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                Pilula(if (grossa) "traço grosso" else "traço fino", grossa) { grossa = !grossa }
                Pilula("borracha", borracha) { borracha = !borracha }
                Pilula("desfazer", false) { tracos.removeLastOrNull()?.let { desfeitos.add(it) } }
                Pilula("refazer", false) { desfeitos.removeLastOrNull()?.let { tracos.add(it) } }
                Pilula("limpar", false) { tracos.clear() }
            }
            OutlinedTextField(texto, { texto = it }, label = { Text("Nota em texto") }, modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 5)
            Button(enabled = carregado, onClick = { salvar() }, modifier = Modifier.padding(top = 8.dp)) { Text("Salvar notas") }
            Dica("As notas ficam escondidas: só aparecem quando você segura a mídia.")
        }
    }
}

