package app.ink.music

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * The Spotify-style rebuild (2026-12): three places along the foot (home, search, your library), a navigation rail down the
 * side on a tablet; a rounded mini player in the cover's colour with its progress along its foot; a now playing screen
 * with the big cover, a seek bar and the controls; and recently played, from what the player writes down (History).
 * Every page ink music had is still there, opened from these.
 */

// ---- the places ----

object Spot {
    const val HOME = "home"
    const val SEARCH = "search"
    const val LIBRARY = "library"
    val places = listOf(HOME, SEARCH, LIBRARY)
    val RAIL = 84.dp
    val NAV = 60.dp
}

/** A screen wide enough for the rail and two panes: a tablet (either way up), a folding phone opened. */
@Composable
fun wide(): Boolean = LocalConfiguration.current.screenWidthDp >= 600 && !onTv()

/** How the activity may turn: a tablet as it's held, a phone upright (a TV is always wide: Main sees to it). */
fun homeOrientation(c: android.content.Context): Int =
    if (c.resources.configuration.smallestScreenWidthDp >= 600) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_USER
    else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

// ---- icons, drawn (no icon font in the app) ----

enum class Ico { HOME, SEARCH, LIBRARY, PLAY, PAUSE, NEXT, PREV, SHUFFLE, REPEAT, HEART, HEART_ON, DOWN, MORE, CLOCK, COG, BACK, QUEUE, PLUS }

@Composable
fun Icon(ico: Ico, color: Color, size: Dp, modifier: Modifier = Modifier, on: Boolean = false) {
    Canvas(modifier.size(size)) { drawIco(ico, color, on) }
}

private fun DrawScope.drawIco(ico: Ico, c: Color, on: Boolean) {
    val w = size.width; val h = size.height
    val sw = (w * .09f).coerceAtLeast(1.5f)
    val stroke = Stroke(sw, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round)
    fun p(vararg xy: Float) = Path().apply { moveTo(xy[0] * w, xy[1] * h); var i = 2; while (i < xy.size) { lineTo(xy[i] * w, xy[i + 1] * h); i += 2 } }
    when (ico) {
        Ico.HOME -> {
            val path = p(.14f, .48f, .5f, .14f, .86f, .48f, .86f, .88f, .6f, .88f, .6f, .62f, .4f, .62f, .4f, .88f, .14f, .88f).apply { close() }
            if (on) drawPath(path, c) else drawPath(path, c, style = stroke)
        }
        Ico.SEARCH -> {
            drawCircle(c, w * .28f, Offset(w * .44f, h * .44f), style = Stroke(if (on) sw * 1.5f else sw))
            drawLine(c, Offset(w * .64f, h * .64f), Offset(w * .86f, h * .86f), if (on) sw * 1.5f else sw, StrokeCap.Round)
        }
        Ico.LIBRARY -> {
            val t = if (on) sw * 1.5f else sw
            drawLine(c, Offset(w * .18f, h * .14f), Offset(w * .18f, h * .86f), t, StrokeCap.Round)
            drawLine(c, Offset(w * .38f, h * .14f), Offset(w * .38f, h * .86f), t, StrokeCap.Round)
            drawLine(c, Offset(w * .56f, h * .18f), Offset(w * .82f, h * .86f), t, StrokeCap.Round)
        }
        Ico.PLAY -> drawPath(p(.26f, .14f, .86f, .5f, .26f, .86f).apply { close() }, c)
        Ico.PAUSE -> {
            drawRoundRect(c, Offset(w * .22f, h * .14f), Size(w * .2f, h * .72f), androidx.compose.ui.geometry.CornerRadius(w * .04f))
            drawRoundRect(c, Offset(w * .58f, h * .14f), Size(w * .2f, h * .72f), androidx.compose.ui.geometry.CornerRadius(w * .04f))
        }
        Ico.NEXT -> { drawPath(p(.18f, .16f, .7f, .5f, .18f, .84f).apply { close() }, c); drawLine(c, Offset(w * .8f, h * .16f), Offset(w * .8f, h * .84f), sw * 1.4f, StrokeCap.Round) }
        Ico.PREV -> { drawPath(p(.82f, .16f, .3f, .5f, .82f, .84f).apply { close() }, c); drawLine(c, Offset(w * .2f, h * .16f), Offset(w * .2f, h * .84f), sw * 1.4f, StrokeCap.Round) }
        Ico.SHUFFLE -> {
            drawPath(p(.1f, .28f, .3f, .28f, .7f, .72f, .9f, .72f), c, style = stroke)
            drawPath(p(.1f, .72f, .3f, .72f, .7f, .28f, .9f, .28f), c, style = stroke)
            drawPath(p(.78f, .16f, .9f, .28f, .78f, .4f), c, style = stroke)
            drawPath(p(.78f, .6f, .9f, .72f, .78f, .84f), c, style = stroke)
        }
        Ico.REPEAT -> {
            drawPath(p(.2f, .56f, .2f, .3f, .82f, .3f), c, style = stroke)
            drawPath(p(.7f, .18f, .82f, .3f, .7f, .42f), c, style = stroke)
            drawPath(p(.8f, .44f, .8f, .7f, .18f, .7f), c, style = stroke)
            drawPath(p(.3f, .58f, .18f, .7f, .3f, .82f), c, style = stroke)
        }
        Ico.HEART, Ico.HEART_ON -> {
            val path = Path().apply {
                moveTo(w * .5f, h * .86f)
                cubicTo(w * .08f, h * .58f, w * .02f, h * .3f, w * .22f, h * .18f)
                cubicTo(w * .36f, h * .1f, w * .48f, h * .2f, w * .5f, h * .3f)
                cubicTo(w * .52f, h * .2f, w * .64f, h * .1f, w * .78f, h * .18f)
                cubicTo(w * .98f, h * .3f, w * .92f, h * .58f, w * .5f, h * .86f)
                close()
            }
            if (ico == Ico.HEART_ON) drawPath(path, c) else drawPath(path, c, style = stroke)
        }
        Ico.DOWN -> drawPath(p(.18f, .36f, .5f, .68f, .82f, .36f), c, style = stroke)
        Ico.BACK -> drawPath(p(.64f, .16f, .3f, .5f, .64f, .84f), c, style = stroke)
        Ico.MORE -> for (x in listOf(.2f, .5f, .8f)) drawCircle(c, w * .07f, Offset(w * x, h * .5f))
        Ico.CLOCK -> {
            drawCircle(c, w * .38f, Offset(w * .5f, h * .5f), style = stroke)
            drawPath(p(.5f, .28f, .5f, .5f, .66f, .62f), c, style = stroke)
        }
        Ico.COG -> {
            drawCircle(c, w * .16f, Offset(w * .5f, h * .5f), style = stroke)
            for (i in 0 until 8) {
                val a = Math.toRadians(i * 45.0)
                val cx = (.5f + .3f * kotlin.math.cos(a).toFloat()); val cy = (.5f + .3f * kotlin.math.sin(a).toFloat())
                val ox = (.5f + .42f * kotlin.math.cos(a).toFloat()); val oy = (.5f + .42f * kotlin.math.sin(a).toFloat())
                drawLine(c, Offset(cx * w, cy * h), Offset(ox * w, oy * h), sw * 1.3f, StrokeCap.Round)
            }
            drawCircle(c, w * .3f, Offset(w * .5f, h * .5f), style = stroke)
        }
        Ico.QUEUE -> {
            drawLine(c, Offset(w * .14f, h * .26f), Offset(w * .86f, h * .26f), sw, StrokeCap.Round)
            drawLine(c, Offset(w * .14f, h * .5f), Offset(w * .86f, h * .5f), sw, StrokeCap.Round)
            drawLine(c, Offset(w * .14f, h * .74f), Offset(w * .56f, h * .74f), sw, StrokeCap.Round)
        }
        Ico.PLUS -> {
            drawLine(c, Offset(w * .5f, h * .16f), Offset(w * .5f, h * .84f), sw, StrokeCap.Round)
            drawLine(c, Offset(w * .16f, h * .5f), Offset(w * .84f, h * .5f), sw, StrokeCap.Round)
        }
    }
}

/** An icon you can tap, with a comfortable touch area round it. */
@Composable
fun IconButton(ico: Ico, color: Color = Ink.ink, size: Dp = 24.dp, modifier: Modifier = Modifier, on: Boolean = false, onClick: () -> Unit) {
    Box(modifier.size(size + 20.dp).clip(CircleShape).clickable(onClick = felt(then = onClick)), contentAlignment = Alignment.Center) {
        Icon(ico, color, size, on = on)
    }
}

// ---- the navigation: a bar along the foot on a phone, a rail down the side on a tablet ----

private fun placeIco(p: String) = when (p) { Spot.SEARCH -> Ico.SEARCH; Spot.LIBRARY -> Ico.LIBRARY; else -> Ico.HOME }
private fun placeWord(p: String) = when (p) { Spot.SEARCH -> "Search"; Spot.LIBRARY -> "Your Library"; else -> "Home" }

@Composable
fun SpotNavBar(place: String, onPlace: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Ink.black.copy(alpha = .86f), Ink.black)))
            .navigationBarsPadding().height(Spot.NAV),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spot.places.forEach { p ->
            val on = p == place
            Column(
                Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, indication = null, onClick = felt { onPlace(p) }),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Icon(placeIco(p), if (on) Ink.ink else Ink.mid, 24.dp, on = on)
                Spacer(Modifier.height(4.dp))
                BasicText(placeWord(p), style = pixel(11.sp, if (on) Ink.ink else Ink.mid), maxLines = 1)
            }
        }
    }
}

@Composable
fun SpotRail(place: String, onPlace: (String) -> Unit, onSettings: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.width(Spot.RAIL).fillMaxHeight().background(Color.Black).statusBarsPadding().navigationBarsPadding().padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spot.places.forEach { p ->
            val on = p == place
            Column(
                Modifier.padding(vertical = 10.dp).width(Spot.RAIL - 12.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) Ink.plate else Color.Transparent)
                    .clickable(onClick = felt { onPlace(p) }).padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(placeIco(p), if (on) Ink.ink else Ink.mid, 26.dp, on = on)
                Spacer(Modifier.height(6.dp))
                BasicText(placeWord(p).substringAfter("Your "), style = pixel(11.sp, if (on) Ink.ink else Ink.mid), maxLines = 1)
            }
        }
        Spacer(Modifier.weight(1f))
        IconButton(Ico.COG, Ink.mid, 24.dp, onClick = onSettings)
    }
}

// ---- small pieces ----

/** A pill to choose with (Spotify's chips): lit in the accent when it's the one. */
@Composable
fun Chip(word: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(if (on) Ink.accent else Ink.plate)
            .clickable(onClick = felt(then = onClick)).padding(horizontal = 14.dp, vertical = 7.dp),
    ) { BasicText(word, style = pixel(13.sp, if (on) Color.Black else Ink.ink), maxLines = 1) }
}

/** A song's cover, rounded a little. */
@Composable
fun SpotCover(song: Song?, name: String, size: Dp, round: Dp = 4.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(round)).background(Ink.plate)) { CoverOf(song, name, Modifier.fillMaxSize(), px = 320) }
}

fun Now.progress(): Float = if (duration > 0) (positionNow().toFloat() / duration).coerceIn(0f, 1f) else 0f

/** The position, ticking along every frame while it plays. */
@Composable
fun livePosition(n: Now): Long {
    var ms by remember { mutableLongStateOf(n.positionNow()) }
    LaunchedEffect(n) {
        ms = n.positionNow()
        while (n.moving) { withFrameMillis { }; ms = n.positionNow(); kotlinx.coroutines.delay(250) }
    }
    return ms
}

fun clockOf(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }

/** The colour the player and the mini player take from the cover: its accent, darkened to sit under white type. */
@Composable
fun coverTint(song: Song?): Color {
    val accent = rememberCover(song)?.accent ?: Color(0xFF3A3A3A)
    return lerp(accent, Color.Black, .45f)
}

// ---- the mini player ----

@Composable
fun SpotMini(onOpen: () -> Unit) {
    val n = Playback.now.collectAsState().value ?: return
    if (n.stopped) return
    val tint = coverTint(n.song)
    val loved by Loved.ids.collectAsState()
    val pos = livePosition(n)
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(tint).clickable(onClick = felt(then = onOpen))) {
            Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                SpotCover(n.song, n.album.ifEmpty { n.title }, 44.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    BasicText(n.title, style = headline(16.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(n.artist + if (n.device.isNotEmpty()) "  •  ${n.device}" else "", style = pixel(12.sp, Ink.mid.copy(alpha = 1f)),
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                n.song?.let { s ->
                    val on = s.id in loved
                    IconButton(if (on) Ico.HEART_ON else Ico.HEART, if (on) Ink.accent else Ink.ink, 22.dp) { Loved.toggle(s) }
                }
                IconButton(if (n.playing) Ico.PAUSE else Ico.PLAY, Ink.ink, 22.dp) { Playback.toggle() }
            }
            // the progress, a hairline along the foot
            Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(2.dp).clip(RoundedCornerShape(1.dp)).background(Color.White.copy(alpha = .25f))) {
                val f = if (n.duration > 0) (pos.toFloat() / n.duration).coerceIn(0f, 1f) else 0f
                Box(Modifier.fillMaxWidth(f).fillMaxHeight().background(Color.White))
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

// ---- now playing ----

/** A seek bar you can drag or tap; the time on each side under it. */
@Composable
fun SeekBar(n: Now) {
    val pos = livePosition(n)
    var dragging by remember { mutableStateOf<Float?>(null) }
    var width by remember { mutableFloatStateOf(1f) }
    val f = dragging ?: if (n.duration > 0) (pos.toFloat() / n.duration).coerceIn(0f, 1f) else 0f
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(28.dp).onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(n.duration) {
                    detectTapGestures { o -> if (n.duration > 0) Playback.seek(((o.x / width).coerceIn(0f, 1f) * n.duration).toLong()) }
                }
                .pointerInput(n.duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> dragging = (o.x / width).coerceIn(0f, 1f) },
                        onDragEnd = { dragging?.let { if (n.duration > 0) Playback.seek((it * n.duration).toLong()) }; dragging = null },
                        onDragCancel = { dragging = null },
                    ) { change, _ -> dragging = (change.position.x / width).coerceIn(0f, 1f) }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Canvas(Modifier.fillMaxWidth().height(14.dp)) {
                val y = size.height / 2
                val t = if (dragging != null) 5.dp.toPx() else 4.dp.toPx()
                drawLine(Color.White.copy(alpha = .3f), Offset(0f, y), Offset(size.width, y), t, StrokeCap.Round)
                drawLine(if (dragging != null) Ink.accent else Color.White, Offset(0f, y), Offset(size.width * f, y), t, StrokeCap.Round)
                drawCircle(Color.White, 6.dp.toPx(), Offset(size.width * f, y))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            BasicText(clockOf(dragging?.let { (it * n.duration).toLong() } ?: pos), style = pixel(11.sp, Ink.mid))
            Spacer(Modifier.weight(1f))
            BasicText(if (n.duration > 0) clockOf(n.duration) else "--:--", style = pixel(11.sp, Ink.mid))
        }
    }
}

@Composable
private fun Controls(n: Now) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        IconButton(Ico.SHUFFLE, if (n.shuffle) Ink.accent else Ink.ink, 22.dp) { Playback.shuffle() }
        IconButton(Ico.PREV, Ink.ink, 30.dp) { Playback.previous() }
        Box(
            Modifier.size(68.dp).clip(CircleShape).background(Color.White).clickable(onClick = felt { Playback.toggle() }),
            contentAlignment = Alignment.Center,
        ) { Icon(if (n.playing) Ico.PAUSE else Ico.PLAY, Color.Black, 28.dp) }
        IconButton(Ico.NEXT, Ink.ink, 30.dp) { Playback.next() }
        Box {
            IconButton(Ico.REPEAT, if (n.repeat != androidx.media3.common.Player.REPEAT_MODE_OFF) Ink.accent else Ink.ink, 22.dp) { Playback.repeat() }
            if (n.repeat == androidx.media3.common.Player.REPEAT_MODE_ONE)
                BasicText("1", style = headline(11.sp, Ink.accent), modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp))
        }
    }
}

@Composable
private fun TitleRow(n: Now) {
    val loved by Loved.ids.collectAsState()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            BasicText(n.title, style = headline(26.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            BasicText(n.artist, style = pixel(15.sp, Ink.mid), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        n.song?.let { s ->
            val on = s.id in loved
            IconButton(if (on) Ico.HEART_ON else Ico.HEART, if (on) Ink.accent else Ink.ink, 26.dp) { Loved.toggle(s) }
        }
    }
}

/**
 * Now playing, Spotify's way: the cover's colour fading down into black, the cover big, the song and its heart, the seek
 * bar, the controls. [onMore] opens ink music's own player over it (lyrics, the queue, the sound, speakers, the timer).
 */
@Composable
fun SpotPlayer(onClose: () -> Unit, onMore: () -> Unit) {
    val n = Playback.now.collectAsState().value
    if (n == null) { LaunchedEffect(Unit) { onClose() }; return }
    val tint = coverTint(n.song)
    val from = when { n.album.isNotEmpty() -> n.album; else -> n.artist }
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(tint, lerp(tint, Ink.black, .6f), Ink.black)))
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
            val sideBySide = maxWidth > maxHeight && maxWidth >= 600.dp
            val head: @Composable () -> Unit = {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(Ico.DOWN, Ink.ink, 24.dp, onClick = onClose)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        BasicText("PLAYING FROM", style = pixel(10.sp, Ink.mid), maxLines = 1)
                        BasicText(from, style = headline(13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(Ico.MORE, Ink.ink, 24.dp, onClick = onMore)
                }
            }
            val foot: @Composable () -> Unit = {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    BasicText(if (n.device.isNotEmpty()) "Playing on ${n.device}" else n.quality, style = pixel(12.sp, if (n.device.isNotEmpty()) Ink.accent else Ink.mid),
                        maxLines = 1, modifier = Modifier.weight(1f))
                    // the queue, the lyrics, the sound: ink music's own player
                    IconButton(Ico.QUEUE, Ink.ink, 22.dp, onClick = onMore)
                }
            }
            if (sideBySide) {
                Column(Modifier.fillMaxSize()) {
                    head()
                    Row(Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).clip(RoundedCornerShape(8.dp))) {
                            CoverOf(n.song, n.album.ifEmpty { n.title }, Modifier.fillMaxSize(), px = 1080)
                        }
                        Spacer(Modifier.width(40.dp))
                        Column(Modifier.weight(1f).widthIn(max = 560.dp)) {
                            TitleRow(n); Spacer(Modifier.height(20.dp)); SeekBar(n); Spacer(Modifier.height(10.dp)); Controls(n); foot()
                        }
                    }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    head()
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp))) {
                            CoverOf(n.song, n.album.ifEmpty { n.title }, Modifier.fillMaxSize(), px = 1080)
                        }
                    }
                    TitleRow(n)
                    Spacer(Modifier.height(16.dp))
                    SeekBar(n)
                    Spacer(Modifier.height(6.dp))
                    Controls(n)
                    foot()
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

// ---- recently played ----

/** A song heard, as a song to play again: the library's, one seen this run, else a YouTube one made from its words. */
fun songOfHeard(h: History.Heard): Song? = Library.song(h.id) ?: YouTubeMusic.known(h.id) ?: h.id.takeIf { it.startsWith("y") }?.let { id ->
    val video = id.removePrefix("y")
    Song(id, android.net.Uri.parse("ytm://$video"), h.title, h.artist, h.album, id, h.artist.substringBefore(", "), 0, 1, 0, 0,
        art = h.art.ifEmpty { "https://i.ytimg.com/vi/$video/hqdefault.jpg" }, format = "youtube")
}

/** What's been heard, newest first, one line a song (the same song again in a row, once). */
suspend fun recentlyHeard(c: android.content.Context, most: Int = 500): List<Pair<History.Heard, Song?>> = withContext(Dispatchers.IO) {
    val all = History.read(c).asReversed()
    val out = ArrayList<Pair<History.Heard, Song?>>()
    var last: String? = null
    for (h in all) {
        if (h.id == last) continue
        last = h.id
        out += h to songOfHeard(h)
        if (out.size >= most) break
    }
    out
}

private fun dayOf(at: Long): String {
    val d = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val today = java.time.LocalDate.now()
    return when (d) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> if (d.isAfter(today.minusDays(7))) d.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
            else d.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM" + if (d.year != today.year) " yyyy" else ""))
    }
}

@Composable
fun HistoryPage(pages: Pages) {
    val ctx = LocalContext.current
    val playingId = Playback.now.collectAsState().value?.song?.id
    // read again as songs change (one heard through is written down as the next begins)
    val heard by produceState<List<Pair<History.Heard, Song?>>?>(null, playingId) { value = recentlyHeard(ctx) }
    val foot = LocalFoot.current
    FrostedPage(onClose = { pages.back() }) { _, top ->
        val list = heard
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 24.dp, bottom = foot + 24.dp)) {
            item {
                BasicText("Recently played", style = headline(30.sp), modifier = Modifier.padding(bottom = 6.dp))
                BasicText(if (Private.on(ctx)) "Private listening is on: nothing new is kept" else "Songs you played for 30 seconds or more, on this phone",
                    style = pixel(12.sp, Ink.mid), modifier = Modifier.padding(bottom = 12.dp))
            }
            if (list == null) item { BasicText("…", style = pixel(14.sp, Ink.mid)) }
            else if (list.isEmpty()) item { BasicText("Nothing yet. Play something for half a minute and it shows up here.", style = pixel(14.sp, Ink.mid)) }
            else {
                val playable = list.mapNotNull { it.second }
                var day = ""
                list.forEach { (h, s) ->
                    val d = dayOf(h.at)
                    if (d != day) { day = d; item(key = "d$d${h.at}") { BasicText(d, style = headline(18.sp), modifier = Modifier.padding(top = 18.dp, bottom = 8.dp)) } }
                    item(key = "h${h.at}${h.id}") {
                        val time = java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(h.at))
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = s != null, onClick = felt { val i = playable.indexOf(s); if (i >= 0) Playback.play(playable, i) })
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SpotCover(s, h.album.ifEmpty { h.title }, 52.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                BasicText(h.title, style = headline(15.sp, if (s?.id == playingId && s != null) Ink.accent else Ink.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                BasicText(h.artist + "  •  " + time, style = pixel(12.sp, Ink.mid), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (s != null) IconButton(Ico.MORE, Ink.mid, 18.dp) { pages.open(Page.AddTo(s)) }
                        }
                    }
                }
            }
        }
    }
}

// ---- home ----

private fun greeting(): String = when (java.time.LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

/** Home's head (above ink music's own shelves): the greeting, the chips, and the songs you played lately as cards. */
@Composable
fun SpotHomeHead(pages: Pages, onPlace: (String) -> Unit) {
    val ctx = LocalContext.current
    val playingId = Playback.now.collectAsState().value?.song?.id
    val recent by produceState<List<Song>>(emptyList(), playingId) {
        value = recentlyHeard(ctx, 60).mapNotNull { it.second }.distinctBy { it.id }.take(8)
    }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(greeting(), style = headline(28.sp), modifier = Modifier.weight(1f), maxLines = 1)
            IconButton(Ico.CLOCK, Ink.ink, 24.dp) { pages.open(Page.History) }
            IconButton(Ico.COG, Ink.ink, 24.dp) { pages.open(Page.Settings) }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Chip("Music", true) {} }
            item { Chip("Podcasts", false) { pages.open(Page.Place("podcasts")) } }
            item { Chip("Radio", false) { pages.open(Page.Place("radio")) } }
            item { Chip("Discover", false) { pages.open(Page.Place("ink")) } }
        }
        Spacer(Modifier.height(14.dp))
        if (recent.isNotEmpty()) {
            val cols = if (wide()) 4 else 2
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                recent.chunked(cols).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { s ->
                            Row(
                                Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(6.dp)).background(Ink.plate)
                                    .clickable(onClick = felt { Playback.play(recent, recent.indexOf(s)) }),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SpotCover(s, s.album.ifEmpty { s.title }, 56.dp, round = 0.dp)
                                BasicText(s.title, style = headline(13.sp), maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp))
                            }
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText("Recently played", style = headline(22.sp), modifier = Modifier.weight(1f))
                BasicText("Show all", style = pixel(13.sp, Ink.mid), modifier = Modifier.clickable(onClick = felt { pages.open(Page.History) }).padding(6.dp))
            }
        }
    }
}

// ---- search ----

private val browseColours = listOf(
    0xFFE13300, 0xFF1E3264, 0xFF8400E7, 0xFF27856A, 0xFFE8115B, 0xFF148A08, 0xFFBC5900, 0xFF509BF5,
    0xFFAF2896, 0xFF477D95, 0xFFD84000, 0xFF0D73EC, 0xFF8D67AB, 0xFFBA5D07, 0xFF503750, 0xFF777777,
).map { Color(it) }

@Composable
private fun BrowseCard(word: String, colour: Color, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(8.dp)).background(colour)
            .clickable(onClick = felt(then = onClick)).padding(12.dp),
    ) { BasicText(word, style = headline(17.sp), maxLines = 2, overflow = TextOverflow.Ellipsis) }
}

@Composable
fun SpotSearch(pages: Pages, top: Dp, foot: Dp) {
    val ctx = LocalContext.current
    val moods by produceState(Moods.kept(ctx)) { value = Moods.read(ctx) ?: value }
    val grid = rememberLazyGridState()
    LazyVerticalGrid(
        GridCells.Adaptive(160.dp), state = grid, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top + 6.dp, bottom = foot + 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText("Search", style = headline(28.sp), modifier = Modifier.weight(1f))
                    IconButton(Ico.CLOCK, Ink.ink, 24.dp) { pages.open(Page.History) }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(6.dp)).background(Color.White)
                        .clickable(onClick = felt { pages.open(Page.Find) }).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Ico.SEARCH, Color(0xFF121212), 22.dp, on = true)
                    Spacer(Modifier.width(10.dp))
                    BasicText("What do you want to listen to?", style = pixel(15.sp, Color(0xFF535353)), maxLines = 1)
                }
                BasicText("Start browsing", style = headline(18.sp), modifier = Modifier.padding(top = 22.dp, bottom = 2.dp))
            }
        }
        val doors = listOf(
            "Charts" to { pages.open(Page.ChartsAll) },
            "New releases" to { pages.open(Page.NewReleases) },
            "Radio" to { pages.open(Page.Place("radio")) },
            "Podcasts" to { pages.open(Page.Place("podcasts")) },
            "Discover" to { pages.open(Page.Place("ink")) },
            "Moods & genres" to { pages.open(Page.AllMoods) },
        )
        items(doors) { (word, go) -> BrowseCard(word, browseColours[doors.indexOfFirst { it.first == word } % browseColours.size], go) }
        val all = moods.orEmpty().sortedBy { Moods.rank(it.title) }
        if (all.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { BasicText("Browse all", style = headline(18.sp), modifier = Modifier.padding(top = 10.dp)) }
            items(all, key = { it.title + it.params }) { m ->
                BrowseCard(m.title, browseColours[(m.title.hashCode() and 0x7fffffff) % browseColours.size]) { Moods.open(ctx, m); pages.open(Page.Mood(m)) }
            }
        }
    }
}

// ---- a place (radio, podcasts, discover) opened as a page from home or search ----

@Composable
fun PlacePage(key: String, pages: Pages) {
    val foot = LocalFoot.current
    FrostedPage(onClose = { pages.back() }) { _, top ->
        Column(Modifier.fillMaxSize()) {
            val pad = PaddingValues(start = 20.dp, end = 20.dp, top = top + 4.dp, bottom = foot + 24.dp)
            when (key) {
                "radio" -> RadioPlace(pages, pad, rememberLazyGridState())
                "podcasts" -> PodcastsPlace(pages, pad, rememberLazyGridState())
                else -> ExplorePage(pages, pad, rememberLazyListState())
            }
        }
    }
}

// ---- your library's head (the library's tabs as chips) ----

@Composable
fun SpotLibraryHead(tabs: List<String>, tab: String, onTab: (Int) -> Unit, pages: Pages, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(Ink.black).statusBarsPadding().padding(top = 8.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText("Your Library", style = headline(26.sp), modifier = Modifier.weight(1f))
            IconButton(Ico.SEARCH, Ink.ink, 24.dp) { pages.open(Page.Find) }
            IconButton(Ico.CLOCK, Ink.ink, 24.dp) { pages.open(Page.History) }
            IconButton(Ico.PLUS, Ink.ink, 24.dp) { val m = PhoneLists.make("", emptyList()); pages.open(Page.Mine(m.id)) }
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(tabs) { i, t -> Chip(placeName(t).replaceFirstChar { it.uppercase() }, t == tab) { onTab(i) } }
        }
    }
}
