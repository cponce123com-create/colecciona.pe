package pe.colecciona.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import pe.colecciona.app.ui.theme.Tone

/** Fiesta por una serie terminada: las monedas entran una por una y se puede compartir un afiche. */
@Composable
internal fun CelebrationScreen(series: Catalog.Series, counts: Map<String, Int>, onClose: () -> Unit, onMessage: (String) -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val coins = remember(series, counts) { Catalog.shown(AppSettings.silver || series.id in setOf("bic", "pla")).filter { Catalog.seriesOf(it).id == series.id } }
    val spots = remember(coins.size) { Bouquet.of(coins.size) }
    val still = remember { stillness(context) }
    val time = remember { Animatable(if (still) 1f else 0f) }
    val length = 900 + 90 * coins.size.coerceAtMost(20) + 2600
    LaunchedEffect(series.id) { if (!still) time.animateTo(1f, tween(length, easing = LinearEasing)) }
    var working by remember { mutableStateOf(false) }
    BackHandler(onBack = onClose)
    val dress = Dress.of(series.id)
    Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) {}) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Color(dress.base)); val middle = Offset(size.width / 2, size.height * .46f); val far = size.height
            val open = (time.value * length / 700f).coerceAtMost(1f)
            rotate(time.value * 40f, middle) { for (i in 0 until 24) drawArc(Color(dress.rim).copy(alpha = .38f * open), i * 15f, 7.5f, true, Offset(middle.x - far, middle.y - far), Size(far * 2, far * 2)) }
            // Papel picado con los colores de la franja; termina de caer con la animación.
            if (time.value < 1f) for (i in 0 until 70) {
                val seed = (i * 7919 % 997) / 997f; val fall = time.value * (1.5f + (i % 5) * .22f) - seed * .75f; if (fall < 0f || fall > 1.1f) continue
                val x = ((i * 0.6180339f) % 1f) * size.width + sin(fall * 9 + i) * 22.dp.toPx(); val side = (6 + 7 * seed).dp.toPx()
                rotate(fall * 700 * (if (i % 2 == 0) 1 else -1), Offset(x, fall * size.height)) { drawRect(confetti[i % confetti.size], Offset(x - side / 2, fall * size.height - side / 4), Size(side, side / 2)) }
            }
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (Completed.upToDateOnly(series, coins.size)) "¡Al día con la serie!" else "¡Serie completa!", Modifier.padding(top = 20.dp), color = Tone.Corn, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
                Text(shortTitle(series), Modifier.padding(top = 6.dp), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text("Tienes las ${coins.size} monedas", Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                val side = minOf(maxWidth, maxHeight)
                Box(Modifier.size(side)) {
                    spots.forEachIndexed { i, spot ->
                        val wide = side * spot.size
                        CoinImage(coins[i].id, Modifier.offset(side * spot.x - wide / 2, side * spot.y - wide / 2).size(wide).graphicsLayer {
                            val t = ((time.value * length - 250 - 90 * i.coerceAtMost(20)) / 520f).coerceIn(0f, 1f)
                            // Llega grande, se pasa un poquito y se asienta.
                            val back = 1 + 2.7f * (t - 1) * (t - 1) * (t - 1) + 1.7f * (t - 1) * (t - 1); alpha = (t * 3).coerceAtMost(1f); val s = .3f + .7f * back; scaleX = s; scaleY = s; rotationZ = (1 - t) * -140f
                        }, described = false)
                    }
                }
            }
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                MainButton(if (working) "Preparando…" else "Compartir mi logro", Modifier.fillMaxWidth(), enabled = !working, icon = if (working) null else Icons.Default.Share) {
                    working = true
                    scope.launch {
                        try {
                            val files = withContext(Dispatchers.IO) { drawing.withLock { AlbumExport.files(context, listOf(AlbumPage.Poster(series, coins, AppSettings.albumName))) } }
                            context.startActivity(AlbumExport.intent(context, files, "${if (Completed.upToDateOnly(series, coins.size)) "Estoy al día con" else "¡Completé"} la serie ${shortTitle(series)}${if (Completed.upToDateOnly(series, coins.size)) "" else "!"} Hecho con Colecciona.pe", "Compartir mi logro"))
                        } catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { onMessage("No se pudo crear la imagen. Revisa que haya espacio libre.") } finally { working = false }
                    }
                }
                TextButton(onClose, Modifier.padding(top = 4.dp)) { Text("Seguir", color = Tone.Alpaca) }
            }
        }
    }
}

private val confetti = listOf(Color(0xFFFFC548), Color(0xFFF3EDE2), Color(0xFFD8263A), Color(0xFFFF8A5C))
