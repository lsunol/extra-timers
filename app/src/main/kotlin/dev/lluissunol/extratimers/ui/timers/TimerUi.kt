package dev.lluissunol.extratimers.ui.timers

import android.os.SystemClock
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import kotlinx.coroutines.delay

/** Període del ticker: un segon, alineat al rellotge. */
private const val TICK_MS = 1_000L

/**
 * Instant actual (`elapsedRealtime`) alineat al segon, amb **un sol ticker per pantalla**.
 *
 * Només corre mentre [active] és cert (algun cronòmetre o compte enrere en marxa); si no, dona
 * l'instant actual una vegada i prou. Cada fila en deriva el seu temps amb `elapsed(now)` /
 * `remaining(now)`: no hi ha temporitzadors per fila ni cap valor acumulat a mà.
 */
@Composable
fun rememberTickerNow(active: Boolean): Long =
  produceState(initialValue = SystemClock.elapsedRealtime(), active) {
    value = SystemClock.elapsedRealtime()
    while (active) {
      delay(TICK_MS - (SystemClock.elapsedRealtime() % TICK_MS))
      value = SystemClock.elapsedRealtime()
    }
  }.value

/**
 * Text de temps amb figures tabulars (`tnum`): els dígits no canvien d'amplada i les xifres no
 * ballen quan passa un segon. Sempre en un color d'alt contrast (`onSurface`/`onPrimary`).
 *
 * [textAlign] serveix per centrar-lo a l'hero (`fillMaxWidth` + `Center`); a les files de les
 * llistes es deixa per defecte.
 */
@Composable
fun TimerText(
  text: String,
  fontSize: TextUnit,
  color: Color,
  modifier: Modifier = Modifier,
  textAlign: TextAlign? = null,
) {
  Text(
    text = text,
    modifier = modifier,
    color = color,
    maxLines = 1,
    textAlign = textAlign,
    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = fontSize, fontFeatureSettings = "tnum"),
  )
}
