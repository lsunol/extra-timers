package dev.lluissunol.extratimers.ui.timers

import dev.lluissunol.extratimers.data.RestoreResult
import dev.lluissunol.extratimers.data.TimersRepository
import dev.lluissunol.extratimers.data.TimersSnapshot
import dev.lluissunol.extratimers.domain.FakeClock
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.ThemeMode
import dev.lluissunol.extratimers.domain.Tournament
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Comportament de la pantalla principal v2 (D-10…D-15). */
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
    // Jornada buida: cap camp triat, es mostra la icona de crear (D-10).
    assertNull(restored.uiState.value.selectedField)
    assertNull(restored.uiState.value.heroTimer)
    assertTrue(restored.uiState.value.resetAfterReboot)
  }

  /** En reobrir l'app amb cronòmetres desats, l'hero en mostra un: el primer de la llista. */
  @Test
  fun init_ambCronometres_selleccionaElPrimerCamp() {
    val snapshot =
      TimersSnapshot.empty(fieldCount = 4).let {
        it.copy(
          fields =
            listOf(
              FieldTimer(),
              FieldTimer(),
              FieldTimer(accumulatedMs = 5_000L),
              FieldTimer(accumulatedMs = 1_000L),
            )
        )
      }

    val restored = TimersViewModel(FakeTimersRepository(RestoreResult(snapshot, false)), clock)

    assertEquals(2, restored.uiState.value.selectedField)
  }

  /** D-15: la tria de camp no es desa; el cronòmetre sense camp sí, i es mostra com a tal. */
  @Test
  fun init_ambCronometrePendent_elMostraSenseCamp() {
    val snapshot = TimersSnapshot.empty(fieldCount = 4).copy(pending = FieldTimer(accumulatedMs = 900L))

    val restored = TimersViewModel(FakeTimersRepository(RestoreResult(snapshot, false)), clock)

    assertNull(restored.uiState.value.selectedField)
    assertEquals(900L, restored.uiState.value.pending?.accumulatedMs)
    assertEquals(900L, restored.uiState.value.heroTimer?.accumulatedMs)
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
  fun createTimer_creaElCronometreAturat_senseCamp_iElDesa() {
    clock.setTo(1_000L)

    viewModel.createTimer()

    val state = viewModel.uiState.value
    assertTrue(state.pending != null)
    assertFalse(state.heroRunning)
    assertTrue(state.heroCanStart)
    assertNull(state.selectedField)
    assertFalse(state.canStopHero)
    assertTrue(repository.saved.last().hasPending)
  }

  /** D-10: el cronòmetre nou no compta fins que l'organitzador no prem «Inicia». */
  @Test
  fun stopOrResume_ambCronometrePendentAturat_lEngega() {
    clock.setTo(1_000L)
    viewModel.createTimer()

    viewModel.stopOrResume()

    assertTrue(viewModel.uiState.value.heroRunning)
    assertEquals(0L, viewModel.uiState.value.pending?.elapsed(clock.now()))
    clock.advanceBy(2_000L)
    assertEquals(2_000L, viewModel.uiState.value.pending?.elapsed(clock.now()))
    // Engegar-lo no el desa enlloc: encara no té camp.
    assertNull(viewModel.uiState.value.selectedField)
  }

  /** Sense cap camp lliure, crear un cronòmetre deixaria l'organitzador encallat (revisió v2). */
  @Test
  fun createTimer_senseCampsLliures_noFaRes() {
    val repository =
      FakeTimersRepository(
        RestoreResult(
          TimersSnapshot.empty(fieldCount = 2).copy(
            fields = listOf(FieldTimer(accumulatedMs = 1_000L), FieldTimer(accumulatedMs = 2_000L))
          ),
          resetAfterReboot = false,
        )
      )
    val viewModel = TimersViewModel(repository, clock)

    assertFalse(viewModel.uiState.value.canCreate)
    viewModel.createTimer()

    assertNull(viewModel.uiState.value.pending)
    assertTrue(repository.saved.isEmpty())
  }

  @Test
  fun createTimer_esIdempotent() {
    clock.setTo(0L)
    viewModel.createTimer()
    viewModel.stopOrResume()
    clock.advanceBy(1_000L)
    viewModel.createTimer()

    assertEquals(1_000L, viewModel.uiState.value.pending?.elapsed(clock.now()))
    assertTrue(viewModel.uiState.value.heroRunning)
  }

  /** D-11: les fletxes només passen per camps lliures i salten els que ja tenen cronòmetre. */
  @Test
  fun fletxes_ambPendent_trienElProperCampLliure() {
    viewModel.createTimer()
    assertNull(viewModel.uiState.value.selectedField)

    viewModel.nextField()
    assertEquals(0, viewModel.uiState.value.selectedField)

    viewModel.nextField()
    assertEquals(1, viewModel.uiState.value.selectedField)

    viewModel.previousField()
    assertEquals(0, viewModel.uiState.value.selectedField)
  }

  /** En marxa i sense camp, «Atura» no ha de fer res: no hi ha on desar el temps (D-11). */
  @Test
  fun stopOrResume_ambPendentEnMarxaISenseCamp_noFaRes() {
    clock.setTo(0L)
    viewModel.createTimer()
    viewModel.stopOrResume() // Inicia
    clock.advanceBy(2_000L)

    viewModel.stopOrResume() // Atura, sense camp

    val state = viewModel.uiState.value
    assertTrue(state.pending?.isRunning == true)
    assertTrue(state.tournament.fields.all { it == FieldTimer() })
  }

  /** D-11: en aturar es desa el temps al camp triat i el cronòmetre passa a ser seu. */
  @Test
  fun stopOrResume_ambPendent_iCamp_desaElTempsAlCamp() {
    clock.setTo(0L)
    viewModel.createTimer()
    viewModel.nextField()
    viewModel.nextField()
    viewModel.nextField()
    viewModel.stopOrResume() // Inicia
    clock.advanceBy(3_000L)

    viewModel.stopOrResume() // Atura i desa

    val state = viewModel.uiState.value
    assertNull(state.pending)
    assertEquals(2, state.selectedField)
    assertEquals(3_000L, state.tournament.fields[2].accumulatedMs)
    assertFalse(state.tournament.fields[2].isRunning)
    assertFalse(repository.saved.last().hasPending)
    assertEquals(3_000L, repository.saved.last().fields[2].accumulatedMs)
  }

  /** D-12: la fila de la llista selecciona el camp, i el botó passa a «Reprèn»/«Atura». */
  @Test
  fun selectField_deLaLlista_triaElCampAmbCronometre() {
    startAndCommitTo(index = 1, ms = 2_000L)
    startAndCommitTo(index = 3, ms = 1_000L)
    assertEquals(3, viewModel.uiState.value.selectedField)

    viewModel.selectField(1)

    assertEquals(1, viewModel.uiState.value.selectedField)
    assertEquals(2_000L, viewModel.uiState.value.heroTimer?.accumulatedMs)
  }

  @Test
  fun selectField_ignoraCampsSenseCronometre_iAmbPendent() {
    viewModel.selectField(3)
    assertNull(viewModel.uiState.value.selectedField)

    startAndCommitTo(index = 0, ms = 1_000L)
    viewModel.createTimer()
    viewModel.selectField(0)

    assertNull(viewModel.uiState.value.selectedField)
  }

  @Test
  fun stopOrResume_ambCampAturat_elRepren_iLAtura() {
    startAndCommitTo(index = 0, ms = 1_000L)
    assertFalse(viewModel.uiState.value.tournament.fields[0].isRunning)

    clock.advanceBy(5_000L)
    viewModel.stopOrResume()
    assertTrue(viewModel.uiState.value.tournament.fields[0].isRunning)

    clock.advanceBy(2_000L)
    viewModel.stopOrResume()
    assertFalse(viewModel.uiState.value.tournament.fields[0].isRunning)
    assertEquals(3_000L, viewModel.uiState.value.tournament.fields[0].accumulatedMs)
  }

  /** D-13: amb un cronòmetre desat, les fletxes el mouen de camp (i ho desen de seguida). */
  @Test
  fun fletxes_ambCampSeleccionat_mouElCronometre_iElDesa() {
    startAndCommitTo(index = 1, ms = 4_000L)

    viewModel.nextField()

    val state = viewModel.uiState.value
    assertEquals(2, state.selectedField)
    assertEquals(FieldTimer(), state.tournament.fields[1])
    assertEquals(4_000L, state.tournament.fields[2].accumulatedMs)
    assertEquals(4_000L, repository.saved.last().fields[2].accumulatedMs)
  }

  @Test
  fun fletxes_saltenElsCampsOcupats() {
    startAndCommitTo(index = 0, ms = 1_000L)
    startAndCommitTo(index = 1, ms = 1_000L)
    viewModel.selectField(0)

    viewModel.nextField()

    // El 1 està ocupat: el cronòmetre del 0 passa directament al 2.
    assertEquals(2, viewModel.uiState.value.selectedField)
    assertEquals(0L, viewModel.uiState.value.tournament.fields[0].accumulatedMs)
    assertEquals(1_000L, viewModel.uiState.value.tournament.fields[1].accumulatedMs)
    assertEquals(1_000L, viewModel.uiState.value.tournament.fields[2].accumulatedMs)
  }

  @Test
  fun fletxes_senseCampLliure_noEsMouen() {
    val repository =
      FakeTimersRepository(
        RestoreResult(
          TimersSnapshot.empty(fieldCount = 2).copy(
            fields = listOf(FieldTimer(accumulatedMs = 1_000L), FieldTimer(accumulatedMs = 2_000L))
          ),
          resetAfterReboot = false,
        )
      )
    val viewModel = TimersViewModel(repository, clock)

    viewModel.nextField()

    assertEquals(0, viewModel.uiState.value.selectedField)
    assertEquals(1_000L, viewModel.uiState.value.tournament.fields[0].accumulatedMs)
  }

  /** D-14: no es pot tancar la jornada amb un cronòmetre sense camp. */
  @Test
  fun endDay_ambCronometrePendent_noFaRes() {
    clock.setTo(0L)
    viewModel.createTimer()
    viewModel.stopOrResume() // Inicia
    clock.advanceBy(2_000L)

    viewModel.endDay()

    assertFalse(viewModel.uiState.value.tournament.countdownRoundActive)
    assertEquals(2_000L, viewModel.uiState.value.pending?.elapsed(clock.now()))
  }

  @Test
  fun endDay_aturaElCronometreEnMarxa_iCreaComptesEnrere() {
    clock.setTo(0L)
    viewModel.createTimer()
    viewModel.nextField()
    viewModel.stopOrResume() // Inicia
    clock.advanceBy(2_000L)
    viewModel.stopOrResume() // Atura i desa al camp 0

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
    startAndCommitTo(index = 0, ms = 1_000L)
    viewModel.endDay()

    viewModel.stopCountdown()
    assertFalse(viewModel.uiState.value.tournament.countdownRoundActive)
    assertEquals(1_000L, viewModel.uiState.value.tournament.fields[0].accumulatedMs)

    viewModel.resetDay()
    assertEquals(0L, viewModel.uiState.value.tournament.fields[0].accumulatedMs)
    assertNull(viewModel.uiState.value.selectedField)
  }

  @Test
  fun resetDay_esborraElCronometrePendent_iLaSeleccio() {
    viewModel.createTimer()
    viewModel.nextField()

    viewModel.resetDay()

    val state = viewModel.uiState.value
    assertNull(state.pending)
    assertNull(state.selectedField)
    assertNull(state.heroTimer)
  }

  @Test
  fun setFieldCount_ajustaElsCamps_iLaSeleccio() {
    startAndCommitTo(index = 5, ms = 1_000L)

    viewModel.setFieldCount(3)

    assertEquals(3, viewModel.uiState.value.fieldCount)
    assertNull(viewModel.uiState.value.selectedField)

    viewModel.setFieldCount(12)
    assertEquals(12, viewModel.uiState.value.fieldCount)
  }

  @Test
  fun setFieldCount_noTocaLaSeleccioSiElCampExisteix() {
    startAndCommitTo(index = 1, ms = 1_000L)

    viewModel.setFieldCount(3)

    assertEquals(1, viewModel.uiState.value.selectedField)
  }

  @Test
  fun senseTemaDesat_elTemaEsSistema() {
    assertEquals(ThemeMode.SISTEMA, viewModel.uiState.value.themeMode)
  }

  @Test
  fun init_restauraElTemaDesat() {
    val restored = TimersViewModel(FakeTimersRepository(storedThemeMode = ThemeMode.FOSC), clock)

    assertEquals(ThemeMode.FOSC, restored.uiState.value.themeMode)
  }

  /** Canviar el tema el desa (sobreviu a la mort del procés) sense tocar la jornada. */
  @Test
  fun setThemeMode_desaElTema_iNoTocaLaJornada() {
    val repository = FakeTimersRepository()
    val viewModel = TimersViewModel(repository, clock)

    viewModel.setThemeMode(ThemeMode.CLAR)

    assertEquals(ThemeMode.CLAR, viewModel.uiState.value.themeMode)
    assertEquals(listOf(ThemeMode.CLAR), repository.savedThemeModes)
    assertTrue(repository.saved.isEmpty())

    // Mateix tema dues vegades: no es reescriu res.
    viewModel.setThemeMode(ThemeMode.CLAR)
    assertEquals(listOf(ThemeMode.CLAR), repository.savedThemeModes)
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

  /**
   * Crea un cronòmetre, el desa al camp [index] (que ha d'estar lliure) amb [ms] de temps i el
   * deixa seleccionat. Les fletxes salten els camps ocupats, així que es prem fins a arribar-hi.
   */
  private fun startAndCommitTo(index: Int, ms: Long) {
    viewModel.createTimer()
    var guard = 0
    while (viewModel.uiState.value.selectedField != index && guard++ < 200) viewModel.nextField()
    assertEquals(index, viewModel.uiState.value.selectedField)
    viewModel.stopOrResume() // Inicia
    clock.advanceBy(ms)
    viewModel.stopOrResume() // Atura i desa
    assertEquals(index, viewModel.uiState.value.selectedField)
  }
}

private class FakeTimersRepository(
  private val result: RestoreResult = RestoreResult(TimersSnapshot.empty(), resetAfterReboot = false),
  private var storedThemeMode: ThemeMode = ThemeMode.DEFAULT,
) : TimersRepository {
  val saved = mutableListOf<Tournament>()
  val savedThemeModes = mutableListOf<ThemeMode>()

  override fun load(): RestoreResult = result

  override fun save(tournament: Tournament) {
    saved += tournament
  }

  override fun loadThemeMode(): ThemeMode = storedThemeMode

  override fun saveThemeMode(mode: ThemeMode) {
    storedThemeMode = mode
    savedThemeModes += mode
  }
}
