package dev.lluissunol.extratimers.domain

import java.util.Locale

/**
 * Format dels temps: `mm:ss` i, a partir d'una hora, `h:mm:ss` (spec de disseny).
 *
 * Cronòmetre: s'arrodoneix cap avall (el segon només canvia quan ha passat). Compte enrere: cap
 * amunt, perquè `00:00` aparegui exactament quan s'acaba.
 */
fun formatElapsed(ms: Long): String = formatSeconds(floorSeconds(ms))

/** Com [formatElapsed] però arrodonint cap amunt i tractant els negatius com a zero. */
fun formatRemaining(ms: Long): String = formatSeconds(ceilSeconds(ms))

private fun floorSeconds(ms: Long): Long = ms.coerceAtLeast(0L) / 1000L

private fun ceilSeconds(ms: Long): Long {
  val clamped = ms.coerceAtLeast(0L)
  return (clamped + 999L) / 1000L
}

private fun formatSeconds(totalSeconds: Long): String {
  val hours = totalSeconds / 3600L
  val minutes = (totalSeconds % 3600L) / 60L
  val seconds = totalSeconds % 60L
  return if (hours > 0L) {
    String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
  } else {
    String.format(Locale.US, "%02d:%02d", minutes, seconds)
  }
}
