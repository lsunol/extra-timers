package dev.lluissunol.extratimers

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lluissunol.extratimers.service.CountdownService
import dev.lluissunol.extratimers.ui.theme.ExtraTimersTheme
import dev.lluissunol.extratimers.ui.timers.CountdownScreen
import dev.lluissunol.extratimers.ui.timers.MainScreen
import dev.lluissunol.extratimers.ui.timers.TimersUiState
import dev.lluissunol.extratimers.ui.timers.TimersViewModel
import kotlinx.coroutines.launch

/**
 * Única Activity de l'app (una sola pantalla a la vegada).
 *
 * El [TimersViewModel] viu aquí, no a cada pantalla: així l'estat sobreviu a la rotació i a la
 * navegació entre la pantalla principal i la del compte enrere.
 */
class MainActivity : ComponentActivity() {

  private val timersViewModel: TimersViewModel by viewModels { TimersViewModel.Factory(this) }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { ExtraTimersRoot(timersViewModel, window) }
  }
}

/**
 * Arrel de l'app: resol el tema (Sistema / Clar / Fosc), ajusta les barres del sistema i deixa la
 * resta a [ExtraTimersApp].
 *
 * El tema efectiu es decideix aquí perquè [ExtraTimersTheme] embolcalla tota la UI: quan és forçat
 * (Clar amb el sistema en fosc, o al revés) les barres del sistema no se n'assabenten, i per això
 * cal ajustar-ne la iconografia a mà ([SystemBarsAppearance]).
 */
@Composable
private fun ExtraTimersRoot(viewModel: TimersViewModel, window: Window) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  val darkTheme = state.themeMode.isDark(isSystemInDarkTheme())
  ExtraTimersTheme(darkTheme = darkTheme) {
    SystemBarsAppearance(darkTheme = darkTheme, window = window)
    ExtraTimersApp(viewModel = viewModel, state = state)
  }
}

/**
 * Iconografia de les barres d'estat i navegació segons el tema efectiu.
 *
 * `enableEdgeToEdge()` les ajusta només en crear l'Activity i a partir del tema del sistema; amb un
 * tema forçat cal repetir-ho cada cop que canvia el tema o l'estat del sistema (un `SideEffect`
 * s'executa a cada recomposició reeixida i sempre deixa el valor correcte).
 */
@Composable
private fun SystemBarsAppearance(darkTheme: Boolean, window: Window) {
  val view = LocalView.current
  if (view.isInEditMode) return
  SideEffect {
    WindowCompat.getInsetsController(window, view).apply {
      // Tema fosc = fons fosc = icones clares (isAppearanceLight… = false).
      isAppearanceLightStatusBars = !darkTheme
      isAppearanceLightNavigationBars = !darkTheme
    }
  }
}

/**
 * Arrel de l'app: tria la pantalla segons l'estat i lliga'l amb el servei del compte enrere.
 *
 * Navegació mínima a propòsit: no hi ha llibreria de navegació. Mentre la ronda de compte enrere
 * és activa es mostra la pantalla del compte enrere; en aturar-la (botó o gest de retorn) es torna
 * a la pantalla principal. Així l'estat del ViewModel és l'única font de veritat.
 */
@Composable
private fun ExtraTimersApp(viewModel: TimersViewModel, state: TimersUiState) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val rebootMessage = stringResource(R.string.reboot_reset_message)
  val permissionDeniedMessage = stringResource(R.string.notification_permission_denied)

  // Avís de notificacions (API 33+): si es refusa, el xiulet sona igualment i no es bloqueja res.
  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (!granted) {
        scope.launch { snackbarHostState.showSnackbar(permissionDeniedMessage) }
      }
    }

  // El permís es demana la primera vegada que s'engega un cronòmetre (abans de tenir res corrent),
  // no en prémer «Final de jornada»: el diàleg del sistema no ha de tapar un compte enrere que ja
  // corre. Si es refusa, tot funciona igual i només queda l'avís d'una línia.
  var notificationAsked by rememberSaveable { mutableStateOf(false) }
  val requestNotificationPermissionOnce = {
    if (!notificationAsked) {
      notificationAsked = true
      if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
          ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
      ) {
        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  // El servei en primer pla segueix el compte enrere: arrenca o reprograma les alarmes quan canvia
  // (final de jornada, aturada, reinici) i s'atura en sortir de la ronda. Es fa servir la llista de
  // comptes enrere com a clau: no depèn del ticker ni de l'instant actual.
  LaunchedEffect(state.tournament.countdowns) {
    if (state.tournament.countdownRoundActive) CountdownService.start(context)
    else CountdownService.stop(context)
  }

  // Si l'estat s'ha posat a zero perquè el dispositiu s'ha reiniciat, s'explica i es reconeix.
  LaunchedEffect(state.resetAfterReboot) {
    if (state.resetAfterReboot) {
      viewModel.acknowledgeRebootReset()
      scope.launch { snackbarHostState.showSnackbar(rebootMessage) }
    }
  }

  // El snackbar es mostra a dalt (sota la barra d'estat), no a baix: a la pantalla del compte
  // enrere l'única acció és el botó del peu «Atura compte enrere» i no es pot tapar mai.
  Box(Modifier.fillMaxSize()) {
    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
      if (state.tournament.countdownRoundActive) {
        CountdownScreen(
          state = state,
          onStopCountdown = viewModel::stopCountdown,
          // «Nova jornada» (tots els camps acabats) deixa la jornada a zero: mateixa acció que el
          // reinici de la pantalla principal.
          onNewDay = viewModel::resetDay,
          modifier = Modifier.padding(padding),
        )
      } else {
        MainScreen(
          state = state,
          onPreviousField = viewModel::previousField,
          onNextField = viewModel::nextField,
          onSelectField = viewModel::selectField,
          onCreateTimer = {
            // El permís es demana quan arrenca un cronòmetre, no en aturar-lo ni en desar-lo.
            requestNotificationPermissionOnce()
            viewModel.createTimer()
          },
          onStopOrResume = {
            // Reprendre un camp aturat també engega un cronòmetre: és el moment de demanar el permís.
            // Desar un cronòmetre pendent no n'engega cap (el permís ja s'ha demanat en crear-lo).
            if (state.pending == null && state.currentField?.isRunning != true) {
              requestNotificationPermissionOnce()
            }
            viewModel.stopOrResume()
          },
          onEndDay = viewModel::endDay,
          onResetDay = viewModel::resetDay,
          onFieldCountChange = viewModel::setFieldCount,
          onThemeModeChange = viewModel::setThemeMode,
          modifier = Modifier.padding(padding),
        )
      }
    }
    SnackbarHost(
      hostState = snackbarHostState,
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 8.dp),
    )
  }
}
