package dev.lluissunol.extratimers.domain

/**
 * Rellotge monotònic injectable.
 *
 * A l'app és `SystemClock.elapsedRealtime()` (compta el son profund i no el mou l'usuari); als
 * tests és un rellotge fals que s'avança a mà.
 */
fun interface Clock {
  fun now(): Long
}
