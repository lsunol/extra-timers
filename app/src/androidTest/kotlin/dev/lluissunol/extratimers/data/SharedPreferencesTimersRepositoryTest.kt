package dev.lluissunol.extratimers.data

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.lluissunol.extratimers.domain.Countdown
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.ThemeMode
import dev.lluissunol.extratimers.domain.Tournament
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * El codec es prova en JVM ([TimersCodecTest]); aquí es prova el que només existeix amb Android:
 * que `save`/`load` el fan servir i que l'estat desat sobreviu a la mort del procés.
 */
@RunWith(AndroidJUnit4::class)
class SharedPreferencesTimersRepositoryTest {

  private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

  private fun repository(bootCount: Int = 5) =
    SharedPreferencesTimersRepository(
      context = context,
      bootCountProvider = { bootCount },
      wallClock = { 42L },
    )

  @Before
  fun netejaEstatDesat() {
    // Mateix nom de preferències que el repositori (`PREFERENCES_NAME`, privat a propòsit).
    context.getSharedPreferences("extra_timers_state", Context.MODE_PRIVATE).edit().clear().commit()
  }

  @Test
  fun saveILoad_restorenElsTempsIElsComptesEnrere() {
    val tournament =
      Tournament(
        fields = listOf(FieldTimer(accumulatedMs = 90_000L), FieldTimer(accumulatedMs = 500L, runningSince = 1_000L)),
        countdowns = listOf(null, Countdown(endsAt = 60_000L)),
      )

    repository().save(tournament)
    val loaded = repository().load()

    assertFalse(loaded.resetAfterReboot)
    assertEquals(tournament, loaded.snapshot.toTournament())
    assertEquals(42L, loaded.snapshot.wallClockMs)
  }

  @Test
  fun load_ambUnAltreBootCount_reiniciaPeroConservaElsCamps() {
    repository(bootCount = 5)
      .save(
        Tournament(
          fields = List(4) { FieldTimer(accumulatedMs = 1_000L) },
          countdowns = List(4) { null },
        )
      )

    val loaded = repository(bootCount = 6).load()

    assertTrue(loaded.resetAfterReboot)
    assertEquals(4, loaded.snapshot.toTournament().fieldCount)
    assertTrue(loaded.snapshot.toTournament().fields.all { it == FieldTimer() })
  }

  /** El tema viu a la mateixa `SharedPreferences` però en una clau pròpia: es llegeix al moment. */
  @Test
  fun saveThemeModeILoadThemeMode_sonPersistents() {
    // Sense res desat: mana el sistema.
    assertEquals(ThemeMode.SISTEMA, repository().loadThemeMode())

    repository().saveThemeMode(ThemeMode.FOSC)

    // Una instància nova (com un procés nou) el torna a llegir.
    assertEquals(ThemeMode.FOSC, repository().loadThemeMode())
  }

  /** El reinici del dispositiu posa els temps a zero però no toca el tema (és configuració). */
  @Test
  fun elTemaSobrevii_alReiniciDelDispositiu() {
    repository(bootCount = 5)
      .save(Tournament(fields = List(3) { FieldTimer(accumulatedMs = 1_000L) }, countdowns = List(3) { null }))
    repository().saveThemeMode(ThemeMode.CLAR)

    val loaded = repository(bootCount = 6).load()

    assertTrue(loaded.resetAfterReboot)
    assertEquals(ThemeMode.CLAR, repository(bootCount = 6).loadThemeMode())
  }

  @Test
  fun load_ambUnEstatCorrupte_esUnaJornadaAZero() {
    context
      .getSharedPreferences("extra_timers_state", Context.MODE_PRIVATE)
      .edit()
      .putString("state", "això no és cap estat")
      .commit()

    val loaded = repository().load()

    assertFalse(loaded.resetAfterReboot)
    assertEquals(Tournament.DEFAULT_FIELD_COUNT, loaded.snapshot.toTournament().fieldCount)
    assertTrue(loaded.snapshot.toTournament().fields.all { it == FieldTimer() })
  }
}
