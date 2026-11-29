package dev.lluissunol.extratimers.ui.timers

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.Tournament
import dev.lluissunol.extratimers.ui.theme.ExtraTimersTheme
import org.junit.Rule
import org.junit.Test

/**
 * Tests de la pantalla principal amb [MainContent] (la versió sense ticker): l'instant és fix, així
 * que els temps són deterministes i no depenen del rellotge de l'emulador.
 */
class MainScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  @Test
  fun mostraElCampActualIElTempsAcumulat() {
    mostraPantalla(listOf(FieldTimer(accumulatedMs = 30_000L), FieldTimer()))

    // El comptador és l'únic accés a l'ajust de camps: la seva semàntica diu què fa (M5).
    composeTestRule
      .onNodeWithContentDescription("Camps amb temps: 1 de 2. Toca per canviar el nombre de camps")
      .assertExists()
    composeTestRule.onNodeWithText("Aturat").assertExists()
    // El camp 1 i el seu temps surten a l'hero i a la fila compacta de la llista.
    composeTestRule.onAllNodesWithText("Camp 1").assertCountEquals(2)
    composeTestRule.onAllNodesWithText("00:30").assertCountEquals(2)
    composeTestRule.onNodeWithText("Inicia").assertExists()
  }

  @Test
  fun finalDeJornada_deshabilitatSenseTemps() {
    mostraPantalla(listOf(FieldTimer(), FieldTimer()))

    composeTestRule.onNodeWithText("Final de jornada").assertIsNotEnabled()
  }

  /**
   * Regressió (QA M1): en una finestra més ampla que alta (horitzontal, ~310 dp d'alçada com
   * al Pixel 6 girat) l'hero ha de ser compacte
   * i el peu «Final de jornada» i el botó principal han de quedar visibles sense scroll de pàgina.
   * Amb 12 camps la llista té el seu propi scroll.
   */
  @Test
  fun enHoritzontalElBotoIElPeuSonVisibles() {
    mostraPantalla(
      fields = List(12) { FieldTimer(accumulatedMs = 1_000L) },
      size = 380.dp to 310.dp,
    )

    composeTestRule.onNodeWithText("Inicia").assertIsDisplayed()
    composeTestRule.onNodeWithText("Final de jornada").assertIsDisplayed()
  }

  /**
   * Regressió (revisió MVP): en vertical, amb pantalla baixa (600 dp) i font gran (1.3), el peu
   * «Final de jornada» ha de seguir visible (és l'acció principal) i la llista ha de conservar
   * almenys una fila: el que s'encongeix és la llista, no el peu.
   */
  @Test
  fun enVerticalBaix_ambFontGran_elPeuIUnaFilaSonVisibles() {
    mostraPantalla(fields = List(12) { FieldTimer(accumulatedMs = 1_000L) }, size = 393.dp to 600.dp, fontScale = 1.3f)

    composeTestRule.onNodeWithText("Final de jornada").assertIsDisplayed()
    composeTestRule.onNodeWithText("Inicia").assertIsDisplayed()
    // La primera fila de la llista compacta (56 dp) hi cap: camp 1 apareix a l'hero i a la llista.
    composeTestRule.onAllNodesWithText("Camp 1").assertCountEquals(2)
  }

  private fun mostraPantalla(
    fields: List<FieldTimer>,
    size: Pair<Dp, Dp>? = null,
    fontScale: Float = 1f,
  ) {
    composeTestRule.setContent {
      ExtraTimersTheme {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
          if (size == null) {
            screen(fields)
          } else {
            Box(Modifier.size(size.first, size.second)) { screen(fields) }
          }
        }
      }
    }
  }

  @Composable
  private fun screen(fields: List<FieldTimer>) {
    MainContent(
      state =
        TimersUiState(
          tournament = Tournament(fields = fields, countdowns = List(fields.size) { null })
        ),
      now = 0L,
      onSelectField = {},
      onPreviousField = {},
      onNextField = {},
      onToggleCurrent = {},
      onEndDay = {},
      onResetDay = {},
      onFieldCountChange = {},
    )
  }
}
