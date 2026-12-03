package app.toryu.plumanote.ui

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.toryu.plumanote.PlumaApp
import app.toryu.plumanote.custom.Personalizar

/**
 * Cores fixas. O resto vem do tema (Material You quando o celular oferece, ou a paleta
 * laranja abaixo). だいだいいろ = laranja #F08300, a cor da marca.
 */
object Cores {
    val laranja = Color(0xFFF08300)

    /** Paleta curta para a cor de cada item (seção 5). Cinza = "sem cor" (não aparece na lista). */
    val paleta = listOf(
        "laranja" to 0xFFF08300.toInt(), "vermelho" to 0xFFE5484D.toInt(), "âmbar" to 0xFFFFB020.toInt(),
        "verde" to 0xFF30A46C.toInt(), "azul" to 0xFF3E8BFF.toInt(), "lilás" to 0xFFB18CFF.toInt(), "cinza" to 0xFF8A8580.toInt(),
    )
}

/** Tema claro, tons quentes e poucas cores (usado quando não há cor dinâmica). */
private val claro = lightColorScheme(
    primary = Color(0xFF9A4F00), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC2), onPrimaryContainer = Color(0xFF331200),
    secondary = Color(0xFF75594A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E3D7), onSecondaryContainer = Color(0xFF2B160B),
    tertiary = Color(0xFF61602F), tertiaryContainer = Color(0xFFE8E4A8), onTertiaryContainer = Color(0xFF1D1D00),
    background = Color(0xFFFFFBF7), onBackground = Color(0xFF221A15),
    surface = Color(0xFFFFFBF7), onSurface = Color(0xFF221A15),
    surfaceVariant = Color(0xFFF3E4DA), onSurfaceVariant = Color(0xFF53443A),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFCF2EB), surfaceContainer = Color(0xFFF7ECE4),
    surfaceContainerHigh = Color(0xFFF1E6DE), surfaceContainerHighest = Color(0xFFEBE0D8),
    outline = Color(0xFF86746A), outlineVariant = Color(0xFFD9C3B6),
)

/** Tema escuro equivalente. */
private val escuro = darkColorScheme(
    primary = Color(0xFFFFB77C), onPrimary = Color(0xFF522400),
    primaryContainer = Color(0xFF743600), onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = Color(0xFFE4BFAC), onSecondary = Color(0xFF422B1E),
    secondaryContainer = Color(0xFF3D2C22), onSecondaryContainer = Color(0xFFF6E3D7),
    tertiary = Color(0xFFCBC88E), tertiaryContainer = Color(0xFF494819), onTertiaryContainer = Color(0xFFE8E4A8),
    background = Color(0xFF15120F), onBackground = Color(0xFFEDE0D8),
    surface = Color(0xFF15120F), onSurface = Color(0xFFEDE0D8),
    surfaceVariant = Color(0xFF52443A), onSurfaceVariant = Color(0xFFD7C3B6),
    surfaceContainerLowest = Color(0xFF100D0A), surfaceContainerLow = Color(0xFF1E1A16), surfaceContainer = Color(0xFF231E1A),
    surfaceContainerHigh = Color(0xFF2D2824), surfaceContainerHighest = Color(0xFF38332E),
    outline = Color(0xFFA08D81), outlineVariant = Color(0xFF52443A),
)

/** Cantos bem arredondados em tudo (cartões, folhas, diálogos, campos). */
val Formas = Shapes(
    extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(32.dp),
)

/** Tipografia do sistema, só com títulos um pouco mais leves e espaçados. */
private val Tipos = Typography().run {
    copy(
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.Normal),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.Normal, fontSize = 22.sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.Medium),
        bodyLarge = bodyLarge.copy(lineHeight = 24.sp),
        labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, letterSpacing = 0.1.sp),
    )
}

/** Escolhe o esquema: Material You (Android 12+) se ligado nos ajustes, senão a paleta laranja. */
@Composable
fun esquemaDeCores(): ColorScheme {
    val ctx = LocalContext.current
    val noturno = isSystemInDarkTheme()
    val dinamica = remember { (ctx.applicationContext as? PlumaApp)?.ajustes?.corDinamica ?: true }
    return when {
        dinamica && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> if (noturno) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        noturno -> escuro
        else -> claro
    }
}

/** Tema do app: claro ou escuro conforme o sistema. */
@Composable
fun TemaPluma(conteudo: @Composable () -> Unit) {
    val cores = esquemaDeCores()
    MaterialTheme(colorScheme = cores, typography = Tipos, shapes = Formas) {
        // Cor padrão do texto. Sem isso, texto sobre fundo transparente sairia com a cor errada.
        CompositionLocalProvider(LocalContentColor provides cores.onBackground, content = conteudo)
    }
}

/**
 * Desenha o fundo escolhido nos Ajustes (decisão 5): cor sólida ou imagem da galeria, com um
 * véu da cor do tema por cima (escuro no tema escuro, claro no claro) para o texto continuar legível.
 */
@Composable
fun FundoDoApp(modifier: Modifier = Modifier, conteudo: @Composable BoxScope.() -> Unit) {
    val ctx = LocalContext.current
    val v = Personalizar.versao
    val tipo = remember(v) { Personalizar.tipoDeFundo(ctx) }
    val imagem = remember(v) { if (tipo == "imagem") Personalizar.imagemDoFundo(ctx) else null }
    val cor = remember(v) { Color(Personalizar.corDoFundo(ctx)) }
    val veu = remember(v) { Personalizar.escurecimento(ctx) }
    val base = MaterialTheme.colorScheme.background
    Box(modifier.fillMaxSize().background(base)) {
        when {
            imagem != null -> Image(imagem, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            tipo == "cor" -> Box(Modifier.matchParentSize().background(cor))
        }
        if (imagem != null || tipo == "cor") Box(Modifier.matchParentSize().background(base.copy(alpha = veu)))
        conteudo()
    }
}

/** Há fundo personalizado? (os cartões ficam um pouco translúcidos para ele aparecer). */
@Composable
fun temFundoProprio(): Boolean {
    val ctx = LocalContext.current
    return remember(Personalizar.versao) { Personalizar.tipoDeFundo(ctx) != "nenhum" }
}

/** Cor dos cartões: superfície do tema, levemente translúcida sobre um fundo personalizado. */
@Composable
fun corDoCartao(): Color {
    val c = MaterialTheme.colorScheme.surfaceContainerLow
    return if (temFundoProprio()) c.copy(alpha = 0.86f) else c
}
