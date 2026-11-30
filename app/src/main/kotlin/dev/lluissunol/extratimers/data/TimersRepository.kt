package dev.lluissunol.extratimers.data

import android.content.Context
import android.provider.Settings
import dev.lluissunol.extratimers.domain.Countdown
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.ThemeMode
import dev.lluissunol.extratimers.domain.Tournament

/**
 * Instantània persistent de la jornada: les marques de temps, el `BOOT_COUNT` amb què es va
 * desar i el rellotge de paret (per poder auditar/reconstruir si cal).
 */
data class TimersSnapshot(
  val fields: List<FieldTimer> = List(Tournament.DEFAULT_FIELD_COUNT) { FieldTimer() },
  val countdowns: List<Countdown?> = List(Tournament.DEFAULT_FIELD_COUNT) { null },
  /** Cronòmetre creat sense camp assignat (D-15); `null` si no n'hi ha. */
  val pending: FieldTimer? = null,
  val bootCount: Int = NO_BOOT_COUNT,
  val wallClockMs: Long = 0L,
) {
  fun toTournament(): Tournament =
    Tournament(fields = fields, countdowns = countdowns, pending = pending)

  /**
   * Decideix si l'estat desat encara és vàlid: `elapsedRealtime` es reinicia amb el dispositiu, així
   * que si el `BOOT_COUNT` ha canviat es descarta i es torna una jornada a zero ([resetAfterReboot]).
   *
   * Lògica pura a propòsit: el contenidor ([SharedPreferences]) no hi participa.
   */
  fun restoreOrReset(bootCount: Int, savedBootCount: Int): RestoreResult =
    if (bootCount == savedBootCount) {
      RestoreResult(snapshot = this, resetAfterReboot = false)
    } else {
      // Es conserva el nombre de camps (és configuració, D-02); els temps, no.
      RestoreResult(
        snapshot = empty(bootCount = bootCount, wallClockMs = wallClockMs, fieldCount = fields.size),
        resetAfterReboot = true,
      )
    }

  companion object {
    /** Valor de `BOOT_COUNT` quan el sistema no el pot llegir. */
    const val NO_BOOT_COUNT: Int = -1

    /** Jornada a zero amb el `BOOT_COUNT` i el rellotge de paret indicats. */
    fun empty(
      bootCount: Int = NO_BOOT_COUNT,
      wallClockMs: Long = 0L,
      fieldCount: Int = Tournament.DEFAULT_FIELD_COUNT,
    ): TimersSnapshot =
      TimersSnapshot(
        fields = List(fieldCount) { FieldTimer() },
        countdowns = List(fieldCount) { null },
        bootCount = bootCount,
        wallClockMs = wallClockMs,
      )

    /** Instantània del [tournament] per desar-la ara mateix. */
    fun fromTournament(tournament: Tournament, bootCount: Int, wallClockMs: Long): TimersSnapshot =
      TimersSnapshot(
        fields = tournament.fields,
        countdowns = tournament.countdowns,
        pending = tournament.pending,
        bootCount = bootCount,
        wallClockMs = wallClockMs,
      )
  }
}

/** Resultat de carregar l'estat desat. */
data class RestoreResult(val snapshot: TimersSnapshot, val resetAfterReboot: Boolean)

/** Persistència de l'estat de la jornada i de les preferències. */
interface TimersRepository {
  /** Carrega l'estat desat, o una jornada a zero si encara no n'hi ha. */
  fun load(): RestoreResult

  /** Desa l'estat actual. Petit i poc freqüent: pot ser síncron. */
  fun save(tournament: Tournament)

  /** Tema triat, o [ThemeMode.DEFAULT] si encara no s'ha desat mai. */
  fun loadThemeMode(): ThemeMode

  /** Desa el tema triat. És independent de la jornada: el reinici de dispositiu no l'esborra. */
  fun saveThemeMode(mode: ThemeMode)
}

/**
 * Implementació amb `SharedPreferences` i JSON (`org.json`, sense dependències noves).
 *
 * [bootCountProvider] i [wallClock] són injectables per poder provar la restauració sense Android.
 */
class SharedPreferencesTimersRepository(
  context: Context,
  private val bootCountProvider: () -> Int = { readBootCount(context.applicationContext) },
  private val wallClock: () -> Long = { System.currentTimeMillis() },
) : TimersRepository {

  private val preferences =
    context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

  override fun load(): RestoreResult {
    val currentBootCount = bootCountProvider()
    val saved = readSnapshot()
    if (saved == null) {
      return RestoreResult(
        snapshot = TimersSnapshot.empty(bootCount = currentBootCount, wallClockMs = wallClock()),
        resetAfterReboot = false,
      )
    }
    return saved.restoreOrReset(bootCount = currentBootCount, savedBootCount = saved.bootCount)
  }

  override fun save(tournament: Tournament) {
    val snapshot =
      TimersSnapshot.fromTournament(
        tournament = tournament,
        bootCount = bootCountProvider(),
        wallClockMs = wallClock(),
      )
    preferences
      .edit()
      .putString(KEY_STATE, TimersCodec.encode(snapshot))
      .remove(LEGACY_KEY_STATE)
      .commit()
  }

  override fun loadThemeMode(): ThemeMode =
    ThemeMode.fromStorage(preferences.getString(KEY_THEME_MODE, null))

  override fun saveThemeMode(mode: ThemeMode) {
    if (preferences.getString(KEY_THEME_MODE, null) == mode.storageValue) return
    preferences.edit().putString(KEY_THEME_MODE, mode.storageValue).commit()
  }

  /** Estat desat, o `null` si encara no n'hi ha o si el text no és vàlid (vegeu [TimersCodec]). */
  private fun readSnapshot(): TimersSnapshot? {
    val raw = preferences.getString(KEY_STATE, null) ?: return null
    return TimersCodec.decode(raw)
  }

  private companion object {
    const val PREFERENCES_NAME = "extra_timers_state"
    // Clau nova: el format anterior (JSON) no és compatible i el codec el descartaria igualment.
    const val KEY_STATE = "state"
    const val LEGACY_KEY_STATE = "state_json"

    // Clau pròpia (no dins del codec): el tema no és jornada, així que sobreviu al reinici del
    // dispositiu que posa els temps a zero i no cal canviar la versió del format desat.
    const val KEY_THEME_MODE = "theme_mode"

    fun readBootCount(context: Context): Int =
      Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, TimersSnapshot.NO_BOOT_COUNT)
  }
}
