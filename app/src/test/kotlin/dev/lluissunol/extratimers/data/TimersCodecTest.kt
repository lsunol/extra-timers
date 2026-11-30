package dev.lluissunol.extratimers.data

import dev.lluissunol.extratimers.domain.Countdown
import dev.lluissunol.extratimers.domain.FakeClock
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.Tournament
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests del codec de persistència: és el codi que decideix si una jornada sobreviu a la mort del
 * procés, així que ha de restaurar les marques de temps tal com eren (i no reinterpretar-les).
 */
class TimersCodecTest {

  private val clock = FakeClock(current = 5_000L)

  private val tournament =
    Tournament(
      fields =
        listOf(
          FieldTimer(accumulatedMs = 90_000L), // aturat
          FieldTimer(accumulatedMs = 500L, runningSince = 4_000L), // corrent
          FieldTimer(), // sense temps
        ),
      countdowns = listOf(null, Countdown(endsAt = 20_000L), null),
    )

  private fun desaIRestaura(
    tournament: Tournament = this.tournament,
    bootCount: Int = 3,
  ): TimersSnapshot {
    val saved = TimersSnapshot.fromTournament(tournament, bootCount = bootCount, wallClockMs = 1_700_000_000_000L)
    val raw = TimersCodec.encode(saved)
    // El procés mor i torna: només sobreviu el text desat.
    return requireNotNull(TimersCodec.decode(raw)) { "El text desat hauria de ser vàlid" }
  }

  @Test
  fun encodeIDecode_conservenLaInstantania() {
    val snapshot = TimersSnapshot.fromTournament(tournament, bootCount = 3, wallClockMs = 42L)

    val restored = TimersCodec.decode(TimersCodec.encode(snapshot))

    assertEquals(snapshot, restored)
  }

  @Test
  fun restauracio_ambElRellotgeAvancat_elCorrentContinuaIlAturatNo() {
    val restored = desaIRestaura().restoreOrReset(bootCount = 3, savedBootCount = 3)
    assertFalse(restored.resetAfterReboot)

    clock.advanceBy(60_000L) // el procés ha estat mort un minut
    val now = clock.now()
    val fields = restored.snapshot.toTournament().fields

    assertEquals("Un camp aturat no compta mentre l'app és mort", 90_000L, fields[0].elapsed(now))
    assertEquals("Un camp corrent continua comptant", 500L + (now - 4_000L), fields[1].elapsed(now))
    assertEquals(0L, fields[2].elapsed(now))
    assertTrue(fields[1].isRunning)
    assertFalse(fields[0].isRunning)
  }

  @Test
  fun restauracio_durantElCompteEnrere_elsComptesEsConserven() {
    val restored = desaIRestaura().restoreOrReset(bootCount = 3, savedBootCount = 3).snapshot

    clock.advanceBy(10_000L)
    val restoredTournament = restored.toTournament()

    assertEquals(Countdown(endsAt = 20_000L), restoredTournament.countdowns[1])
    assertTrue(restoredTournament.countdownRoundActive)
    // `endsAt` és una marca d'`elapsedRealtime`: es conserva i el que queda baixa amb el rellotge.
    assertEquals(15_000L, clock.now())
    assertEquals(5_000L, restoredTournament.countdowns[1]!!.remaining(clock.now()))
    assertEquals(listOf(1), restoredTournament.countdownRows(clock.now()).map { it.fieldIndex })
  }

  @Test
  fun restauracio_ambUnAltreBootCount_descartaElsTempsPeroConservaElsCamps() {
    val restored = desaIRestaura().restoreOrReset(bootCount = 4, savedBootCount = 3)

    assertTrue(restored.resetAfterReboot)
    val restoredTournament = restored.snapshot.toTournament()
    assertEquals(3, restoredTournament.fieldCount)
    assertTrue(restoredTournament.fields.all { it == FieldTimer() })
    assertTrue(restoredTournament.countdowns.all { it == null })
  }

  @Test
  fun encodeIDecode_conservenElCronometrePendent() {
    clock.setTo(1_000L)
    val withPending = tournament.createPending().startPending(clock.now())

    val restored = desaIRestaura(withPending)

    assertTrue(restored.toTournament().hasPending)
    assertEquals(FieldTimer(runningSince = 1_000L), restored.pending)
  }

  @Test
  fun encode_senseCronometrePendent_elDesaAmbGuions() {
    val raw = TimersCodec.encode(TimersSnapshot(fields = listOf(FieldTimer()), countdowns = listOf(null)))

    assertEquals("-", raw.lines()[1].split(" ").let { it[it.size - 2] })
    assertNull(requireNotNull(TimersCodec.decode(raw)).pending)
  }

  /** Una jornada desada per la 1.0.0 (format `/1`) encara s'ha de poder recuperar. */
  @Test
  fun decode_formatV1_esLlegeixSenseCronometrePendent() {
    val raw = "extra-timers-state/1\n3 5 7\n1000 - -\n0 - -\n0 4000 -\n"

    val restored = requireNotNull(TimersCodec.decode(raw))

    assertEquals(3, restored.fields.size)
    assertEquals(FieldTimer(accumulatedMs = 1_000L), restored.fields[0])
    assertEquals(FieldTimer(runningSince = 4_000L), restored.fields[2])
    assertNull(restored.pending)
  }

  @Test
  fun decode_ambCronometrePendent_trencat_retornaNull() {
    val raw = TimersCodec.encode(TimersSnapshot.fromTournament(tournament.createPending().startPending(1_000L), 3, 0L))

    // Globals amb el cronòmetre pendent a mitges (falta el `runningSince`).
    assertNull(TimersCodec.decode(raw.replaceFirst("3 3 0 0 1000", "3 3 0 0")))
  }

  @Test
  fun decode_textInvalid_retornaNull() {
    assertNull(TimersCodec.decode(""))
    assertNull(TimersCodec.decode("no és cap estat"))
    // Versió desconeguda: val més una jornada a zero que interpretar-lo malament.
    assertNull(TimersCodec.decode(TimersCodec.encode(TimersSnapshot()).replaceFirst("extra-timers-state/2", "extra-timers-state/9")))
  }

  @Test
  fun decode_fitxerTallat_retornaNull() {
    val raw = TimersCodec.encode(TimersSnapshot.fromTournament(tournament, bootCount = 3, wallClockMs = 0L))
    // Capçalera + globals + 1 camp dels 3 que diu la capçalera (s'ha perdut escrivint).
    val truncated = raw.lines().take(3).joinToString("\n")

    assertNull(TimersCodec.decode(truncated))
  }

  @Test
  fun decode_valorNoNumeric_retornaNull() {
    val raw = TimersCodec.encode(TimersSnapshot(fields = listOf(FieldTimer()), countdowns = listOf(null)))

    assertNull(TimersCodec.decode(raw.replace("\n0 - -", "\nA - -")))
  }

  @Test
  fun decode_nombreDeCampsForaDeRang_sAcota() {
    val raw = "extra-timers-state/1\n100 7 99\n" + (0 until 100).joinToString("\n") { "1000 - -" } + "\n"

    val restored = requireNotNull(TimersCodec.decode(raw))

    assertEquals(Tournament.MAX_FIELD_COUNT, restored.fields.size)
    assertTrue(restored.fields.all { it.accumulatedMs == 1_000L })
  }

  @Test
  fun decode_acceptaEspaisDeMes() {
    val raw = "extra-timers-state/1\n  2   5   7 \n\n1000  -  2000\n0 - -\n"

    val restored = requireNotNull(TimersCodec.decode(raw))

    assertEquals(2, restored.fields.size)
    assertEquals(5, restored.bootCount)
    assertEquals(7L, restored.wallClockMs)
    assertEquals(FieldTimer(accumulatedMs = 1_000L), restored.fields[0])
    assertEquals(Countdown(endsAt = 2_000L), restored.countdowns[0])
    assertNull(restored.countdowns[1])
  }
}
