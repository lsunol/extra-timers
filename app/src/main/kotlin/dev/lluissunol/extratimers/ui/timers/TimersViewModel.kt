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
  /**
   * Camp sobre el qual actua l'hero (0-based), o `null` si no n'hi ha cap triat (D-10, D-15).
   *
   * Segons l'estat vol dir una cosa o una altra: amb un cronòmetre pendent és el camp **on es
   * desarà** (D-11); amb els camps treballats és el camp del cronòmetre seleccionat (D-12).
   */
  val selectedField: Int? = null,
  /** Cert si l'estat s'ha posat a zero perquè el dispositiu s'ha reiniciat. */
  val resetAfterReboot: Boolean = false,
  /** Tema triat a la configuració (Sistema / Clar / Fosc). */
  val themeMode: ThemeMode = ThemeMode.DEFAULT,
) {
  /** Nombre de camps del torneig (D-02). */
  val fieldCount: Int
    get() = tournament.fieldCount

  /** Cronòmetre pendent, si encara no s'ha assignat a cap camp (D-10). */
  val pending: FieldTimer?
    get() = tournament.pending

  /** Camp seleccionat, ja acotat al rang vàlid. */
  val currentField: FieldTimer?
    get() = selectedField?.let { tournament.fields.getOrNull(it) }

  /**
   * Cronòmetre que es mostra a l'hero: el pendent si n'hi ha (encara que ja tingui camp triat) o
   * el del camp seleccionat. `null` vol dir que no hi ha res a cronometrar i s'ofereix crear-ne un.
   */
  val heroTimer: FieldTimer?
    get() = pending ?: currentField

  /** Cert si l'hero mostra un cronòmetre que corre (cal el ticker). */
  val heroRunning: Boolean
    get() = heroTimer?.isRunning == true

  /** Cert si algun cronòmetre de la jornada corre (cal el ticker a la pantalla). */
  val anyRunning: Boolean
    get() = tournament.fields.any { it.isRunning } || heroRunning

  /** Cert si el botó principal ha de començar a comptar (crono nou o camp aturat). */
  val heroCanStart: Boolean
    get() = tournament.pending?.let { !it.isRunning }
      ?: (currentField?.let { it.hasTimer && !it.isRunning } == true)

  /** Cert si el botó principal ha d'aturar (o desar el pendent) en lloc de començar. */
  val canStopHero: Boolean
    get() = tournament.pending?.let { it.isRunning && selectedField != null }
      ?: (currentField?.isRunning == true)

  /** Cert si les fletxes tenen algun camp lliure on anar (D-11, D-13). */
  val hasFreeField: Boolean
    get() = tournament.freeFields.isNotEmpty()

  /** Cert si es pot crear un cronòmetre: cap de pendent i algun camp lliure on assignar-lo (D-10). */
  val canCreate: Boolean
    get() = pending == null && hasFreeField

  /** Cert si hi ha un cronòmetre desat seleccionat que es pot moure amb les fletxes (D-13). */
  val canMoveTimer: Boolean
    get() = pending == null && currentField?.hasTimer == true && hasFreeField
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

  private val restoredTournament = restored.snapshot.toTournament()

  private val _uiState =
    MutableStateFlow(
      TimersUiState(
        tournament = restoredTournament,
        selectedField = restoredTournament.initialSelection(),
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

  /**
   * Crea un cronòmetre nou, ja en marxa i sense camp assignat (D-10).
   *
   * No fa res si no queda cap camp lliure: un cronòmetre que no es pot assignar deixaria
   * l'organitzador encallat (ni «Atura», ni fletxes, ni «Final de jornada»).
   */
  fun createTimer() {
    mutate { state, _ ->
      if (!state.canCreate) return@mutate state
      state.copy(tournament = state.tournament.createPending(), selectedField = null)
    }
  }

  /**
   * Selecciona un camp de la llista (D-12). Amb un cronòmetre pendent no fa res: mentre no s'ha
   * desat, els camps ocupats no es poden triar (D-11).
   */
  fun selectField(index: Int) {
    mutate { state, _ ->
      val tournament = state.tournament
      if (tournament.hasPending) return@mutate state
      val field = tournament.fields.getOrNull(index)
      if (field?.hasTimer != true) return@mutate state
      state.copy(selectedField = index)
    }
  }

  /**
   * Fletxa cap endavant: tria el proper camp lliure per al cronòmetre pendent (D-11) o mou el
   * cronòmetre del camp seleccionat al proper camp lliure (D-13).
   */
  fun nextField() = shiftField(step = 1)

  /** Com [nextField], cap enrere. */
  fun previousField() = shiftField(step = -1)

  /**
   * Botó principal de l'hero.
   *
   * - Amb cronòmetre pendent aturat: el fa comptar (D-10: no arrenca sol en crear-lo).
   * - Amb cronòmetre pendent en marxa: desa el seu temps al camp triat (D-11).
   * - Amb un camp seleccionat: l'atura o el reprèn (D-12).
   */
  fun stopOrResume() {
    mutate { state, now ->
      val tournament = state.tournament
      val pending = tournament.pending
      if (pending != null && !pending.isRunning) {
        state.copy(tournament = tournament.startPending(now))
      } else if (pending != null) {
        val target = state.selectedField ?: return@mutate state
        val committed = tournament.commitPending(target, now)
        if (committed == tournament) state
        else state.copy(tournament = committed, selectedField = target)
      } else {
        val index = state.selectedField ?: return@mutate state
        if (tournament.fields.getOrNull(index)?.hasTimer != true) return@mutate state
        state.copy(tournament = tournament.toggleField(index, now))
      }
    }
  }

  /** Final de jornada (D-04, D-08): atura els cronòmetres i engega els comptes enrere (D-14). */
  fun endDay() {
    mutate { state, now -> state.copy(tournament = state.tournament.endDay(now)) }
  }

  /** Atura la ronda de compte enrere conservant els temps acumulats. */
  fun stopCountdown() {
    mutate { state, _ -> state.copy(tournament = state.tournament.stopCountdown()) }
  }

  /** Posa la jornada a zero (D-02), també el cronòmetre pendent. */
  fun resetDay() {
    mutate { state, _ -> state.copy(tournament = state.tournament.resetDay(), selectedField = null) }
  }

  /** Ajusta el nombre de camps (1..99) conservant els existents (D-02). */
  fun setFieldCount(count: Int) {
    mutate { state, _ ->
      val tournament =
        state.tournament.withFieldCount(
          count.coerceIn(Tournament.MIN_FIELD_COUNT, Tournament.MAX_FIELD_COUNT)
        )
      val selected = state.selectedField?.takeIf { it in 0 until tournament.fieldCount }
      if (tournament == state.tournament && selected == state.selectedField) state
      else state.copy(tournament = tournament, selectedField = selected)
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
   * Mou la tria de camp en el sentit [step] (D-11, D-13).
   *
   * Amb un cronòmetre pendent només canvia el camp on es desarà. Amb un cronòmetre ja desat, el
   * trasllada sencer (i el desa tot seguit): així es corregeix el número de camp equivocat.
   */
  private fun shiftField(step: Int) {
    mutate { state, _ ->
      val tournament = state.tournament
      if (tournament.hasPending) {
        val target = tournament.nextFreeField(from = state.selectedField, step = step)
          ?: return@mutate state
        if (target == state.selectedField) state else state.copy(selectedField = target)
      } else {
        val from = state.selectedField ?: return@mutate state
        if (tournament.fields.getOrNull(from)?.hasTimer != true) return@mutate state
        val target = tournament.nextFreeField(from = from, step = step) ?: return@mutate state
        val moved = tournament.moveTimer(from, to = target)
        if (moved == tournament) state else state.copy(tournament = moved, selectedField = target)
      }
    }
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

/**
 * Camp que es mostra en obrir l'app (D-15).
 *
 * Amb un cronòmetre pendent no se'n tria cap: s'ha de veure «Camp no seleccionat». Si no, es tria
 * el primer camp amb cronòmetre (el primer de la llista); una jornada a zero no en tria cap i es
 * mostra la icona de crear (D-10).
 */
private fun Tournament.initialSelection(): Int? {
  if (hasPending) return null
  return fields.indexOfFirst { it.hasTimer }.takeIf { it >= 0 }
}

/** Rellotge de producció: monotònic, compta el son profund i no el mou l'usuari. */
private object ElapsedRealtimeClock : Clock {
  override fun now(): Long = SystemClock.elapsedRealtime()
}
