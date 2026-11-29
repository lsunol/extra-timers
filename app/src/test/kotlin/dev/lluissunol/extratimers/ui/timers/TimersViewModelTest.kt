package dev.lluissunol.extratimers.ui.timers

import dev.lluissunol.extratimers.data.RestoreResult
import dev.lluissunol.extratimers.data.TimersRepository
import dev.lluissunol.extratimers.data.TimersSnapshot
import dev.lluissunol.extratimers.domain.FakeClock
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.Tournament
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimersViewModelTest {
  private val clock = FakeClock()
  private val repository = FakeTimersRepository()
  private val viewModel = TimersViewModel(repository, clock)

  @Test
  fun init_restauraLEstatDesat() {
    val restored =
      TimersViewModel(
        FakeTimersRepository(
          RestoreResult(
            TimersSnapshot.empty(bootCount = 2, fieldCount = 3),
            resetAfterReboot = true,
          )
        ),
        clock,
      )

    assertEquals(3, restored.uiState.value.fieldCount)
    assertEquals(0, restored.uiState.value.selectedField)
    assertTrue(restored.uiState.value.resetAfterReboot)
  }

  /**
   * Regressió (revisió MVP): el reinici per `BOOT_COUNT` s'ha de desar de seguida. Si no, la propera
   * arrencada tornaria a veure el `BOOT_COUNT` vell i repetiria el reinici i el snackbar.
   */
  @Test
  fun init_ambReiniciDeDispositiu_desaLEstatBuit() {
    val repository =
      FakeTimersRepository(
        RestoreResult(TimersSnapshot.empty(bootCount = 2, fieldCount = 3), resetAfterReboot = true)
      )

    TimersViewModel(repository, clock)

    assertEquals(1, repository.saved.size)
    assertEquals(3, repository.saved.single().fieldCount)
    assertTrue(repository.saved.single().fields.all { it == FieldTimer() })
  }

  @Test
  fun init_senseReinici_noDesaRes() {
    val repository = FakeTimersRepository()

    TimersViewModel(repository, clock)

    assertTrue(repository.saved.isEmpty())
  }

  @Test
  fun toggleCurrent_engegaElCampSeleccionat_iDesa() {
    clock.setTo(1_000L)
    viewModel.selectField(2)

    viewModel.toggleCurrent()

    assertTrue(viewModel.uiState.value.tournament.fields[2].isRunning)
    assertEquals(Tournament.DEFAULT_FIELD_COUNT, repository.saved.last().fieldCount)
    assertTrue(repository.saved.last().fields[2].isRunning)
  }

  @Test
  fun startICurrent_iStopCurrent_sonIdempotents() {
    clock.setTo(0L)
    viewModel.startCurrent()
    clock.advanceBy(1_000L)
    viewModel.startCurrent()
    viewModel.stopCurrent()
    viewModel.stopCurrent()

    assertEquals(1_000L, viewModel.uiState.value.tournament.fields[0].accumulatedMs)
  }

  @Test
  fun navegacioDeCamps_cicla() {
    viewModel.previousField()
    assertEquals(Tournament.DEFAULT_FIELD_COUNT - 1, viewModel.uiState.value.selectedField)

    viewModel.nextField()
    assertEquals(0, viewModel.uiState.value.selectedField)
  }

  @Test
  fun selectField_foraDeRang_sAcota() {
    viewModel.selectField(99)
    assertEquals(Tournament.DEFAULT_FIELD_COUNT - 1, viewModel.uiState.value.selectedField)

    viewModel.selectField(-5)
    assertEquals(0, viewModel.uiState.value.selectedField)
  }

  @Test
  fun endDay_aturaElCronometreEnMarxa_iCreaComptesEnrere() {
    clock.setTo(0L)
    viewModel.startCurrent()
    clock.advanceBy(2_000L)

    viewModel.endDay()

    val tournament = viewModel.uiState.value.tournament
    assertFalse(tournament.fields[0].isRunning)
    assertEquals(2_000L, tournament.fields[0].accumulatedMs)
    assertTrue(tournament.countdownRoundActive)
    assertEquals(listOf(0), tournament.countdownRows(clock.now()).map { it.fieldIndex })
  }

  @Test
  fun stopCountdown_iResetDay() {
    clock.setTo(0L)
    viewModel.startCurrent()
    clock.advanceBy(1_000L)
    viewModel.endDay()

    viewModel.stopCountdown()
    assertFalse(viewModel.uiState.value.tournament.countdownRoundActive)
    assertEquals(1_000L, viewModel.uiState.value.tournament.fields[0].accumulatedMs)

    viewModel.resetDay()
    assertEquals(0L, viewModel.uiState.value.tournament.fields[0].accumulatedMs)
    assertEquals(0, viewModel.uiState.value.selectedField)
  }

  @Test
  fun setFieldCount_ajustaElsCamps_iLaSeleccio() {
    viewModel.selectField(5)

    viewModel.setFieldCount(3)

    assertEquals(3, viewModel.uiState.value.fieldCount)
    assertEquals(2, viewModel.uiState.value.selectedField)

    viewModel.setFieldCount(12)
    assertEquals(12, viewModel.uiState.value.fieldCount)
  }

  @Test
  fun acknowledgeRebootReset_amagaLAvis() {
    val restored =
      TimersViewModel(
        FakeTimersRepository(
          RestoreResult(TimersSnapshot.empty(bootCount = 2), resetAfterReboot = true)
        ),
        clock,
      )

    restored.acknowledgeRebootReset()

    assertFalse(restored.uiState.value.resetAfterReboot)
  }
}

private class FakeTimersRepository(
  private val result: RestoreResult = RestoreResult(TimersSnapshot.empty(), resetAfterReboot = false)
) : TimersRepository {
  val saved = mutableListOf<Tournament>()

  override fun load(): RestoreResult = result

  override fun save(tournament: Tournament) {
    saved += tournament
  }
}
