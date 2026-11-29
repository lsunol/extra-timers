package dev.lluissunol.extratimers.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentTest {
  private val clock = FakeClock()

  @Test
  fun novaJornada_teElsCampsPerDefecteAZero() {
    val tournament = Tournament()

    assertEquals(Tournament.DEFAULT_FIELD_COUNT, tournament.fieldCount)
    assertTrue(tournament.fields.all { it == FieldTimer() })
    assertFalse(tournament.countdownRoundActive)
    assertEquals(0, tournament.activeFieldCount(clock.now()))
  }

  @Test
  fun withFieldCount_conservaElsExistents_iAfegeixAZero() {
    clock.setTo(0L)
    val running = Tournament().startField(0, clock.now())
    clock.advanceBy(1_000L)
    val twoFields = running.withFieldCount(2)

    assertEquals(2, twoFields.fieldCount)
    assertEquals(1_000L, twoFields.fields[0].elapsed(clock.now()))
    assertEquals(FieldTimer(), twoFields.fields[1])

    val eightFields = twoFields.withFieldCount(8)
    assertEquals(8, eightFields.fieldCount)
    assertEquals(1_000L, eightFields.fields[0].elapsed(clock.now()))
    assertTrue(eightFields.fields.drop(2).all { it == FieldTimer() })
  }

  @Test
  fun withFieldCount_truncaElsSobrants() {
    val tournament = Tournament().withFieldCount(4)

    assertEquals(4, tournament.fieldCount)
    assertEquals(4, tournament.countdowns.size)
  }

  @Test
  fun withFieldCount_mateixNombre_retornaElMateixEstat() {
    val tournament = Tournament()

    assertSame(tournament, tournament.withFieldCount(Tournament.DEFAULT_FIELD_COUNT))
  }

  @Test(expected = IllegalArgumentException::class)
  fun withFieldCount_foraDeRang_falla() {
    Tournament().withFieldCount(0)
  }

  @Test
  fun startField_iStopField_acumulen() {
    clock.setTo(0L)
    val started = Tournament().startField(1, clock.now())
    clock.advanceBy(2_000L)
    val stopped = started.stopField(1, clock.now())

    assertTrue(started.fields[1].isRunning)
    assertFalse(stopped.fields[1].isRunning)
    assertEquals(2_000L, stopped.fields[1].accumulatedMs)
    // Els altres camps no es toquen.
    assertEquals(FieldTimer(), stopped.fields[0])
  }

  @Test
  fun toggleField_engegaIAtura() {
    clock.setTo(0L)
    val started = Tournament().toggleField(2, clock.now())
    clock.advanceBy(1_500L)
    val stopped = started.toggleField(2, clock.now())

    assertTrue(started.fields[2].isRunning)
    assertEquals(1_500L, stopped.fields[2].accumulatedMs)
  }

  @Test
  fun indexForaDeRang_esIgnorat() {
    val tournament = Tournament()

    assertSame(tournament, tournament.startField(-1, clock.now()))
    assertSame(tournament, tournament.startField(tournament.fieldCount, clock.now()))
    assertSame(tournament, tournament.toggleField(99, clock.now()))
  }

  @Test
  fun endDay_aturaElCronometreEnMarxa_iElCompta() {
    clock.setTo(0L)
    var tournament = Tournament().startField(0, clock.now())
    clock.advanceBy(5_000L)

    tournament = tournament.endDay(clock.now())

    assertFalse(tournament.fields[0].isRunning)
    assertEquals(5_000L, tournament.fields[0].accumulatedMs)
    // Comença ara (5000) i dura els 5000 ms acumulats.
    assertEquals(Countdown(endsAt = 10_000L), tournament.countdowns[0])
    assertNull(tournament.countdowns[1])
    assertTrue(tournament.countdownRoundActive)
  }

  @Test
  fun endDay_conservaElsTempsAcumulats() {
    clock.setTo(0L)
    var tournament = Tournament().startField(0, clock.now())
    clock.advanceBy(3_000L)
    tournament = tournament.stopField(0, clock.now()).withFieldCount(3)
    clock.advanceBy(2_000L)
    tournament = tournament.startField(2, clock.now())
    clock.advanceBy(4_000L)

    tournament = tournament.endDay(clock.now())

    assertEquals(3_000L, tournament.fields[0].accumulatedMs)
    assertEquals(4_000L, tournament.fields[2].accumulatedMs)
    assertEquals(0L, tournament.fields[1].accumulatedMs)
    // El compte enrere de cada camp amb temps comença ara (9000) i dura el seu temps acumulat.
    assertEquals(Countdown(endsAt = 12_000L), tournament.countdowns[0])
    assertNull(tournament.countdowns[1])
    assertEquals(Countdown(endsAt = 13_000L), tournament.countdowns[2])
  }

  @Test
  fun endDay_senseCampsAmbTemps_retornaElMateixEstat() {
    val tournament = Tournament()

    assertSame(tournament, tournament.endDay(clock.now()))
  }

  @Test
  fun stopCountdown_deixaElsComptesANull_iConservaElsTemps() {
    clock.setTo(0L)
    var tournament = Tournament().startField(0, clock.now())
    clock.advanceBy(2_000L)
    tournament = tournament.endDay(clock.now())

    val stopped = tournament.stopCountdown()

    assertFalse(stopped.countdownRoundActive)
    assertTrue(stopped.countdowns.all { it == null })
    assertEquals(2_000L, stopped.fields[0].accumulatedMs)
    assertSame(stopped, stopped.stopCountdown())
  }

  @Test
  fun resetDay_hoPosatTotAZero() {
    clock.setTo(0L)
    var tournament = Tournament().withFieldCount(3).startField(1, clock.now())
    clock.advanceBy(2_000L)
    tournament = tournament.endDay(clock.now())

    val reset = tournament.resetDay()

    assertEquals(3, reset.fieldCount)
    assertTrue(reset.fields.all { it == FieldTimer() })
    assertFalse(reset.countdownRoundActive)
    assertSame(reset, reset.resetDay())
  }

  @Test
  fun countdownRows_ordenaPelQueAcabaAbans() {
    clock.setTo(0L)
    var tournament = Tournament().withFieldCount(3)
    tournament = tournament.startField(0, clock.now())
    clock.advanceBy(1_000L)
    tournament = tournament.startField(1, clock.now())
    clock.advanceBy(1_000L)
    tournament = tournament.startField(2, clock.now())
    clock.advanceBy(1_000L)
    // Acumulats en aturar-se (a now = 3000): camp 0 = 3000, camp 1 = 2000, camp 2 = 1000.
    tournament = tournament.endDay(clock.now())

    val rows = tournament.countdownRows(clock.now())

    assertEquals(listOf(2, 1, 0), rows.map { it.fieldIndex })
    assertEquals(listOf(1_000L, 2_000L, 3_000L), rows.map { it.remainingMs })
  }

  @Test
  fun countdownRows_desempat_ordreEstablePerCamp() {
    clock.setTo(0L)
    var tournament = Tournament().withFieldCount(3).startField(0, clock.now()).startField(2, clock.now())
    clock.advanceBy(1_000L)
    tournament = tournament.endDay(clock.now())

    val rows = tournament.countdownRows(clock.now())

    // Camps 0 i 2 tenen el mateix temps i acaben al mateix instant: es manté l'ordre de camp.
    assertEquals(listOf(0, 2), rows.map { it.fieldIndex })
    assertEquals(listOf(1_000L, 1_000L), rows.map { it.remainingMs })
  }

  @Test
  fun countdownRows_elsAcabatsBaixenAlFinal() {
    clock.setTo(0L)
    var tournament = Tournament().withFieldCount(3).startField(0, clock.now())
    clock.advanceBy(1_000L)
    tournament = tournament.startField(1, clock.now())
    clock.advanceBy(1_000L)
    tournament = tournament.startField(2, clock.now())
    clock.advanceBy(1_000L)
    // Acabats a 3000 (ara): camp 0 a 6000, camp 1 a 5000, camp 2 a 4000.
    tournament = tournament.endDay(clock.now())

    val rows = tournament.countdownRows(clock.now() + 1_500L) // 4500: el camp 2 ja ha acabat

    assertEquals(listOf(1, 0, 2), rows.map { it.fieldIndex })
    assertEquals(listOf(false, false, true), rows.map { it.finished })
    assertEquals(0L, rows.last().remainingMs)
  }

  @Test
  fun allFinished_iActiveFieldCount() {
    clock.setTo(0L)
    var tournament = Tournament().withFieldCount(2).startField(0, clock.now())
    clock.advanceBy(1_000L)
    tournament = tournament.endDay(clock.now())

    assertEquals(1, tournament.activeFieldCount(clock.now()))
    assertFalse(tournament.allFinished(clock.now()))
    assertTrue(tournament.allFinished(clock.now() + 1_000L))
  }

  @Test
  fun allFinished_senseRondaActiva_esFals() {
    assertFalse(Tournament().allFinished(clock.now()))
  }
}
