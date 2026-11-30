package dev.lluissunol.extratimers.domain

/**
 * Cronòmetre d'un camp amb aturades (D-03).
 *
 * Es guarda el temps acumulat i, si corre, la marca en què va començar; el valor mostrat sempre es
 * deriva de `now`. Cada engegar/aturar és una aturada; un camp en pot acumular diverses.
 */
data class FieldTimer(
  val accumulatedMs: Long = 0L,
  val runningSince: Long? = null,
) {
  val isRunning: Boolean
    get() = runningSince != null

  /**
   * Cert si aquest camp ja té un cronòmetre: corre o té temps desat (D-11).
   *
   * És el criteri d'«ocupat»: un camp amb el cronòmetre a 00:00 i aturat torna a estar lliure.
   */
  val hasTimer: Boolean
    get() = isRunning || accumulatedMs > 0

  /** Temps acumulat més el tram que corre, a l'instant [now]. */
  fun elapsed(now: Long): Long = accumulatedMs + (runningSince?.let { now - it } ?: 0L)

  /** Engega el cronòmetre. Idempotent: si ja corre, no el reinicia. */
  fun start(now: Long): FieldTimer = if (isRunning) this else copy(runningSince = now)

  /** Atura el cronòmetre acumulant el tram corregut. Idempotent: si ja està aturat, res. */
  fun stop(now: Long): FieldTimer =
    if (isRunning) copy(accumulatedMs = elapsed(now), runningSince = null) else this
}
