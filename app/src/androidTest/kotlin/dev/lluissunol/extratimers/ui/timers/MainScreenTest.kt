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
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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
 * manera que es poden provar les interaccions (crear un cronòmetre, assignar-lo, reprendre un camp,
 * moure'l amb les fletxes, obrir la configuració).
 */
class MainScreenTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<ComponentActivity>()

  /**
   * Instant fix de la pantalla (5 s). Els cronòmetres es creen a 0, així que un cronòmetre desat
   * sempre té 5 s i la seva fila apareix a la llista, com passaria amb el rellotge real.
   */
  private val NOW = 5_000L

  /** D-10: sense cap cronòmetre, l'hero és la icona gran de crear i no hi ha cap camp a la llista. */
  @Test
  fun laPantallaComencaAmbLaIconaDeCrear() {
    mostraPantalla(List(3) { FieldTimer() })

    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("Camp 1").assertCountEquals(0)
    composeTestRule.onAllNodesWithText("00:00").assertCountEquals(0)
    composeTestRule.onNodeWithText("Final de jornada").assertIsNotEnabled()
  }

  /**
   * D-10: crear deixa el cronòmetre a 00:00 i aturat, amb el botó «Inicia»; no compta fins que es
   * prem. Mentre no té camp, «Atura» no existeix (el botó encara és «Inicia»).
   */
  @Test
  fun crearCronometre_senseCamp_deixaElCompteAturat() {
    mostraPantalla(List(3) { FieldTimer() })

    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").performClick()

    composeTestRule.onNodeWithText("Camp no seleccionat").assertIsDisplayed()
    composeTestRule.onAllNodesWithText("00:00").assertCountEquals(1)
    composeTestRule.onNodeWithText("Inicia").assertIsEnabled()
    composeTestRule.onNodeWithText("Atura").assertDoesNotExist()
    // El «+» de la capçalera no pot crear-ne un altre mentre aquest no estigui desat.
    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").assertIsNotEnabled()
  }

  /** Un cop «Inicia», ja comptaria i el botó passa a «Atura», que encara no es pot prémer. */
  @Test
  fun iniciarElCronometreNou_elPosaEnMarxa_iNoDeixaAturarSenseCamp() {
    mostraPantalla(List(3) { FieldTimer() })
    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").performClick()

    composeTestRule.onNodeWithText("Inicia").performClick()

    composeTestRule.onNodeWithText("Atura").assertIsNotEnabled()
    // L'hero no afegeix cap text d'ajuda: el que es pot fer ho diuen les fletxes i el botó.
    composeTestRule.onAllNodesWithText("Tria el camp amb les fletxes").assertCountEquals(0)
  }

  /** D-11: les fletxes assignen el camp i, en aturar, el crono apareix a la llista. */
  @Test
  fun assignarAmbLesFletxes_iDesar_elCampApareixALlista() {
    mostraPantalla(List(3) { FieldTimer() })
    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").performClick()
    composeTestRule.onNodeWithText("Inicia").performClick()

    composeTestRule.onNodeWithContentDescription("Camp següent").performClick()
    composeTestRule.onNodeWithText("Camp 1").assertExists()
    composeTestRule.onNodeWithText("Atura").assertIsEnabled().performClick()

    // Ara el camp 1 surt a l'hero i a la llista, i el botó passa a «Reprèn».
    composeTestRule.onAllNodesWithText("Camp 1").assertCountEquals(2)
    composeTestRule.onAllNodesWithText("00:05").assertCountEquals(2)
    composeTestRule.onNodeWithText("Reprèn").assertIsEnabled()
    // Els camps sense cronòmetre no es llisten mai.
    composeTestRule.onAllNodesWithText("Camp 2").assertCountEquals(0)
  }

  /** D-11: un camp amb cronòmetre no es pot triar per a un crono nou (les fletxes el salten). */
  @Test
  fun noEsPotAssignarUnCampQueJaTeCronometre() {
    mostraPantalla(listOf(FieldTimer(accumulatedMs = 30_000L), FieldTimer(), FieldTimer()))

    // El camp 1 (0) està ocupat i seleccionat: el nou crono ha d'anar a un altre camp.
    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").performClick()
    composeTestRule.onNodeWithText("Inicia").performClick()
    composeTestRule.onNodeWithContentDescription("Camp següent").performClick()

    composeTestRule.onNodeWithText("Camp 2").assertExists()
    composeTestRule.onNodeWithText("Camp no seleccionat").assertDoesNotExist()
  }

  /** D-12: tocar una fila de la llista selecciona el camp i permet reprendre'l. */
  @Test
  fun tocarLaFilaDeLaLlista_selleccionaElCampIPermetReprendre() {
    mostraPantalla(listOf(FieldTimer(accumulatedMs = 30_000L), FieldTimer(accumulatedMs = 10_000L)))

    // L'hero mostra el camp 1; el camp 2 només és a la llista.
    composeTestRule.onAllNodesWithText("Camp 2").assertCountEquals(1)
    composeTestRule.onAllNodesWithText("Camp 2")[0].performClick()

    // Ara l'hero és el camp 2 i el seu temps surt dues vegades (hero i fila).
    composeTestRule.onAllNodesWithText("Camp 2").assertCountEquals(2)
    composeTestRule.onAllNodesWithText("00:10").assertCountEquals(2)
    composeTestRule.onNodeWithText("Reprèn").assertIsEnabled().performClick()
    // Reprès: el botó passa a «Atura» i la fila indica que corre.
    composeTestRule.onNodeWithText("Atura").assertIsEnabled()
    composeTestRule.onNodeWithContentDescription("En marxa").assertExists()
  }

  /** D-13: amb un camp seleccionat, les fletxes mouen el cronòmetre a un altre camp lliure. */
  @Test
  fun lesFletxesMouenElCronometreDeCamp() {
    mostraPantalla(listOf(FieldTimer(accumulatedMs = 30_000L), FieldTimer(), FieldTimer()))

    composeTestRule.onNodeWithContentDescription("Camp següent").performClick()

    composeTestRule.onAllNodesWithText("Camp 2").assertCountEquals(2)
    composeTestRule.onAllNodesWithText("Camp 1").assertCountEquals(0)
    composeTestRule.onAllNodesWithText("00:30").assertCountEquals(2)
  }

  /** Revisió v2: sense cap camp lliure no es pot crear un cronòmetre (quedaria encallat). */
  @Test
  fun senseCampsLliures_elBotoDeCrearEstaDesactivat() {
    mostraPantalla(listOf(FieldTimer(accumulatedMs = 30_000L), FieldTimer(accumulatedMs = 10_000L)))

    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").assertIsNotEnabled()
  }

  /** D-14: amb un cronòmetre sense camp, «Final de jornada» no es pot prémer. */
  @Test
  fun finalDeJornada_ambCronometreSenseCamp_estaDesactivat() {
    mostraPantalla(listOf(FieldTimer(accumulatedMs = 30_000L), FieldTimer()))

    composeTestRule.onNodeWithText("Final de jornada").assertIsEnabled()

    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").performClick()

    composeTestRule.onNodeWithText("Final de jornada").assertIsNotEnabled()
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
   * La paperera de la capçalera s'ha tret (confonia al costat del «+»): el reinici de jornada és a
   * Configuració i queda desactivat quan no hi ha res a reiniciar.
   */
  @Test
  fun elReiniciDeJornada_esAConfiguracio_idesactivatSenseActivitat() {
    mostraPantalla(List(3) { FieldTimer() })

    composeTestRule.onAllNodesWithText("Reinicia jornada").assertCountEquals(0)
    composeTestRule.onNodeWithContentDescription("Reinicia jornada").assertDoesNotExist()

    composeTestRule.onNodeWithContentDescription("Configuració").performClick()
    composeTestRule.onNodeWithText("Reinicia jornada").assertIsNotEnabled()
  }

  /** Amb un camp amb temps, el reinici s'activa i obre el diàleg de confirmació. */
  @Test
  fun elReiniciDeJornada_actiuObreLaConfirmacio() {
    mostraPantalla(listOf(FieldTimer(accumulatedMs = 30_000L), FieldTimer()))

    composeTestRule.onNodeWithContentDescription("Configuració").performClick()
    composeTestRule.onNodeWithText("Reinicia jornada").assertIsEnabled().performClick()
    composeTestRule.onNodeWithText("Reiniciar la jornada?").assertExists()

    composeTestRule.onNodeWithText("Reinicia").performClick()
    // Jornada a zero: cap temps i l'hero torna a la icona de crear.
    composeTestRule.onAllNodesWithText("00:30").assertCountEquals(0)
    composeTestRule.onNodeWithContentDescription("Crea un cronòmetre").assertExists()
  }

  /** Amb un camp amb temps, l'hero en mostra el temps i la llista només els camps amb cronòmetre. */
  @Test
  fun mostraElCampActualIElTempsAcumulat() {
    mostraPantalla(listOf(FieldTimer(accumulatedMs = 30_000L), FieldTimer()))

    composeTestRule.onNodeWithContentDescription("Configuració").assertExists()
    composeTestRule.onNodeWithText("Reprèn").assertExists()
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
    // Sis camps amb cronòmetre i sis de lliures: la llista té files i les fletxes, on van.
    mostraPantalla(
      fields = List(12) { if (it < 6) FieldTimer(accumulatedMs = 1_000L) else FieldTimer() },
      size = 380.dp to 310.dp,
    )

    composeTestRule.onNodeWithText("Reprèn").assertIsDisplayed()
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
    composeTestRule.onNodeWithText("Reprèn").assertIsDisplayed()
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

  /**
   * Banc de proves de [MainContent]: replica les transicions pures del ViewModel (l'instant és
   * sempre 0, així que els temps no depenen del rellotge de l'emulador).
   */
  @Composable
  private fun screen(fields: List<FieldTimer>) {
    fun Tournament.seleccioInicial(): Int? =
      if (hasPending) null else fields.indexOfFirst { it.hasTimer }.takeIf { it >= 0 }

    val tournament = remember {
      Tournament(fields = fields, countdowns = List(fields.size) { null })
    }
    var state by
      remember {
        mutableStateOf(TimersUiState(tournament = tournament, selectedField = tournament.seleccioInicial()))
      }

    fun shift(step: Int) {
      val current = state.tournament
      if (current.hasPending) {
        val target = current.nextFreeField(state.selectedField, step) ?: return
        state = state.copy(selectedField = target)
      } else {
        val from = state.selectedField ?: return
        val target = current.nextFreeField(from, step) ?: return
        state = state.copy(tournament = current.moveTimer(from, target), selectedField = target)
      }
    }

    MainContent(
      state = state,
      now = NOW,
      onSelectField = { index ->
        val current = state.tournament
        if (!current.hasPending && current.fields.getOrNull(index)?.hasTimer == true) {
          state = state.copy(selectedField = index)
        }
      },
      onPreviousField = { shift(-1) },
      onNextField = { shift(1) },
      onCreateTimer = {
        state = state.copy(tournament = state.tournament.createPending(), selectedField = null)
      },
      onStopOrResume = {
        val current = state.tournament
        val index = state.selectedField
        val pending = current.pending
        state =
          when {
            pending != null && !pending.isRunning ->
              // Es posa en marxa a 0 perquè, amb l'instant fix, el temps aparegui com el d'una
              // estona comptant (5 s) igual que amb el rellotge real.
              state.copy(tournament = current.startPending(0L))
            pending != null && index != null ->
              state.copy(tournament = current.commitPending(index, NOW), selectedField = index)
            !current.hasPending && index != null ->
              state.copy(tournament = current.toggleField(index, NOW))
            else -> state
          }
      },
      onEndDay = { state = state.copy(tournament = state.tournament.endDay(NOW)) },
      onResetDay = {
        state = state.copy(tournament = state.tournament.resetDay(), selectedField = null)
      },
      onFieldCountChange = { state = state.copy(tournament = state.tournament.withFieldCount(it)) },
      onThemeModeChange = { state = state.copy(themeMode = it) },
    )
  }
}
