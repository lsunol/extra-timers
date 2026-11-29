package dev.lluissunol.extratimers.ui.timers

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.assertIsSelected
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.ThemeMode
import dev.lluissunol.extratimers.domain.Tournament
import dev.lluissunol.extratimers.ui.theme.ExtraTimersTheme
import org.junit.Rule
import org.junit.Test

/**
 * Tests de la pantalla principal amb [MainContent] (la versió sense ticker): l'instant és fix, així
 * que els temps són deterministes i no depenen del rellotge de l'emulador.
 *
 * L'estat l'hostatja el test i s'actualitza amb les mateixes transicions pures que el ViewModel, de
 * manera que es poden provar les interaccions (engegar un camp, obrir la configuració).
 */
class MainScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  /** Llista buida al principi: només l'hero del camp actual, cap fila a sota. */
  @Test
  fun laLlistaComencaBuidaICapCampNoTeTemps() {
    mostraPantalla(listOf(FieldTimer(), FieldTimer(), FieldTimer()))

    // El camp actual només surt a l'hero (una vegada) i el temps és el de l'hero.
    composeTestRule.onAllNodesWithText("Camp 1").assertCountEquals(1)
    composeTestRule.onAllNodesWithText("00:00").assertCountEquals(1)
    composeTestRule.onNodeWithText("Final de jornada").assertIsNotEnabled()
  }

  /** En prémer «Inicia», el camp apareix a la llista encara que el temps sigui 00:00. */
  @Test
  fun elCampApareixALlistaEnPremerInicia() {
    mostraPantalla(listOf(FieldTimer(), FieldTimer(), FieldTimer()))
    composeTestRule.onAllNodesWithText("Camp 1").assertCountEquals(1)

    composeTestRule.onNodeWithText("Inicia").performClick()

    // Ara el camp 1 surt a l'hero i a la llista (i el botó passa a «Atura»).
    composeTestRule.onAllNodesWithText("Camp 1").assertCountEquals(2)
    composeTestRule.onAllNodesWithText("00:00").assertCountEquals(2)
    composeTestRule.onNodeWithText("Atura").assertExists()
    // Els camps sense temporitzador no es llisten mai.
    composeTestRule.onAllNodesWithText("Camp 2").assertCountEquals(0)
  }

  /** La roda dentada de la capçalera obre la configuració (de moment, el nombre de camps). */
  @Test
  fun laRodaDentadaObreLaConfiguracio() {
    mostraPantalla(List(6) { FieldTimer() })

    composeTestRule.onNodeWithContentDescription("Configuració").performClick()

    composeTestRule.onNodeWithText("Nombre de camps").assertExists()
    composeTestRule.onNodeWithText("6 camps").assertExists()
    composeTestRule.onNodeWithText("Desa").assertExists()
  }

  /**
   * El nombre de camps es tria amb − / + (48 dp), no amb un `Slider`: el valor al mig canvia i
   * només s'aplica en confirmar amb «Desa». El − s'atura a 1 i el + a 12.
   */
  @Test
  fun laConfiguracioCanviaElNombreDeCampsAmbMenysIMes() {
    mostraPantalla(List(6) { FieldTimer() })
    composeTestRule.onNodeWithContentDescription("Configuració").performClick()

    composeTestRule.onNodeWithContentDescription("Més camps").performClick()
    composeTestRule.onNodeWithText("7 camps").assertExists()
    composeTestRule.onNodeWithContentDescription("Menys camps").performClick()
    composeTestRule.onNodeWithContentDescription("Menys camps").performClick()
    composeTestRule.onNodeWithText("5 camps").assertExists()

    // «Desa» aplica el valor: en reobrir, el diàleg arrenca dels camps ja desats.
    composeTestRule.onNodeWithText("Desa").performClick()
    composeTestRule.onAllNodesWithText("5 camps").assertCountEquals(0)
    composeTestRule.onNodeWithContentDescription("Configuració").performClick()
    composeTestRule.onNodeWithText("5 camps").assertExists()

    // «Cancel·la» no aplica res: es torna a obrir amb els 5 camps vigents.
    composeTestRule.onNodeWithContentDescription("Més camps").performClick()
    composeTestRule.onNodeWithText("6 camps").assertExists()
    composeTestRule.onNodeWithText("Cancel·la").performClick()
    composeTestRule.onNodeWithContentDescription("Configuració").performClick()
    composeTestRule.onNodeWithText("5 camps").assertExists()
  }

  /** Els botons de − / + es desactiven als extrems del rang 1..99 (límit de seguretat). */
  @Test
  fun elsBotonsDeConfiguracioEsDesactivenAlMinimIAlMaxim() {
    mostraPantalla(List(1) { FieldTimer() })
    composeTestRule.onNodeWithContentDescription("Configuració").performClick()
    composeTestRule.onNodeWithContentDescription("Menys camps").assertIsNotEnabled()
    composeTestRule.onNodeWithContentDescription("Més camps").assertIsEnabled()

    repeat(98) { composeTestRule.onNodeWithContentDescription("Més camps").performClick() }
    composeTestRule.onNodeWithText("99 camps").assertExists()
    composeTestRule.onNodeWithContentDescription("Més camps").assertIsNotEnabled()
    composeTestRule.onNodeWithContentDescription("Menys camps").assertIsEnabled()
  }

  /**
   * La paperera de la capçalera (a l'esquerra de la roda dentada) només és accionable quan hi ha
   * alguna cosa a reiniciar; el text «Reinicia jornada» ja no és visible enlloc.
   */
  @Test
  fun laPapereraEstaDesactivadaSenseActivitat() {
    mostraPantalla(List(3) { FieldTimer() })

    composeTestRule.onNodeWithContentDescription("Reinicia jornada").assertIsNotEnabled()
    composeTestRule.onAllNodesWithText("Reinicia jornada").assertCountEquals(0)
  }

  /** Amb un camp amb temps, la paperera s'activa i obre el diàleg de confirmació de reinici. */
  @Test
  fun laPapereraSActivaAmbTempsIObreLaConfirmacio() {
    mostraPantalla(listOf(FieldTimer(accumulatedMs = 30_000L), FieldTimer()))

    composeTestRule.onNodeWithContentDescription("Reinicia jornada").assertIsEnabled().performClick()
    composeTestRule.onNodeWithText("Reiniciar la jornada?").assertExists()

    composeTestRule.onNodeWithText("Reinicia").performClick()
    // Jornada a zero: cap temps i la paperera torna a quedar apagada.
    composeTestRule.onAllNodesWithText("00:30").assertCountEquals(0)
    composeTestRule.onNodeWithContentDescription("Reinicia jornada").assertIsNotEnabled()
  }

  /** L'hero mostra el camp actual i el temps acumulat, amb la llista dels camps amb temps. */
  @Test
  fun mostraElCampActualIElTempsAcumulat() {
    mostraPantalla(listOf(FieldTimer(accumulatedMs = 30_000L), FieldTimer()))

    composeTestRule.onNodeWithContentDescription("Configuració").assertExists()
    composeTestRule.onNodeWithText("Inicia").assertExists()
    // El camp 1 i el seu temps surten a l'hero i a la fila de la llista (el camp 2, sense temps, no).
    composeTestRule.onAllNodesWithText("Camp 1").assertCountEquals(2)
    composeTestRule.onAllNodesWithText("00:30").assertCountEquals(2)
    composeTestRule.onAllNodesWithText("Camp 2").assertCountEquals(0)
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
   * Amb molts camps la llista té el seu propi scroll.
   */
  @Test
  fun enHoritzontalElBotoIElPeuSonVisibles() {
    mostraPantalla(
      fields = List(12) { FieldTimer(accumulatedMs = 1_000L) },
      size = 380.dp to 310.dp,
    )

    composeTestRule.onNodeWithText("Inicia").assertIsDisplayed()
    composeTestRule.onNodeWithText("Final de jornada").assertIsDisplayed()
    // En horitzontal les fletxes comparteixen fila amb el títol del camp.
    composeTestRule.onNodeWithContentDescription("Camp següent").assertIsDisplayed()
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

  /**
   * La configuració inclou el tema: tres opcions visibles, la vigent marcada, i només s'aplica en
   * confirmar amb «Desa» (com el nombre de camps).
   */
  @Test
  fun laConfiguracioTeLesTresOpcionsDeTema() {
    mostraPantalla(List(3) { FieldTimer() })
    composeTestRule.onNodeWithContentDescription("Configuració").performClick()

    composeTestRule.onNodeWithText("Tema").assertExists()
    composeTestRule.onNodeWithText("Sistema").assertExists()
    composeTestRule.onNodeWithText("Clar").assertExists()
    composeTestRule.onNodeWithText("Fosc").assertExists()
    // Per defecte mana el sistema.
    composeTestRule.onNodeWithText("Sistema").assertIsSelected()
  }

  @Test
  fun triarFosc_iDesar_hoDeixaAlEstat() {
    mostraPantalla(List(3) { FieldTimer() })
    composeTestRule.onNodeWithContentDescription("Configuració").performClick()

    composeTestRule.onNodeWithText("Fosc").performClick()
    composeTestRule.onNodeWithText("Desa").performClick()
    composeTestRule.onNodeWithContentDescription("Configuració").performClick()
    composeTestRule.onNodeWithText("Fosc").assertIsSelected()
  }

  @Test
  fun triarUnTema_iCancelar_noElCanvien() {
    mostraPantalla(List(3) { FieldTimer() })
    composeTestRule.onNodeWithContentDescription("Configuració").performClick()

    composeTestRule.onNodeWithText("Clar").performClick()
    composeTestRule.onNodeWithText("Cancel·la").performClick()
    composeTestRule.onNodeWithContentDescription("Configuració").performClick()

    composeTestRule.onNodeWithText("Sistema").assertIsSelected()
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
    var state by
      remember {
        mutableStateOf(
          TimersUiState(
            tournament = Tournament(fields = fields, countdowns = List(fields.size) { null })
          )
        )
      }
    MainContent(
      state = state,
      now = 0L,
      onSelectField = { state = state.copy(selectedField = it) },
      onPreviousField = {},
      onNextField = {},
      onToggleCurrent = {
        state = state.copy(tournament = state.tournament.toggleField(state.selectedField, 0L))
      },
      onEndDay = { state = state.copy(tournament = state.tournament.endDay(0L)) },
      onResetDay = { state = state.copy(tournament = state.tournament.resetDay()) },
      onFieldCountChange = { state = state.copy(tournament = state.tournament.withFieldCount(it)) },
      onThemeModeChange = { state = state.copy(themeMode = it) },
    )
  }
}
