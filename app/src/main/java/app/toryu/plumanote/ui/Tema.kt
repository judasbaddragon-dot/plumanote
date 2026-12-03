package app.toryu.plumanote.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import app.toryu.plumanote.custom.Personalizar

/** Cores da seção 6 da especificação. だいだいいろ = laranja #F08300. */
object Cores {
    val fundo = Color(0xFF14110E)
    val superficie = Color(0xFF1C1814)
    val superficie2 = Color(0xFF26201A)
    val texto = Color(0xFFF5F0EB)
    val textoFraco = Color(0xFFA89F96)
    val laranja = Color(0xFFF08300)
    val laranjaSuave = Color(0xFFFFB060)

    /** Paleta curta para a cor de cada item (seção 5). */
    val paleta = listOf(
        "laranja" to 0xFFF08300.toInt(), "vermelho" to 0xFFE5484D.toInt(), "âmbar" to 0xFFFFB020.toInt(),
        "verde" to 0xFF30A46C.toInt(), "azul" to 0xFF3E8BFF.toInt(), "lilás" to 0xFFB18CFF.toInt(), "cinza" to 0xFF8A8580.toInt(),
    )
}

private val esquema = darkColorScheme(
    primary = Cores.laranja, onPrimary = Color(0xFF1A0E00),
    primaryContainer = Cores.laranja, onPrimaryContainer = Color(0xFF1A0E00),
    secondaryContainer = Cores.superficie2, onSecondaryContainer = Cores.texto,
    tertiary = Cores.laranjaSuave, tertiaryContainer = Cores.superficie2, onTertiaryContainer = Cores.texto,
    secondary = Cores.laranjaSuave, onSecondary = Color(0xFF1A0E00),
    background = Cores.fundo, onBackground = Cores.texto,
    surface = Cores.superficie, onSurface = Cores.texto,
    surfaceVariant = Cores.superficie2, onSurfaceVariant = Cores.textoFraco,
    surfaceContainer = Cores.superficie, surfaceContainerHigh = Cores.superficie2, surfaceContainerHighest = Cores.superficie2,
    surfaceContainerLow = Cores.superficie, surfaceContainerLowest = Cores.fundo,
    outline = Color(0xFF4A423B), outlineVariant = Color(0xFF332C26),
    error = Color(0xFFFF6B6B),
)

/** Tema do app: sempre escuro, tipografia do sistema. */
@Composable
fun TemaPluma(conteudo: @Composable () -> Unit) = MaterialTheme(colorScheme = esquema, typography = Typography()) {
    // Cor padrão do texto: clara. Sem isso, texto sobre fundo transparente sairia preto.
    CompositionLocalProvider(LocalContentColor provides Cores.texto, content = conteudo)
}

/**
 * Desenha o fundo escolhido nos Ajustes (decisão 5): cor sólida ou imagem da galeria,
 * com uma camada escura por cima para o texto continuar legível.
 */
@Composable
fun FundoDoApp(conteudo: @Composable BoxScope.() -> Unit) {
    val ctx = LocalContext.current
    val v = Personalizar.versao
    val tipo = remember(v) { Personalizar.tipoDeFundo(ctx) }
    val imagem = remember(v) { if (tipo == "imagem") Personalizar.imagemDoFundo(ctx) else null }
    val cor = remember(v) { Color(Personalizar.corDoFundo(ctx)) }
    val escurecer = remember(v) { Personalizar.escurecimento(ctx) }
    Box(Modifier.fillMaxSize().background(Cores.fundo)) {
        when {
            imagem != null -> Image(imagem, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            tipo == "cor" -> Box(Modifier.matchParentSize().background(cor))
        }
        if (imagem != null || tipo == "cor") Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = escurecer)))
        conteudo()
    }
}
