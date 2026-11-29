package dev.lluissunol.extratimers.ui.timers

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.lluissunol.extratimers.data.SharedPreferencesTimersRepository
import dev.lluissunol.extratimers.data.TimersRepository
import dev.lluissunol.extratimers.domain.Clock
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.ThemeMode
import dev.lluissunol.extratimers.domain.Tournament
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Estat que consumeix la pantalla principal. */
data class TimersUiState(
  val tournament: Tournament = Tournament(),
  /** Camp seleccionat (0-based). */
  val selectedField: Int = 0,
  /** Cert si l'estat s'ha posat a zero perquè el dispositiu s'ha reiniciat. */
  val resetAfterReboot: Boolean = false,
  /** Tema triat a la configuració (Sistema / Clar / Fosc). */
  val themeMode: ThemeMode = ThemeMode.DEFAULT,
) {
  /** Nombre de camps del torneig (D-02). */
  val fieldCount: Int
    get() = tournament.fieldCount

  /** Camp seleccionat, ja acotat al rang vàlid. */
  val currentField: FieldTimer
    get() = tournament.fields[selectedField.coerceIn(0, tournament.fieldCount - 1)]
}

/**
 * Estat de la jornada i accions de l'organitzador.
 *
 * El ViewModel no fa cap ticker: només aplica transicions pures amb el [Clock] i desa el resultat.
 * El temps que es pinta el calcula la UI a partir de `Clock.now()` (un sol ticker per pantalla).
 */
class TimersViewModel(
  private val repository: TimersRepository,
  private val clock: Clock,
) : ViewModel() {

  private val restored = repository.load()

  private val _uiState =
    MutableStateFlow(
      TimersUiState(
        tournament = restored.snapshot.toTournament(),
        selectedField = 0,
        resetAfterReboot = restored.resetAfterReboot,
        themeMode = repository.loadThemeMode(),
      )
    )

  val uiState: StateFlow<TimersUiState> = _uiState.asStateFlow()

  init {
    // El reinici per `BOOT_COUNT` s'ha de desar: si no, cada arrencada tornaria a desar l'estat amb
    // el `BOOT_COUNT` vell i el reinici es repetiria (i el snackbar tornaria a sortir) sense fi.
    if (restored.resetAfterReboot) repository.save(_uiState.value.tournament)
  }

  /** Selecciona el camp [index] (0-based); fora de rang s'acota. */
  fun selectField(index: Int) {
    mutate { state, _ -> state.copy(selectedField = index.coerceIn(0, state.tournament.fieldCount - 1)) }
  }

  /** Passa al camp següent, ciclant. */
  fun nextField() {
    mutate { state, _ -> state.copy(selectedField = (state.selectedField + 1) % state.tournament.fieldCount) }
  }

  /** Passa al camp anterior, ciclant. */
  fun previousField() {
    mutate { state, _ ->
      val count = state.tournament.fieldCount
      state.copy(selectedField = (state.selectedField - 1 + count) % count)
    }
  }

  /** Engega o atura el cronòmetre del camp seleccionat. */
  fun toggleCurrent() {
    mutate { state, now ->
      state.copy(tournament = state.tournament.toggleField(state.selectedField, now))
    }
  }

  /** Engega el cronòmetre del camp seleccionat (idempotent). */
  fun startCurrent() {
    mutate { state, now -> state.copy(tournament = state.tournament.startField(state.selectedField, now)) }
  }

  /** Atura el cronòmetre del camp seleccionat (idempotent). */
  fun stopCurrent() {
    mutate { state, now -> state.copy(tournament = state.tournament.stopField(state.selectedField, now)) }
  }

  /** Final de jornada (D-04, D-08): atura els cronòmetres i engega els comptes enrere. */
  fun endDay() {
    mutate { state, now -> state.copy(tournament = state.tournament.endDay(now)) }
  }

  /** Atura la ronda de compte enrere conservant els temps acumulats. */
  fun stopCountdown() {
    mutate { state, _ -> state.copy(tournament = state.tournament.stopCountdown()) }
  }

  /** Posa la jornada a zero (D-02). */
  fun resetDay() {
    mutate { state, _ -> state.copy(tournament = state.tournament.resetDay(), selectedField = 0) }
  }

  /** Ajusta el nombre de camps (1..99) conservant els existents (D-02). */
  fun setFieldCount(count: Int) {
    mutate { state, _ ->
      val tournament = state.tournament.withFieldCount(count.coerceIn(Tournament.MIN_FIELD_COUNT, Tournament.MAX_FIELD_COUNT))
      state.copy(
        tournament = tournament,
        selectedField = state.selectedField.coerceIn(0, tournament.fieldCount - 1),
      )
    }
  }

  /**
   * Canvia el tema (Sistema / Clar / Fosc) i el desa a les preferències.
   *
   * No passa per [mutate] a propòsit: una preferència no forma part de la jornada, així que no es
   * torna a desar l'estat dels temps.
   */
  fun setThemeMode(mode: ThemeMode) {
    val current = _uiState.value
    if (current.themeMode == mode) return
    _uiState.value = current.copy(themeMode = mode)
    repository.saveThemeMode(mode)
  }

  /** Amaga l'avís de reinici del dispositiu un cop mostrat. */
  fun acknowledgeRebootReset() {
    mutate { state, _ -> state.copy(resetAfterReboot = false) }
  }

  /**
   * Aplica una transició pura amb l'instant actual i desa si l'estat ha canviat.
   * La selecció del camp no afecta la lògica de temps, però es desa igualment (és barat).
   */
  private fun mutate(transform: (TimersUiState, Long) -> TimersUiState) {
    val current = _uiState.value
    val next = transform(current, clock.now())
    if (next == current) return
    _uiState.value = next
    if (next.tournament != current.tournament) repository.save(next.tournament)
  }

  companion object {
    /** Factory per crear el ViewModel amb el rellotge real i la persistència de l'app. */
    fun Factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
      initializer {
        TimersViewModel(
          repository = SharedPreferencesTimersRepository(context.applicationContext),
          clock = ElapsedRealtimeClock,
        )
      }
    }
  }
}

/** Rellotge de producció: monotònic, compta el son profund i no el mou l'usuari. */
private object ElapsedRealtimeClock : Clock {
  override fun now(): Long = SystemClock.elapsedRealtime()
}
