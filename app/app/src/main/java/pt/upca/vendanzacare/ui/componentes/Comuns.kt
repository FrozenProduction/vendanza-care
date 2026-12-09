package pt.upca.vendanzacare.ui.componentes

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import pt.upca.vendanzacare.R
import pt.upca.vendanzacare.dominio.Regras
import pt.upca.vendanzacare.ui.LocalLeitor
import pt.upca.vendanzacare.ui.LocalTextos
import pt.upca.vendanzacare.ui.discar
import pt.upca.vendanzacare.ui.tema.AvisoBorda
import pt.upca.vendanzacare.ui.tema.AvisoFundo
import pt.upca.vendanzacare.ui.tema.AvisoTexto
import pt.upca.vendanzacare.ui.tema.AzulNoite
import pt.upca.vendanzacare.ui.tema.EmergenciaBorda
import pt.upca.vendanzacare.ui.tema.EmergenciaFundo
import pt.upca.vendanzacare.ui.tema.EmergenciaTexto
import pt.upca.vendanzacare.ui.tema.Linha
import pt.upca.vendanzacare.ui.tema.Papel
import pt.upca.vendanzacare.ui.tema.TextoSecundario
import pt.upca.vendanzacare.ui.tema.TextoSobreEscuroSecundario
import pt.upca.vendanzacare.ui.tema.Tom
import pt.upca.vendanzacare.ui.tema.TomAzul
import pt.upca.vendanzacare.ui.tema.textoGrande

/** Side margin of every screen. One value, so edges line up from tab to tab. */
val MARGEM = 20.dp

/** Minimum height of anything tappable: above the 48 dp guideline, for hands with tremor. */
val ALVO = 56.dp

// ---- superfícies ------------------------------------------------------------

/**
 * The basic white card: large radius, a hairline instead of a shadow (shadows render inconsistently on the old
 * phones this app targets, and a border keeps the edge visible in direct sunlight).
 */
@Composable
fun Cartao(
    modifier: Modifier = Modifier,
    cor: Color = Papel,
    aoTocar: (() -> Unit)? = null,
    preenchimento: PaddingValues = PaddingValues(18.dp),
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    val borda = if (cor == Papel) BorderStroke(1.dp, Linha) else null
    val corpo: @Composable () -> Unit = { Column(Modifier.padding(preenchimento), content = conteudo) }
    if (aoTocar != null) {
        // a tappable card sinks slightly under the finger, like the buttons
        val interacao = remember { MutableInteractionSource() }
        val premido by interacao.collectIsPressedAsState()
        val escala by animateFloatAsState(if (premido) 0.985f else 1f, label = "escala")
        Surface(
            onClick = aoTocar,
            interactionSource = interacao,
            modifier = modifier
                .graphicsLayer {
                    scaleX = escala
                    scaleY = escala
                }
                .fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = cor,
            border = borda,
            content = corpo,
        )
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = cor,
            border = borda,
            content = corpo,
        )
    }
}

/**
 * A grouped editorial sheet: one surface, rows stacked edge to edge, hairline dividers between them.
 *
 * This is the Apple Health / NHS pattern, and it exists here to break the "one floating card per item"
 * cadence: a page made of many identical bordered cards has no hierarchy, because every row shouts equally.
 * One sheet with internal rules reads as a list of peers under a single heading, and the eye lands on the
 * title above it instead. Deliberately **zero** inner padding — each row owns its padding and draws the
 * full-bleed divider, so the rules touch the sheet's own border on both ends.
 */
@Composable
fun FolhaAgrupada(
    modifier: Modifier = Modifier,
    cor: Color = Papel,
    borda: Color = Linha,
    conteudo: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = cor,
        border = BorderStroke(1.dp, borda),
    ) {
        Column(content = conteudo)
    }
}

/**
 * The left accent bar of a row inside a [FolhaAgrupada]: a solid vertical rule in [cor] that runs the full
 * height of the row, drawn by the row itself so the bar never rounds off into a floating pill.
 */
fun Modifier.barraLateral(cor: Color, largura: Dp = 4.dp): Modifier = drawBehind {
    drawRect(color = cor, size = Size(largura.toPx(), size.height))
}

/** A coloured disc with a line icon in it — the visual anchor of every row and tile. */
@Composable
fun IconeEmCirculo(icone: ImageVector, tom: Tom, modifier: Modifier = Modifier, tamanho: Dp = 52.dp) {
    Box(
        modifier = modifier
            .size(tamanho)
            .background(tom.fundo, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icone, contentDescription = null, tint = tom.tinta, modifier = Modifier.size(tamanho * 0.5f))
    }
}

/**
 * The same idea as [IconeEmCirculo] in a rounded square. Two shapes, not one: clinical lists (guides,
 * medicines) use the square so the reader can tell a "topic in a list" from a "person/action in a circle" at
 * a glance, and so a screen full of discs stops looking like a screen full of bubbles.
 */
@Composable
fun IconeEmQuadrado(icone: ImageVector, tom: Tom, modifier: Modifier = Modifier, tamanho: Dp = 44.dp) {
    Box(
        modifier = modifier
            .size(tamanho)
            .background(tom.fundo, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icone, contentDescription = null, tint = tom.tinta, modifier = Modifier.size(tamanho * 0.52f))
    }
}

/** Small pill label ("Próxima", "3 escolhidas"). Never the only carrier of meaning — it sits next to text. */
@Composable
fun Etiqueta(texto: String, fundo: Color, tinta: Color, modifier: Modifier = Modifier) {
    Text(
        text = texto,
        style = MaterialTheme.typography.labelSmall,
        color = tinta,
        modifier = modifier
            .background(fundo, CircleShape)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

// ---- botões -----------------------------------------------------------------
//
// One family, four kinds, all built on [BaseBotao] so they press, disable and size the same way:
//   BotaoPrincipal  filled, with a darker "key" edge under it — the one action of a screen
//   BotaoSecundario tinted, flat — the alternative next to it
//   BotaoContorno   outline only — quiet or destructive actions ("Apagar medicamento")
//   BotaoGrande     a tile, icon over label — a choice between two ways of doing one thing
//
// Why the key edge: flat buttons are the ones older users most often fail to recognise as tappable. A 3 dp
// darker base reads as "this can be pressed" and, when pressed, the button drops onto it — feedback a person
// with reduced sensitivity in the fingers can see, not only feel.

/** Disabled colours that stay readable (5.7:1). Material's default fades the label to 38 %, below 4.5:1. */
private val DesativadoFundo = Color(0xFFEFEBE3)
private val DesativadoTinta = Color(0xFF4D5A63)

@Composable
private fun BaseBotao(
    aoTocar: () -> Unit,
    modifier: Modifier,
    fundo: Color,
    tinta: Color,
    ativo: Boolean,
    relevo: Boolean = false,
    borda: BorderStroke? = null,
    coresDesativadas: Pair<Color, Color> = DesativadoFundo to DesativadoTinta,
    preenchimento: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
    conteudo: @Composable RowScope.() -> Unit,
) {
    val interacao = remember { MutableInteractionSource() }
    val premido by interacao.collectIsPressedAsState()
    val escala by animateFloatAsState(if (premido) 0.97f else 1f, label = "escala")
    val comRelevo = relevo && ativo
    val desce by animateDpAsState(if (premido && comRelevo) RELEVO - 1.dp else 0.dp, label = "desce")
    val corBase = lerp(fundo, Color.Black, 0.3f)

    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .graphicsLayer {
                scaleX = escala
                scaleY = escala
            }
            .padding(bottom = if (relevo) RELEVO else 0.dp)
            .drawBehind {
                if (comRelevo) {
                    drawRoundRect(
                        color = corBase,
                        topLeft = Offset(0f, RELEVO.toPx()),
                        size = size,
                        cornerRadius = CornerRadius(size.height / 2),
                    )
                }
            },
    ) {
        Surface(
            onClick = aoTocar,
            enabled = ativo,
            shape = CircleShape,
            color = if (ativo) fundo else coresDesativadas.first,
            contentColor = if (ativo) tinta else coresDesativadas.second,
            border = borda,
            interactionSource = interacao,
            modifier = Modifier
                .offset(y = desce)
                .heightIn(min = ALVO),
        ) {
            Row(
                modifier = Modifier.padding(preenchimento),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = conteudo,
            )
        }
    }
}

private val RELEVO = 3.dp

/**
 * The one filled button a screen has. Pill-shaped, full width by default, with the key edge.
 * [seta] adds a trailing › for buttons that open another screen ("Ver a minha medicação").
 */
@Composable
fun BotaoPrincipal(
    texto: String,
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icone: ImageVector? = null,
    fundo: Color = MaterialTheme.colorScheme.primary,
    tinta: Color = Color.White,
    ativo: Boolean = true,
    seta: Boolean = false,
) {
    BaseBotao(aoTocar, modifier, fundo, tinta, ativo, relevo = true) { ConteudoBotao(texto, icone, seta) }
}

/** Tinted, flat — for the second action next to a [BotaoPrincipal]. [borda] for use on coloured cards. */
@Composable
fun BotaoSecundario(
    texto: String,
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icone: ImageVector? = null,
    tom: Tom = TomAzul,
    ativo: Boolean = true,
    seta: Boolean = false,
    borda: Color? = null,
) {
    BaseBotao(
        aoTocar, modifier, tom.fundo, tom.tinta, ativo,
        borda = borda?.let { BorderStroke(1.5.dp, it) },
        preenchimento = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
    ) { ConteudoBotao(texto, icone, seta) }
}

/** Outline only, transparent inside. For quiet actions and, in red, destructive ones. Border ≥ 3:1. */
@Composable
fun BotaoContorno(
    texto: String,
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    icone: ImageVector? = null,
    cor: Color = MaterialTheme.colorScheme.primary,
) {
    BaseBotao(
        aoTocar, modifier, Color.Transparent, cor, ativo = true,
        borda = BorderStroke(1.5.dp, cor),
        preenchimento = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
    ) { ConteudoBotao(texto, icone, seta = false) }
}

@Composable
private fun RowScope.ConteudoBotao(texto: String, icone: ImageVector?, seta: Boolean) {
    if (icone != null) {
        Icon(icone, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
    }
    Text(
        texto,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f, fill = false),
    )
    if (seta) {
        Spacer(Modifier.width(8.dp))
        Icon(Icones.Seguinte, contentDescription = null, modifier = Modifier.size(20.dp))
    }
}

/**
 * A big square-ish choice: icon in a disc, label under it, optional line under that. Two side by side give
 * an obvious either/or ("Tirar fotografia" / "Escolher da galeria") that a row of pills does not.
 */
@Composable
fun BotaoGrande(
    texto: String,
    icone: ImageVector,
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier,
    detalhe: String? = null,
    tom: Tom = TomAzul,
    destaque: Boolean = false,
) {
    val interacao = remember { MutableInteractionSource() }
    val premido by interacao.collectIsPressedAsState()
    val escala by animateFloatAsState(if (premido) 0.97f else 1f, label = "escala")
    val fundo = if (destaque) tom.tinta else tom.fundo
    val tinta = if (destaque) Color.White else AzulNoite
    Surface(
        onClick = aoTocar,
        shape = MaterialTheme.shapes.large,
        color = fundo,
        contentColor = tinta,
        interactionSource = interacao,
        modifier = modifier
            .graphicsLayer {
                scaleX = escala
                scaleY = escala
            }
            .heightIn(min = 132.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            IconeEmCirculo(
                icone,
                if (destaque) Tom(Color.White.copy(alpha = 0.2f), Color.White) else Tom(Papel, tom.tinta),
                tamanho = 56.dp,
            )
            Spacer(Modifier.height(12.dp))
            Text(texto, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            if (detalhe != null) {
                Text(
                    detalhe,
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                    color = if (destaque) Color.White else TextoSecundario,
                )
            }
        }
    }
}

/** Round icon-only button, 56 dp. Always has a spoken label. */
@Composable
fun BotaoRedondo(
    icone: ImageVector,
    descricao: String,
    aoTocar: () -> Unit,
    modifier: Modifier = Modifier,
    fundo: Color = Papel,
    tinta: Color = AzulNoite,
) {
    Surface(
        onClick = aoTocar,
        shape = CircleShape,
        color = fundo,
        contentColor = tinta,
        border = if (fundo == Papel) BorderStroke(1.dp, Linha) else null,
        modifier = modifier.size(ALVO),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icone, contentDescription = descricao, modifier = Modifier.size(24.dp))
        }
    }
}

// ---- cabeçalhos -------------------------------------------------------------

/** Title of a tab screen (Início, Guias, Medicação, Definições): big, with an optional line and action. */
@Composable
fun TituloEcra(
    titulo: String,
    modifier: Modifier = Modifier,
    subtitulo: String? = null,
    lateral: Dp = MARGEM,
    acao: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = lateral, end = lateral, top = 20.dp, bottom = 4.dp),
    ) {
        val tituloView: @Composable (Modifier) -> Unit = {
            Text(titulo, style = MaterialTheme.typography.headlineMedium, color = AzulNoite,
                modifier = it.semantics { heading() })
        }
        if (textoGrande() && acao != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { acao() }
            tituloView(Modifier)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                tituloView(Modifier.weight(1f))
                if (acao != null) {
                    Spacer(Modifier.width(10.dp))
                    acao()
                }
            }
        }
        // under the row, not beside the title: next to an action button it wrapped one word per line
        if (subtitulo != null) {
            Text(
                subtitulo,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/** Header of a pushed screen: round back button + title. Replaces Material's TopAppBar, which ellipsised long titles. */
@Composable
fun Cabecalho(titulo: String, aoVoltar: () -> Unit, modifier: Modifier = Modifier, lateral: Dp = MARGEM, acao: (@Composable () -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(start = lateral, end = lateral, top = 8.dp, bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            BotaoRedondo(Icones.Voltar, LocalTextos.current.voltar, aoVoltar)
            acao?.invoke()
        }
        Spacer(Modifier.height(8.dp))
        Text(titulo, style = MaterialTheme.typography.headlineMedium, color = AzulNoite,
            modifier = Modifier.semantics { heading() })
    }
}

/** Section label inside a screen. */
@Composable
fun TituloSeccao(texto: String, modifier: Modifier = Modifier) {
    Text(
        texto,
        style = MaterialTheme.typography.titleMedium,
        color = AzulNoite,
        modifier = modifier
            .padding(top = 8.dp)
            .semantics { heading() },
    )
}

/**
 * The brand line at the top of Início: the official horizontal lockup — symbol + "Vendanza" in navy + "Care"
 * in turquoise, exactly as the brand manual draws it.
 *
 * The delivered `brand/lockup/vendanzacare-horizontal.png` has a white background baked in (a white box on
 * the sand screen), so `drawable-nodpi/marca_horizontal.png` is rebuilt from the two transparent masters
 * (`mark/vendanzacare-simbolo.png` + `typography/vendanzacare-logotipo.png`) placed in the exact boxes they
 * occupy in that lockup — same proportions (1.279 vs 1.278), same V-over-baseline alignment.
 * 26 dp tall ≈ 250 dp wide: above the manual's 180 px minimum for the horizontal logo at every density.
 */
@Composable
fun BarraDaMarca(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.marca_horizontal),
        contentDescription = LocalTextos.current.marca,
        modifier = modifier.height(26.dp),
    )
}

// ---- blocos com significado ----------------------------------------------------

/**
 * The one red element in the app. Deliberately on Início, never buried in a menu: the brief says the app is
 * not for triage, so this is a call button, not a symptom checker. Both numbers open the dialer pre-filled.
 *
 * A red *surface* rather than a white card with a red button: a card reads as "information", and this block
 * has to read as "an emergency, right now". The 5 dp left bar and the red border give it an edge no other
 * block on the screen has, while the secondary numbers sit on white inside it so they stay calm and legible.
 */
@Composable
fun Faixa112(modifier: Modifier = Modifier, aoMaisContactos: (() -> Unit)? = null) {
    val contexto = LocalContext.current
    val t = LocalTextos.current
    val forma = MaterialTheme.shapes.large
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = forma,
        color = EmergenciaFundo,
        border = BorderStroke(1.5.dp, EmergenciaBorda),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .barraLateral(EmergenciaTexto, 5.dp)
                .padding(start = 21.dp, end = 18.dp, top = 18.dp, bottom = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconeEmCirculo(Icones.Telefone, Tom(EmergenciaFundo, EmergenciaTexto), tamanho = 48.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.ajudaAgora, style = MaterialTheme.typography.titleMedium, color = EmergenciaTexto)
                    Text(t.ajudaAgoraTexto, style = MaterialTheme.typography.bodyMedium, color = EmergenciaTexto)
                }
            }
            Spacer(Modifier.padding(top = 14.dp))
            BotaoPrincipal(
                texto = t.ligar112,
                aoTocar = { discar(contexto, "112") },
                icone = Icones.Telefone,
                fundo = EmergenciaTexto,
            )
            Spacer(Modifier.height(12.dp))
            // white sub-container: the red card stays unmistakable, the secondary numbers stay crisp on white
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Papel,
                border = BorderStroke(1.dp, EmergenciaBorda),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 14.dp)) {
                    Ligacao(t.ligarSns24, { discar(contexto, "808242424") }, Icones.Telefone)
                    if (aoMaisContactos != null) {
                        HorizontalDivider(color = Linha)
                        Ligacao(t.outrosContactos, aoMaisContactos, Icones.Pessoa)
                    }
                }
            }
        }
    }
}

/** An inline navigation row with a full-width touch target. */
@Composable
fun Ligacao(texto: String, aoTocar: () -> Unit, icone: ImageVector) {
    Surface(onClick = aoTocar, color = Color.Transparent, contentColor = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().heightIn(min = ALVO)) {
        Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icone, null, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(texto, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(Icones.Seguinte, null, modifier = Modifier.size(18.dp))
        }
    }
}

/** Title, content and actions share one scroll viewport, including with the keyboard open. */
@Composable
fun Dialogo(titulo: String, fechar: () -> Unit, conteudo: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = fechar) {
        Surface(shape = MaterialTheme.shapes.large, color = Papel) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                conteudo()
            }
        }
    }
}

@Composable
fun Mensagem(texto: String, tom: Tom, icone: ImageVector) {
    Surface(color = tom.fundo, contentColor = tom.tinta, shape = MaterialTheme.shapes.small) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icone, null, modifier = Modifier.size(22.dp))
            Text(texto, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/**
 * "Ouvir" — reads [texto] aloud and becomes "Parar" while it does. [chave] tells this button apart from the
 * others on the screen. Disabled with a reason when the phone has no voice.
 *
 * [sobreEscuro] is for the night-blue editorial header, where the tinted beige pill turns to mud: it swaps
 * the idle fill for a translucent white, the ink for white, and — only in that mode — overrides the disabled
 * colours, because the standard disabled beige on navy is unreadable.
 */
@Composable
fun BotaoOuvirCompacto(
    texto: String,
    chave: String,
    modifier: Modifier = Modifier,
    tom: Tom = TomAzul,
    sobreEscuro: Boolean = false,
) {
    val leitor = LocalLeitor.current
    val t = LocalTextos.current
    val aFalar = leitor.aFalar == chave
    val fundo = when {
        aFalar -> if (sobreEscuro) Papel else tom.tinta
        sobreEscuro -> Color.White.copy(alpha = 0.16f)
        else -> tom.fundo
    }
    val tinta = when {
        aFalar -> if (sobreEscuro) AzulNoite else Color.White
        sobreEscuro -> Color.White
        else -> tom.tinta
    }
    val borda = when {
        !sobreEscuro -> null
        aFalar -> null
        else -> BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
    }
    // only in the dark mode: the default disabled beige is meant for sand/white, not for navy
    val fundoDesativado = if (sobreEscuro) Color(0xFF1E3248) else DesativadoFundo
    val tintaDesativada = if (sobreEscuro) TextoSobreEscuroSecundario else DesativadoTinta
    val bordaDesativada = when {
        sobreEscuro -> BorderStroke(1.dp, Color(0xFF36506B))
        else -> BorderStroke(1.dp, Linha)
    }
    BaseBotao(
        aoTocar = { if (aFalar) leitor.parar() else leitor.falar(texto, chave) },
        modifier = modifier.semantics { if (!leitor.disponivel) stateDescription = t.semVoz },
        fundo = fundo,
        tinta = tinta,
        ativo = leitor.disponivel,
        borda = if (leitor.disponivel) borda else bordaDesativada,
        coresDesativadas = fundoDesativado to tintaDesativada,
        preenchimento = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(if (aFalar) Icones.Parar else Icones.Ouvir, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (aFalar) t.parar else t.ouvir,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

/**
 * Amber callout. Red is reserved for the 112 band so the signal keeps its meaning.
 * [titulo] is the one-line gist; [texto] the detail; [acao] an optional fix ("Ligar notificações").
 *
 * A 4 dp bar in the ink colour, not another rounded pastel box: the alert is a clinical strip across the
 * page, and the bar plus the hairline border is what makes it look like one.
 */
@Composable
fun CaixaDestaque(
    texto: String,
    modifier: Modifier = Modifier,
    titulo: String? = null,
    icone: ImageVector = Icones.Alerta,
    acao: Pair<String, () -> Unit>? = null,
) {
    val forma = MaterialTheme.shapes.medium
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = AvisoFundo,
        shape = forma,
        border = BorderStroke(1.dp, AvisoBorda),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .barraLateral(AvisoTexto, 4.dp)
                .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        ) {
            Icon(icone, contentDescription = null, tint = AvisoTexto, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (titulo != null) Text(titulo, style = MaterialTheme.typography.titleSmall, color = AvisoTexto)
                Text(texto, style = MaterialTheme.typography.bodyMedium, color = AvisoTexto)
                if (acao != null) {
                    TextButton(
                        onClick = acao.second,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = ALVO),
                    ) {
                        Text(acao.first, style = MaterialTheme.typography.labelLarge, color = AvisoTexto)
                    }
                }
            }
        }
    }
}

/** A single time of day, as a pill with a clock. With [aoRemover] it gets an ✕ and becomes a removable chip. */
@Composable
fun ChipHora(hora: Int, modifier: Modifier = Modifier, tom: Tom = TomAzul, aoRemover: (() -> Unit)? = null) {
    val t = LocalTextos.current
    val texto = Regras.horaCurta(hora)
    Row(
        modifier = modifier
            .background(tom.fundo, CircleShape)
            .padding(start = 12.dp, end = if (aoRemover == null) 14.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icones.Relogio, contentDescription = null, tint = tom.tinta, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = texto,
            style = MaterialTheme.typography.labelLarge,
            color = tom.tinta,
            modifier = Modifier.padding(vertical = 7.dp),
        )
        if (aoRemover != null) {
            Surface(onClick = aoRemover, shape = CircleShape, color = Color.Transparent, modifier = Modifier.size(ALVO)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icones.Fechar,
                        contentDescription = t.removerHoraDe(texto),
                        tint = tom.tinta,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/** Empty state: a picture, what is missing, and what to do next. */
@Composable
fun TextoVazio(
    titulo: String,
    detalhe: String,
    modifier: Modifier = Modifier,
    icone: ImageVector = Icones.Informacao,
    tom: Tom = TomAzul,
    acao: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 28.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconeEmCirculo(icone, tom, tamanho = 96.dp)
        Spacer(Modifier.padding(top = 4.dp))
        Text(titulo, style = MaterialTheme.typography.titleLarge, color = AzulNoite, textAlign = TextAlign.Center)
        Text(
            detalhe,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (acao != null) {
            Spacer(Modifier.padding(top = 6.dp))
            acao()
        }
    }
}

/** Small reassurance line with a lock: "A lista fica só neste telemóvel." */
@Composable
fun NotaPrivacidade(texto: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Icon(Icones.Cadeado, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(texto, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
