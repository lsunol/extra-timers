package dev.lluissunol.extratimers.ui.timers

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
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
      ExtraTimersTheme { CountdownContent(state = state, now = 0L, onStopCountdown = {}) }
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
      ExtraTimersTheme { CountdownContent(state = state, now = 0L, onStopCountdown = {}) }
    }

    composeTestRule.onNodeWithContentDescription("Camp 1, queden 01:12").assertExists()
    composeTestRule.onNodeWithContentDescription("Camp 2, acabat").assertExists()
    composeTestRule.onNodeWithContentDescription("Camp 3, queden 10:00").assertExists()
  }

  /**
   * Regressió (revisió MVP): amb 12 camps, quan el primer acaba i baixa al final, la llista no ha de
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
      ExtraTimersTheme { CountdownContent(state = state, now = 0L, onStopCountdown = {}) }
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
}
