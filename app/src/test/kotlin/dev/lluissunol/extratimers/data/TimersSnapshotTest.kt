package dev.lluissunol.extratimers.data

import dev.lluissunol.extratimers.domain.Countdown
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.Tournament
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimersSnapshotTest {
  private val saved =
    TimersSnapshot(
      fields = listOf(FieldTimer(accumulatedMs = 3_000L), FieldTimer(runningSince = 1_000L), FieldTimer()),
      countdowns = listOf(Countdown(endsAt = 9_000L), null, null),
      bootCount = 12,
      wallClockMs = 1_700_000_000_000L,
    )

  @Test
  fun restoreOrReset_mateixBootCount_restauraTalQual() {
    val result = saved.restoreOrReset(bootCount = 12, savedBootCount = 12)

    assertFalse(result.resetAfterReboot)
    assertEquals(saved, result.snapshot)
    assertEquals(3_000L, result.snapshot.toTournament().fields[0].accumulatedMs)
    assertTrue(result.snapshot.toTournament().countdownRoundActive)
  }

  @Test
  fun restoreOrReset_bootCountDiferent_reiniciaEstat() {
    val result = saved.restoreOrReset(bootCount = 13, savedBootCount = 12)

    assertTrue(result.resetAfterReboot)
    assertEquals(13, result.snapshot.bootCount)
    val tournament = result.snapshot.toTournament()
    // Es conserva el nombre de camps (configuració); els temps i comptes enrere, no.
    assertEquals(3, tournament.fieldCount)
    assertTrue(tournament.fields.all { it == FieldTimer() })
    assertFalse(tournament.countdownRoundActive)
  }

  @Test
  fun empty_esUnaJornadaAZero() {
    val snapshot = TimersSnapshot.empty(bootCount = 7, wallClockMs = 42L, fieldCount = 4)

    assertEquals(7, snapshot.bootCount)
    assertEquals(42L, snapshot.wallClockMs)
    assertEquals(4, snapshot.fields.size)
    assertTrue(snapshot.fields.all { it == FieldTimer() })
    assertTrue(snapshot.countdowns.all { it == null })
  }

  @Test
  fun fromTournament_conservaMarquesDeTemps() {
    val tournament =
      Tournament(
        fields = listOf(FieldTimer(accumulatedMs = 1_500L), FieldTimer(runningSince = 800L)),
        countdowns = listOf(null, Countdown(endsAt = 5_000L)),
      )

    val snapshot = TimersSnapshot.fromTournament(tournament, bootCount = 3, wallClockMs = 99L)

    assertEquals(tournament, snapshot.toTournament())
    assertEquals(3, snapshot.bootCount)
    assertEquals(99L, snapshot.wallClockMs)
  }
}
