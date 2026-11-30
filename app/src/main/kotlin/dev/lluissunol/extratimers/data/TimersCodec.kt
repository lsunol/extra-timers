package dev.lluissunol.extratimers.data

import dev.lluissunol.extratimers.domain.Countdown
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.Tournament

/**
 * Serialització de la [TimersSnapshot] a text pla.
 *
 * És Kotlin pur (ni `org.json` ni cap API d'Android) perquè es pugui provar en tests JVM: és el codi
 * que decideix si una jornada sobreviu a la mort del procés, i un error aquí es perd en silenci.
 *
 * Format (una línia de capçalera, una de dades globals i una línia per camp), amb `-` per als
 * valors absents:
 * ```
 * extra-timers-state/2
 * <fieldCount> <bootCount> <wallClockMs> <pendingAccumulatedMs|-> <pendingRunningSince|->
 * <accumulatedMs> <runningSince|-> <countdownEndsAt|->   (fieldCount línies)
 * ```
 * La versió va a la capçalera. El format `/1` (sense cronòmetre pendent) encara es llegeix, així
 * que una jornada en curs no es perd en actualitzar l'app; qualsevol altra versió es descarta en
 * lloc de malinterpretar-se ([decode] retorna `null`).
 */
object TimersCodec {
  private const val HEADER = "extra-timers-state/2"
  private const val HEADER_V1 = "extra-timers-state/1"
  private const val MISSING = "-"

  /** Instantània a text pla. */
  fun encode(snapshot: TimersSnapshot): String =
    buildString {
      appendLine(HEADER)
      appendLine(
        listOf(
            snapshot.fields.size,
            snapshot.bootCount,
            snapshot.wallClockMs,
            snapshot.pending?.accumulatedMs?.toString() ?: MISSING,
            snapshot.pending?.runningSince?.toString() ?: MISSING,
          )
          .joinToString(SEPARATOR)
      )
      snapshot.fields.forEachIndexed { index, field ->
        appendLine(
          listOf(
              field.accumulatedMs.toString(),
              field.runningSince?.toString() ?: MISSING,
              snapshot.countdowns.getOrNull(index)?.endsAt?.toString() ?: MISSING,
            )
            .joinToString(SEPARATOR)
        )
      }
    }

  /**
   * Instantània desada, o `null` si el text no és una instantània vàlida (estat corrupte, versió
   * desconeguda o fitxer tallat): val més una jornada a zero que no poder obrir l'app.
   */
  fun decode(raw: String): TimersSnapshot? {
    val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    if (lines.size < 2) return null
    val legacy = lines[0] == HEADER_V1
    if (!legacy && lines[0] != HEADER) return null

    val globals = lines[1].tokens()
    if (globals.size != if (legacy) 3 else 5) return null
    val fieldCount =
      (globals[0].toIntOrNull() ?: return null)
        .coerceIn(Tournament.MIN_FIELD_COUNT, Tournament.MAX_FIELD_COUNT)
    val bootCount = globals[1].toIntOrNull() ?: return null
    val wallClockMs = globals[2].toLongOrNull() ?: return null
    val pending =
      if (legacy) {
        null
      } else if (globals[3] == MISSING) {
        null
      } else {
        val accumulatedMs = globals[3].toLongOrNull() ?: return null
        val runningSince = globals[4].toLongOrNull()
        FieldTimer(accumulatedMs = accumulatedMs.coerceAtLeast(0L), runningSince = runningSince)
      }

    val fields = ArrayList<FieldTimer>(fieldCount)
    val countdowns = ArrayList<Countdown?>(fieldCount)
    for (index in 0 until fieldCount) {
      val values = lines.getOrNull(FIRST_FIELD_LINE + index)?.tokens() ?: return null
      if (values.size != 3) return null
      val accumulatedMs = values[0].toLongOrNull()?.coerceAtLeast(0L) ?: return null
      val runningSince = values[1].toLongOrNull()
      val countdownEndsAt = values[2].toLongOrNull()
      fields += FieldTimer(accumulatedMs = accumulatedMs, runningSince = runningSince)
      countdowns += countdownEndsAt?.let(::Countdown)
    }
    return TimersSnapshot(
      fields = fields,
      countdowns = countdowns,
      pending = pending,
      bootCount = bootCount,
      wallClockMs = wallClockMs,
    )
  }

  private const val SEPARATOR = " "
  private const val FIRST_FIELD_LINE = 2

  private fun String.tokens(): List<String> = split(SEPARATOR).filter { it.isNotEmpty() }
}
