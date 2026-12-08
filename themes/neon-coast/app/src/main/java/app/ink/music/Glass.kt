package app.ink.music

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Neon Coast's buttons (2026-12), drawn after the cinema look: dark glass with a thin light border, brightest along its
 * top edge as if lit from above; a soft sheen inside; the hero button in the accent with a thin bright rim and layered
 * haze falling off behind it (never one flat glow). Every button pops in with a slight overshoot and gives under the
 * finger, springing back past where it was.
 */

/** The glass's edge: light along the top, fading down to almost nothing. */
private fun rim(alpha: Float = 1f) = Brush.verticalGradient(listOf(Color.White.copy(alpha = .34f * alpha), Color.White.copy(alpha = .1f * alpha), Color.White.copy(alpha = .04f * alpha)))

/** The glass itself: a lift of white at the top, near black below. */
private val pane = Brush.verticalGradient(listOf(Color.White.copy(alpha = .13f), Color.White.copy(alpha = .05f), Color.White.copy(alpha = .03f)))

/** Gives under the finger and springs back with a little overshoot; pops in once when first shown. */
@Composable
fun Modifier.pressy(source: MutableInteractionSource, pop: Boolean = true): Modifier {
    val pressed by source.collectIsPressedAsState()
    val scale = remember { Animatable(if (pop && !Moves.less.value) .82f else 1f) }
    LaunchedEffect(pressed) {
        if (pressed) scale.animateTo(.9f, tween(90))
        else scale.animateTo(1f, spring(dampingRatio = .42f, stiffness = Spring.StiffnessMediumLow))
    }
    return this.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** A glass surface in [shape]: the pane, its rim, and (when [lit]) the accent showing through it. */
fun Modifier.glass(shape: Shape, lit: Boolean = false): Modifier =
    this.clip(shape)
        .background(if (lit) Brush.verticalGradient(listOf(lerp(Ink.accent, Color.White, .22f), Ink.accent, lerp(Ink.accent, Color.Black, .22f))) else pane)
        .border(1.dp, if (lit) Brush.verticalGradient(listOf(Color.White.copy(alpha = .6f), Color.White.copy(alpha = .08f))) else rim(), shape)

/** Haze behind a round button: three soft rings of [colour], each wider and fainter, the thin bright edge on top. */
fun Modifier.haze(colour: Color, strength: Float = 1f): Modifier = this.drawBehind {
    val r = size.minDimension / 2
    val c = Offset(size.width / 2, size.height / 2)
    for ((grow, a) in listOf(1.5f to .07f, 1.28f to .12f, 1.12f to .2f))
        drawCircle(Brush.radialGradient(listOf(colour.copy(alpha = a * strength), Color.Transparent), c, r * grow), r * grow, c)
}

/** An icon button in glass: round, the rim lit from above; lit in the accent when [on]. */
@Composable
fun GlassIcon(ico: Ico, size: Dp = 22.dp, box: Dp = size + 22.dp, on: Boolean = false, tint: Color = Ink.ink, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier.size(box).pressy(source).glass(CircleShape)
            .clickable(source, indication = null, onClick = felt(then = onClick)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(ico, if (on) Ink.accent else tint, size, on = on)
        // a dot under it while it's on, as a lamp is
        if (on) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp).size(4.dp).clip(CircleShape).background(Ink.accent))
    }
}

/** The hero button: play or pause, in the accent, its rim bright, haze falling off behind it. */
@Composable
fun GlassPlay(playing: Boolean, box: Dp = 72.dp, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(modifier.size(box).haze(Ink.accent, if (playing) 1f else .7f), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize().pressy(source).glass(CircleShape, lit = true)
                .clickable(source, indication = null, onClick = felt(then = onClick)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (playing) Ico.PAUSE else Ico.PLAY, Color(0xFF07140B), box * .4f)
        }
    }
}

/** A pill of glass with a word on it (and an icon before it): lit in the accent when it's the one. */
@Composable
fun GlassPill(word: String, on: Boolean = false, ico: Ico? = null, big: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(50)
    Row(
        modifier.pressy(source).glass(shape, lit = on)
            .clickable(source, indication = null, onClick = felt(then = onClick))
            .padding(horizontal = if (big) 20.dp else 15.dp, vertical = if (big) 11.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (on) Color(0xFF07140B) else Ink.ink
        if (ico != null) { Icon(ico, ink, if (big) 18.dp else 15.dp, on = true); Spacer(Modifier.width(8.dp)) }
        BasicText(word, style = (if (big) headline(15.sp, ink) else pixel(13.sp, ink)), maxLines = 1)
    }
}

/** A plain-icon button for rows and bars: no plate until it's pressed, then a glass ring under the finger. */
@Composable
fun QuietIcon(ico: Ico, color: Color = Ink.ink, size: Dp = 24.dp, on: Boolean = false, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier.size(size + 20.dp).pressy(source, pop = false)
            .then(if (pressed) Modifier.glass(CircleShape) else Modifier)
            .clickable(source, indication = null, onClick = felt(then = onClick)),
        contentAlignment = Alignment.Center,
    ) { Icon(ico, color, size, on = on) }
}

// ---- a genre or a mood, Neon Coast's own page ----

private val moodColours = listOf(0xFFE13300, 0xFF1E3264, 0xFF8400E7, 0xFF27856A, 0xFFE8115B, 0xFF148A08, 0xFFBC5900, 0xFF509BF5, 0xFFAF2896, 0xFF477D95).map { Color(it) }

/** A playlist's art as a song-shaped stand-in, for the cover loader. */
private fun faceOf(l: TubeList): Song? = l.art?.let { Song("tl" + l.id, android.net.Uri.EMPTY, l.name, "", l.name, "tl" + l.id, "", 0, 1, 0, 0, art = it) }

/** A playlist as a card: its cover as it is, rounded, its name and what it is under it. */
@Composable
fun ListCard(l: TubeList, width: Dp = 150.dp, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Column(Modifier.width(width).pressy(source, pop = false).clickable(source, indication = null, onClick = felt(then = onClick))) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(Ink.plate)) {
            val face = remember(l.id) { faceOf(l) }
            if (face != null) CoverOf(face, l.name, Modifier.fillMaxSize(), px = 480)
        }
        Spacer(Modifier.height(8.dp))
        BasicText(l.name, style = headline(14.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (l.said.isNotBlank()) BasicText(l.said, style = pixel(12.sp, Ink.mid), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A genre's or a mood's page: its colour falling into black, its name, play; then YouTube Music's playlists in it, as cards. */
@Composable
fun SpotMoodPage(m: TubeMood, pages: Pages) {
    val shelves by produceState<List<Pair<String, List<TubeList>>>?>(null, m.params) {
        value = withContext(Dispatchers.IO) { runCatching { YouTubeMusic.mood(m.params) }.getOrDefault(emptyList()) }
    }
    val colour = moodColours[(m.title.hashCode() and 0x7fffffff) % moodColours.size]
    val scope = rememberCoroutineScope()
    var finding by remember(m.params) { mutableStateOf(false) }
    val foot = LocalFoot.current
    FrostedPage(onClose = { pages.close() }) { _, top ->
        LazyColumn(
            Modifier.fillMaxSize().background(Brush.verticalGradient(0f to lerp(colour, Ink.black, .35f), .45f to Ink.black)),
            contentPadding = PaddingValues(top = top + 30.dp, bottom = foot + 24.dp),
        ) {
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    BasicText(m.title, style = headline(40.sp).copy(lineHeight = 44.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    BasicText(
                        when (val s = shelves) { null -> "Finding playlists…"; else -> if (s.isEmpty()) "Nothing here just now" else "${s.sumOf { it.second.size }} playlists" },
                        style = pixel(13.sp, Ink.mid),
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassPlay(false, 60.dp) { if (!finding) scope.launch { finding = true; try { Moods.station(m) } finally { finding = false } } }
                        Spacer(Modifier.width(14.dp))
                        BasicText(if (finding) "Finding songs…" else "Play a ${m.title} station", style = pixel(13.sp, Ink.mid))
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
            shelves.orEmpty().forEach { (title, lists) ->
                item(key = title) {
                    BasicText(title.replaceFirstChar { it.uppercase() }, style = headline(20.sp),
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 12.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(lists, key = { it.id }) { l -> ListCard(l) { pages.open(Page.TubeList(l)) } }
                    }
                }
            }
        }
    }
}
