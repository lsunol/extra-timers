package dev.lluissunol.extratimers.ui.timers

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import dev.lluissunol.extratimers.domain.Countdown
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.Tournament
import dev.lluissunol.extratimers.ui.theme.ExtraTimersTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Tests de la pantalla de compte enrere amb [CountdownContent] (instant fix, sense ticker). */
class CountdownScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun ordenaElsCampsPelQueAcabaAbans() {
    // El camp 2 acaba abans (20 min) que el camp 1 (30 min): ha d'anar primer a la llista (D-04).
    val state =
      TimersUiState(
        tournament =
          Tournament(
            fields = List(2) { FieldTimer(accumulatedMs = 1_000L) },
            countdowns = listOf(Countdown(endsAt = 1_800_000L), Countdown(endsAt = 1_200_000L)),
          )
      )

    composeTestRule.setContent {
      ExtraTimersTheme { CountdownContent(state = state, now = 0L, onStopCountdown = {}, onNewDay = {}) }
    }

    val primer = composeTestRule.onNodeWithText("20:00").assertIsDisplayed().getBoundsInRoot()
    val segon = composeTestRule.onNodeWithText("30:00").assertIsDisplayed().getBoundsInRoot()
    assertTrue("El camp que acaba abans ha d'anar a dalt", primer.top < segon.top)
  }

  /** Lectura amb context (M5): el número sol i el temps sol no diuen a què es refereixen. */
  @Test
  fun lesFilesEsLlegeixenAmbContext() {
    val state =
      TimersUiState(
        tournament =
          Tournament(
            fields = List(3) { FieldTimer(accumulatedMs = 1_000L) },
            countdowns =
              listOf(
                Countdown(endsAt = 72_000L), // Camp 1: queden 01:12
                Countdown(endsAt = 0L), // Camp 2: acabat
                Countdown(endsAt = 600_000L),
              ),
          )
      )

    composeTestRule.setContent {
      ExtraTimersTheme { CountdownContent(state = state, now = 0L, onStopCountdown = {}, onNewDay = {}) }
    }

    composeTestRule.onNodeWithContentDescription("Camp 1, queden 01:12").assertExists()
    composeTestRule.onNodeWithContentDescription("Camp 2, acabat").assertExists()
    composeTestRule.onNodeWithContentDescription("Camp 3, queden 10:00").assertExists()
  }

  /** Mentre el compte enrere corre, l'única acció del peu és aturar-lo. */
  @Test
  fun mentreCorreElPeuAturaElCompteEnrere() {
    composeTestRule.setContent {
      ExtraTimersTheme {
        CountdownContent(state = jornadaEnMarxa(), now = 0L, onStopCountdown = {}, onNewDay = {})
      }
    }

    composeTestRule.onNodeWithText("Atura compte enrere").assertIsDisplayed()
    composeTestRule.onNodeWithText("Nova jornada").assertDoesNotExist()
  }

  /**
   * D-17: «Eliminar tots els cronos» permet sortir de la ronda sense esperar que s'acabi. Demana
   * confirmació i, en acceptar, deixa la jornada a zero (tornant a la pantalla principal).
   */
  @Test
  fun eliminarTotsElsCronos_demanaConfirmacio_iDeixaLaJornadaAZero() {
    var state by mutableStateOf(jornadaEnMarxa())
    composeTestRule.setContent { ExtraTimersTheme { App(state, onState = { state = it }) } }

    composeTestRule.onNodeWithText("Eliminar tots els cronos").assertIsDisplayed().performClick()
    composeTestRule.onNodeWithText("Eliminar tots els cronos?").assertExists()

    // «Cancel·la» no toca res: la ronda segueix.
    composeTestRule.onNodeWithText("Cancel·la").performClick()
    assertTrue(state.tournament.countdownRoundActive)

    composeTestRule.onNodeWithText("Eliminar tots els cronos").performClick()
    composeTestRule.onNodeWithText("Elimina").performClick()

    assertTrue(state.tournament.fields.all { it == FieldTimer() })
    assertTrue(state.tournament.countdowns.all { it == null })
    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").assertExists()
  }

  /** Quan tots els camps han acabat no hi ha dos botons per al mateix: el vermell no surt. */
  @Test
  fun ambTotsElsCampsAcabats_noSurtElBotoDEliminar() {
    var state by mutableStateOf(jornadaAcabada())
    composeTestRule.setContent { ExtraTimersTheme { App(state, onState = { state = it }) } }

    composeTestRule.onAllNodesWithText("Eliminar tots els cronos").assertCountEquals(0)
    composeTestRule.onNodeWithText("Nova jornada").assertIsDisplayed()
  }

  /**
   * Quan tots els camps han acabat, el peu passa a «Nova jornada» i deixa la jornada a zero: es
   * torna a la pantalla principal amb tots els cronòmetres a 0 i la llista buida.
   */
  @Test
  fun novaJornada_deixaTotAZero() {
    var state by mutableStateOf(jornadaAcabada())
    composeTestRule.setContent { ExtraTimersTheme { App(state, onState = { state = it }) } }

    composeTestRule.onNodeWithText("Nova jornada").assertIsDisplayed()
    composeTestRule.onNodeWithText("Atura compte enrere").assertDoesNotExist()

    composeTestRule.onNodeWithText("Nova jornada").performClick()

    // Pantalla principal en estat inicial: hero de crear (D-10) i cap fila a la llista.
    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").assertExists()
    composeTestRule.onAllNodesWithText("Camp 1").assertCountEquals(0)
    composeTestRule.onNodeWithText("Final de jornada").assertExists()
  }

  /** El gest de retorn del sistema fa la mateixa acció que el botó visible (aquí, «Nova jornada»). */
  @Test
  fun elGestDeRetornTambeDeixaTotAZero() {
    var state by mutableStateOf(jornadaAcabada())
    composeTestRule.setContent { ExtraTimersTheme { App(state, onState = { state = it }) } }

    composeTestRule.runOnUiThread { composeTestRule.activity.onBackPressedDispatcher.onBackPressed() }

    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").assertExists()
    composeTestRule.onAllNodesWithText("Camp 1").assertCountEquals(0)
  }

  /**
   * Regressió (revisió MVP): amb molts camps, quan el primer acaba i baixa al final, la llista no ha de
   * seguir la fila que s'ha mogut ni deixar els camps actius fora de vista: ha de tornar a dalt,
   * on hi ha el camp que acaba abans (D-04).
   */
  @Test
  fun amb12Camps_quanUnAcaba_laLlistaTornaAlPrimerActiu() {
    // El camp 1 acaba abans que ningú; el 12, molt més tard.
    var state by
      mutableStateOf(
        TimersUiState(
          tournament =
            Tournament(
              fields = List(12) { FieldTimer(accumulatedMs = 1_000L) },
              countdowns = List(12) { index -> Countdown(endsAt = (index + 1) * 60_000L) },
            )
        )
      )
    composeTestRule.setContent {
      ExtraTimersTheme { CountdownContent(state = state, now = 0L, onStopCountdown = {}, onNewDay = {}) }
    }

    // L'usuari ha baixat fins al final de la llista.
    composeTestRule.onNode(hasScrollAction()).performScrollToIndex(11)
    composeTestRule.onNodeWithText("12:00").assertIsDisplayed()

    // El camp 1 arriba a zero (l'estat el marca com a acabat i baixa al final de la llista).
    state =
      TimersUiState(
        tournament =
          Tournament(
            fields = List(12) { FieldTimer(accumulatedMs = 1_000L) },
            countdowns = List(12) { index -> Countdown(endsAt = if (index == 0) 0L else (index + 1) * 60_000L) },
          )
      )

    // La primera fila (el camp que acaba abans) torna a ser visible sense tocar res.
    composeTestRule.onNodeWithText("02:00").assertIsDisplayed()
    // I el camp acabat és al final (fora de vista): ha baixat, no ha desaparegut.
    composeTestRule.onNode(hasScrollAction()).performScrollToIndex(11)
    composeTestRule.onNodeWithContentDescription("Camp 1, acabat").assertExists()
  }

  /** Ronda amb dos camps que encara compten. */
  private fun jornadaEnMarxa() =
    TimersUiState(
      tournament =
        Tournament(
          fields = List(2) { FieldTimer(accumulatedMs = 60_000L) },
          countdowns = List(2) { Countdown(endsAt = 600_000L) },
        )
    )

  /** Ronda amb dos camps que ja han arribat a zero (tots acabats). */
  private fun jornadaAcabada() =
    TimersUiState(
      tournament =
        Tournament(
          fields = List(2) { FieldTimer(accumulatedMs = 60_000L) },
          countdowns = List(2) { Countdown(endsAt = 0L) },
        )
    )

  /**
   * Arrel mínima equivalent a `MainActivity` (que és privada): tria la pantalla segons l'estat i
   * aplica «Nova jornada» amb la mateixa transició pura que el ViewModel.
   */
  @Composable
  private fun App(state: TimersUiState, onState: (TimersUiState) -> Unit) {
    if (state.tournament.countdownRoundActive) {
      CountdownContent(
        state = state,
        now = 0L,
        onStopCountdown = { onState(state.copy(tournament = state.tournament.stopCountdown())) },
        onNewDay = {
          onState(state.copy(tournament = state.tournament.resetDay(), selectedField = null))
        },
      )
    } else {
      MainContent(
        state = state,
        now = 0L,
        onSelectField = { onState(state.copy(selectedField = it)) },
        onPreviousField = {},
        onNextField = {},
        onCreateTimer = {
          onState(state.copy(tournament = state.tournament.createPending(), selectedField = null))
        },
        onStopOrResume = {
          val current = state.tournament
          val index = state.selectedField
          val pending = current.pending
          onState(
            when {
              pending != null && !pending.isRunning ->
                state.copy(tournament = current.startPending(0L))
              pending != null && index != null ->
                state.copy(tournament = current.commitPending(index, 0L))
              !current.hasPending && index != null ->
                state.copy(tournament = current.toggleField(index, 0L))
              else -> state
            }
          )
        },
        onEndDay = { onState(state.copy(tournament = state.tournament.endDay(0L))) },
        onResetDay = { onState(state.copy(tournament = state.tournament.resetDay())) },
        onFieldCountChange = {
          onState(state.copy(tournament = state.tournament.withFieldCount(it)))
        },
        onThemeModeChange = { onState(state.copy(themeMode = it)) },
      )
    }
  }
}
