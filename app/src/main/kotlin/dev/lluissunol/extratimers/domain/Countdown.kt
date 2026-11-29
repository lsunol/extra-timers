package dev.lluissunol.extratimers.domain

/**
 * Compte enrere d'un camp (D-04): només l'instant final, per poder ordenar i programar alarmes.
 */
data class Countdown(val endsAt: Long) {
  /** Temps restant a l'instant [now], mai negatiu. */
  fun remaining(now: Long): Long = (endsAt - now).coerceAtLeast(0L)

  /** Cert quan ja ha arribat a zero. */
  fun finished(now: Long): Boolean = remaining(now) == 0L
}
