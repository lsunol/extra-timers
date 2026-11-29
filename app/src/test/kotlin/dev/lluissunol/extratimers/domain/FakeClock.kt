package dev.lluissunol.extratimers.domain

/** Rellotge fals per als tests: només avança quan se li diu. */
class FakeClock(var current: Long = 0L) : Clock {
  override fun now(): Long = current

  /** Avança el rellotge [ms] mil·lisegons i retorna el nou instant. */
  fun advanceBy(ms: Long): Long {
    current += ms
    return current
  }

  /** Fixa el rellotge a [instant] i el retorna. */
  fun setTo(instant: Long): Long {
    current = instant
    return current
  }
}
