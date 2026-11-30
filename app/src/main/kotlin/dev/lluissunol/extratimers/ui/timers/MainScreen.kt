package dev.lluissunol.extratimers.ui.timers

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lluissunol.extratimers.R
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.ThemeMode
import dev.lluissunol.extratimers.domain.Tournament
import dev.lluissunol.extratimers.domain.formatElapsed

/** Alçada del peu «Final de jornada» (spec de disseny §1) i separació amb la llista. */
private val END_OF_DAY_HEIGHT = 56.dp
private val FOOTER_GAP = 8.dp

/**
 * Alçada per sota de la qual l'hero es fa just (amb la font gran, l'espai necessari creix):
 * `maxHeight < DENSE_HEIGHT_THRESHOLD * fontScale`.
 */
private val DENSE_HEIGHT_THRESHOLD = 480.dp

/**
 * Pantalla principal de la jornada (D-02, D-03, D-08).
 *
 * És la versió amb estat propi: només hi afegeix el ticker (un de sol per pantalla) i delega el
 * dibuix a [MainContent], que és el que proven els tests de Compose.
 */
@Composable
fun MainScreen(
  state: TimersUiState,
  onSelectField: (Int) -> Unit,
  onPreviousField: () -> Unit,
  onNextField: () -> Unit,
  onCreateTimer: () -> Unit,
  onStopOrResume: () -> Unit,
  onEndDay: () -> Unit,
  onResetDay: () -> Unit,
  onFieldCountChange: (Int) -> Unit,
  onThemeModeChange: (ThemeMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  val now = rememberTickerNow(active = state.anyRunning)
  MainContent(
    state = state,
    now = now,
    onSelectField = onSelectField,
    onPreviousField = onPreviousField,
    onNextField = onNextField,
    onCreateTimer = onCreateTimer,
    onStopOrResume = onStopOrResume,
    onEndDay = onEndDay,
    onResetDay = onResetDay,
    onFieldCountChange = onFieldCountChange,
    onThemeModeChange = onThemeModeChange,
    modifier = modifier,
  )
}

/**
 * Contingut de la pantalla principal amb l'instant [now] ja resolt.
 *
 * Jerarquia (spec de disseny §1): capçalera (icona, nom i configuració), hero del camp actual,
 * llista dels camps amb temporitzador i peu fix amb «Final de jornada». L'hero queda fix dalt;
 * només la llista fa scroll.
 *
 * Layout responsive: en vertical es manté la columna (hero a dalt, llista amb scroll propi, peu
 * fix). Quan l'amplada supera l'alçada (horitzontal) es passa a dues columnes: hero compacte a
 * l'esquerra i llista a la dreta, amb el peu «Final de jornada» fix a baix i amplada completa.
 * Així cap acció queda fora de pantalla ni cal scroll anidat.
 */
@Composable
internal fun MainContent(
  state: TimersUiState,
  now: Long,
  onSelectField: (Int) -> Unit,
  onPreviousField: () -> Unit,
  onNextField: () -> Unit,
  onCreateTimer: () -> Unit,
  onStopOrResume: () -> Unit,
  onEndDay: () -> Unit,
  onResetDay: () -> Unit,
  onFieldCountChange: (Int) -> Unit,
  onThemeModeChange: (ThemeMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showEndDialog by rememberSaveable { mutableStateOf(false) }
  var showResetDialog by rememberSaveable { mutableStateOf(false) }
  var showSettingsDialog by rememberSaveable { mutableStateOf(false) }

  val tournament = state.tournament
  // La llista de baix només mostra els camps amb temporitzador: la jornada comença amb la llista
  // buida i cada camp hi apareix en prémer «Inicia» (encara que el temps encara sigui 00:00).
  val fieldsWithTimer = tournament.fieldsWithTimer(now)
  // La paperera de la capçalera només és accionable si hi ha alguna cosa a reiniciar: temps
  // acumulat (D-03), un cronòmetre sense camp (D-10) o una ronda de compte enrere en curs.
  val canReset =
    tournament.hasActiveFields(now) || tournament.countdownRoundActive || tournament.hasPending
  // «Final de jornada» no pot tancar la jornada amb un cronòmetre sense camp (D-14).
  val canEndDay = tournament.hasActiveFields(now) && !tournament.hasPending
  // Mentre hi ha un cronòmetre sense desar, tocar la llista no ha de canviar de camp (D-11).
  val listClickable = !tournament.hasPending

  BoxWithConstraints(modifier = modifier.fillMaxSize().padding(16.dp)) {
    val landscape = maxWidth > maxHeight
    if (landscape) {
      Column(Modifier.fillMaxSize()) {
        Header(
          onSettingsClick = { showSettingsDialog = true },
          onCreateClick = onCreateTimer,
          showCreate = state.heroTimer != null,
          createEnabled = state.canCreate,
          compact = true,
        )
        Row(
          modifier = Modifier.fillMaxWidth().weight(1f),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          HeroCard(
            state = state,
            now = now,
            onPrevious = onPreviousField,
            onNext = onNextField,
            onCreateTimer = onCreateTimer,
            onStopOrResume = onStopOrResume,
            compact = true,
            modifier = Modifier.weight(1f).fillMaxHeight(),
          )
          FieldsList(
            tournament = tournament,
            fieldsWithTimer = fieldsWithTimer,
            selectedField = state.selectedField,
            now = now,
            clickable = listClickable,
            onSelectField = onSelectField,
            modifier = Modifier.weight(1f).fillMaxHeight(),
          )
        }
        EndOfDayButton(
          enabled = canEndDay,
          onClick = { showEndDialog = true },
        )
      }
    } else {
      // Peu ancorat a baix (no al final d'una columna amb pesos): amb pantalles baixes, split-screen
      // o font gran el que s'encongeix i fa scroll és la llista de camps, però «Final de jornada» no
      // pot quedar mai tallat. L'hero també es fa més just quan no hi ha alçada.
      val dense = maxHeight < DENSE_HEIGHT_THRESHOLD * LocalDensity.current.fontScale
      Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(bottom = END_OF_DAY_HEIGHT + FOOTER_GAP)) {
          Header(
            onSettingsClick = { showSettingsDialog = true },
            onCreateClick = onCreateTimer,
            showCreate = state.heroTimer != null,
            createEnabled = state.canCreate,
            compact = dense,
          )
          HeroCard(
            state = state,
            now = now,
            onPrevious = onPreviousField,
            onNext = onNextField,
            onCreateTimer = onCreateTimer,
            onStopOrResume = onStopOrResume,
            dense = dense,
          )
          Spacer(Modifier.height(if (dense) 8.dp else 12.dp))
          FieldsList(
            tournament = tournament,
            fieldsWithTimer = fieldsWithTimer,
            selectedField = state.selectedField,
            now = now,
            clickable = listClickable,
            onSelectField = onSelectField,
            modifier = Modifier.weight(1f),
          )
        }
        EndOfDayButton(
          enabled = canEndDay,
          onClick = { showEndDialog = true },
          modifier = Modifier.align(Alignment.BottomCenter),
        )
      }
    }
  }

  if (showEndDialog) {
    AlertDialog(
      onDismissRequest = { showEndDialog = false },
      title = { Text(stringResource(R.string.confirm_end_title)) },
      text = { Text(stringResource(R.string.confirm_end_message)) },
      confirmButton = {
        TextButton(
          onClick = {
            showEndDialog = false
            onEndDay()
          }
        ) {
          Text(stringResource(R.string.confirm_start))
        }
      },
      dismissButton = {
        TextButton(onClick = { showEndDialog = false }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }

  if (showResetDialog) {
    AlertDialog(
      onDismissRequest = { showResetDialog = false },
      title = { Text(stringResource(R.string.confirm_reset_title)) },
      text = { Text(stringResource(R.string.confirm_reset_message)) },
      confirmButton = {
        TextButton(
          onClick = {
            showResetDialog = false
            onResetDay()
          }
        ) {
          Text(stringResource(R.string.confirm_reset))
        }
      },
      dismissButton = {
        TextButton(onClick = { showResetDialog = false }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }

  if (showSettingsDialog) {
    SettingsDialog(
      fieldCount = tournament.fieldCount,
      themeMode = state.themeMode,
      canReset = canReset,
      onResetClick = {
        showSettingsDialog = false
        showResetDialog = true
      },
      onDismiss = { showSettingsDialog = false },
      onConfirm = { count, themeMode ->
        showSettingsDialog = false
        onFieldCountChange(count)
        onThemeModeChange(themeMode)
      },
    )
  }
}

/** Camps que tenen temporitzador: en marxa o amb temps acumulat. La resta no es llisten. */
private fun Tournament.fieldsWithTimer(now: Long): List<Int> =
  fields.indices.filter { index ->
    fields[index].let { it.isRunning || it.elapsed(now) > 0 }
  }

/**
 * Capçalera: icona de l'app, nom, botó de crear cronòmetre i accés a la configuració (la roda
 * dentada obre el diàleg del nombre de camps, D-02, i del reinici de jornada).
 *
 * La paperera que hi havia a la dreta s'ha tret (confonia al costat del «+»): el reinici de jornada
 * viu dins de Configuració, que és on va una acció destructiva.
 *
 * El «+» de crear només surt quan l'hero ja mostra un cronòmetre ([showCreate]): quan l'hero és buit,
 * la icona gran d'aquell mateix hero és l'acció, i no n'hi ha d'haver dues d'iguals (D-10). Es
 * desactiva quan no es pot crear res ([createEnabled]).
 */
@Composable
private fun Header(
  onSettingsClick: () -> Unit,
  onCreateClick: () -> Unit,
  showCreate: Boolean,
  createEnabled: Boolean,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  Row(
    modifier = modifier.fillMaxWidth().heightIn(min = if (compact) 48.dp else 56.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Icona de l'app («A · Añadido»): ja porta els colors. `Color.Unspecified` és imprescindible:
    // el tint per defecte d'`Icon` és `LocalContentColor` i la pintaria d'un sol color pla.
    Icon(
      painter = painterResource(R.drawable.ic_app_icon),
      contentDescription = null,
      tint = Color.Unspecified,
      modifier = Modifier.size(if (compact) 28.dp else 32.dp),
    )
    Spacer(Modifier.width(8.dp))
    Text(
      text = stringResource(R.string.app_name),
      style =
        if (compact) MaterialTheme.typography.titleMedium
        else MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      modifier = Modifier.weight(1f),
    )
    if (showCreate) {
      IconButton(onClick = onCreateClick, enabled = createEnabled) {
        Icon(
          painter = painterResource(R.drawable.ic_add),
          contentDescription = stringResource(R.string.create_timer_action),
          tint =
            if (createEnabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
          modifier = Modifier.size(24.dp),
        )
      }
    }
    IconButton(onClick = onSettingsClick) {
      Icon(
        painter = painterResource(R.drawable.ic_settings),
        contentDescription = stringResource(R.string.settings),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(24.dp),
      )
    }
  }
}

/**
 * Hero de dalt: el cronòmetre actual o, si no n'hi ha cap, la icona gran per crear-ne un (D-10).
 *
 * Els tres estats es resolen amb [TimersUiState.heroTimer]: `null` → crear; amb camp triat o no,
 * el títol i el botó principal s'adapten (D-11, D-12).
 */
@Composable
private fun HeroCard(
  state: TimersUiState,
  now: Long,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onCreateTimer: () -> Unit,
  onStopOrResume: () -> Unit,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
  dense: Boolean = false,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    val timer = state.heroTimer
    when {
      timer == null ->
        CreateHero(
          onCreateTimer = onCreateTimer,
          canCreate = state.canCreate,
          noFreeFields = !state.hasFreeField,
          compact = compact,
          dense = dense,
        )
      compact ->
        CompactHero(
          state = state,
          timer = timer,
          now = now,
          onPrevious = onPrevious,
          onNext = onNext,
          onStopOrResume = onStopOrResume,
        )
      else ->
        FullHero(
          state = state,
          timer = timer,
          now = now,
          onPrevious = onPrevious,
          onNext = onNext,
          onStopOrResume = onStopOrResume,
          dense = dense,
        )
    }
  }
}

/**
 * Estat buit: cap cronòmetre a la jornada. La icona gran és l'única acció (D-10) i queda a sota el
 * text que explica què farà, perquè l'organitzador no hagi d'endevinar-ho.
 */
@Composable
private fun CreateHero(
  onCreateTimer: () -> Unit,
  canCreate: Boolean,
  noFreeFields: Boolean,
  compact: Boolean = false,
  dense: Boolean = false,
) {
  val buttonSize = if (compact || dense) 88.dp else 112.dp
  val iconSize = if (compact || dense) 44.dp else 56.dp
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .then(if (compact) Modifier.verticalScroll(rememberScrollState()) else Modifier)
        .padding(horizontal = 20.dp, vertical = if (compact) 12.dp else 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    FilledIconButton(
      onClick = onCreateTimer,
      enabled = canCreate,
      modifier = Modifier.size(buttonSize),
      colors =
        IconButtonDefaults.filledIconButtonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
          disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        ),
    ) {
      Icon(
        painter = painterResource(R.drawable.ic_add),
        contentDescription = stringResource(R.string.create_timer_action),
        modifier = Modifier.size(iconSize),
      )
    }
    Spacer(Modifier.height(if (compact) 8.dp else 14.dp))
    Text(
      text = stringResource(R.string.create_timer_action),
      fontSize = if (compact) 18.sp else 20.sp,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
      maxLines = 1,
      // El botó ja té aquest nom: no s'ha de llegir dues vegades.
      modifier = Modifier.clearAndSetSemantics {},
    )
    Spacer(Modifier.height(4.dp))
    Text(
      text =
        stringResource(
          if (noFreeFields) R.string.no_free_fields else R.string.create_timer_hint
        ),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

/** Títol de l'hero: el camp triat o «Camp no seleccionat» (D-10, D-11). */
@Composable
private fun heroTitle(state: TimersUiState): String =
  state.selectedField?.let { stringResource(R.string.camp, it + 1) }
    ?: stringResource(R.string.field_not_selected)

/**
 * Text d'ajuda de l'hero. Només quan el cronòmetre encara no té camp: explica que cal triar-ne un
 * amb les fletxes (o que no en queda cap de lliure).
 */
@Composable
private fun heroHint(state: TimersUiState): String? =
  when {
    state.pending == null -> null
    // Encara no corre: el que cal és engegar-lo (D-10); el camp es tria després, mentre compta.
    state.pending?.isRunning == false -> stringResource(R.string.start_hint)
    state.selectedField != null -> null
    state.hasFreeField -> stringResource(R.string.assign_hint)
    else -> stringResource(R.string.no_free_fields)
  }

/**
 * Text del botó principal: «Inicia» per a un cronòmetre nou encara aturat, «Reprèn» per a un camp
 * que ja té temps i «Atura» per a qualsevol que estigui corrent (D-10, D-12).
 */
@StringRes
private fun heroLabelRes(state: TimersUiState, running: Boolean): Int =
  when {
    running -> R.string.stop_timer
    state.pending != null -> R.string.start_timer
    else -> R.string.resume
  }

/** Cert si les fletxes tenen sentit: hi ha un cronòmetre i algun camp lliure on anar. */
private fun showArrows(state: TimersUiState): Boolean =
  state.heroTimer != null && state.fieldCount > 1 && state.hasFreeField

/**
 * Fila del títol de l'hero: `‹ Camp N ›` o `‹ Camp no seleccionat ›` (D-10, D-11).
 *
 * Les fletxes comparteixen fila amb el títol, que queda centrat. S'amaguen (no es deshabiliten) quan
 * no porten enlloc: sense cronòmetre, amb un sol camp o quan tots els camps ja tenen cronòmetre.
 * El títol sense camp va en color secundari: així es veu d'un cop d'ull que encara no s'ha triat.
 */
@Composable
private fun HeroTitleRow(
  title: String,
  assigned: Boolean,
  showArrows: Boolean,
  titleSize: TextUnit,
  arrowSize: Dp,
  iconSize: Dp,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (showArrows) {
      ArrowButton(
        iconRes = R.drawable.ic_chevron_left,
        description = stringResource(R.string.previous_camp),
        onClick = onPrevious,
        buttonSize = arrowSize,
        iconSize = iconSize,
      )
    } else {
      Spacer(Modifier.size(arrowSize))
    }
    Text(
      text = title,
      fontSize = titleSize,
      fontWeight = FontWeight.Bold,
      color =
        if (assigned) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      // «Camp N» cap en una línia; «Camp no seleccionat» no, i parteix-se en dues és més llegible
      // que escapçar-lo amb punts suspensius.
      maxLines = if (assigned) 1 else 2,
      softWrap = !assigned,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f),
    )
    if (showArrows) {
      ArrowButton(
        iconRes = R.drawable.ic_chevron_right,
        description = stringResource(R.string.next_camp),
        onClick = onNext,
        buttonSize = arrowSize,
        iconSize = iconSize,
      )
    } else {
      Spacer(Modifier.size(arrowSize))
    }
  }
}

/**
 * Botó principal de l'hero: «Atura» (desar o aturar) o «Reprèn» (D-11, D-12).
 *
 * Quan no es pot prémer es queda desactivat i en color apagat, no amagat: l'organitzador ha de
 * veure que l'acció existeix i que encara li falta triar el camp.
 */
@Composable
private fun HeroMainButton(
  labelRes: Int,
  iconRes: Int,
  enabled: Boolean,
  onClick: () -> Unit,
  height: Dp,
  fontSize: TextUnit,
  iconSize: Dp,
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = Modifier.fillMaxWidth().height(height),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
      ),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = null,
      modifier = Modifier.size(iconSize),
    )
    Spacer(Modifier.width(8.dp))
    Text(text = stringResource(labelRes), fontSize = fontSize, maxLines = 1)
  }
}

/**
 * Hero complet (vertical): `‹ Camp N ›`, temps a 72 sp centrat i botó principal.
 *
 * Amb [dense] (pantalles baixes o font gran) baixa temps, tipografia i separacions: l'hero ha de
 * deixar almenys una fila visible de la llista de camps. És la mateixa jerarquia, més justa.
 */
@Composable
private fun FullHero(
  state: TimersUiState,
  timer: FieldTimer,
  now: Long,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onStopOrResume: () -> Unit,
  dense: Boolean = false,
) {
  val verticalPadding = when {
    dense -> 10.dp
    state.selectedField == null -> 24.dp
    else -> 20.dp
  }
  val arrowSize = if (dense) 48.dp else 56.dp
  val running = timer.isRunning
  val pending = state.pending != null
  Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = verticalPadding)) {
    HeroTitleRow(
      title = heroTitle(state),
      assigned = state.selectedField != null,
      showArrows = showArrows(state),
      titleSize = when {
        dense -> 28.sp
        state.selectedField == null -> 26.sp
        else -> 40.sp
      },
      arrowSize = arrowSize,
      iconSize = if (dense) 28.dp else 32.dp,
      onPrevious = onPrevious,
      onNext = onNext,
    )
    heroHint(state)?.let { hint ->
      Spacer(Modifier.height(if (dense) 4.dp else 6.dp))
      Text(
        text = hint,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    Spacer(Modifier.height(if (dense) 8.dp else 12.dp))
    TimerText(
      text = formatElapsed(timer.elapsed(now)),
      fontSize = if (dense) 56.sp else 72.sp,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.fillMaxWidth(),
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(if (dense) 10.dp else 16.dp))
    HeroMainButton(
      labelRes = heroLabelRes(state, running),
      iconRes = if (running) R.drawable.ic_pause else R.drawable.ic_play,
      enabled = state.heroCanStart || state.canStopHero,
      onClick = onStopOrResume,
      height = if (dense) 56.dp else 64.dp,
      fontSize = if (dense) 18.sp else 20.sp,
      iconSize = if (dense) 24.dp else 28.dp,
    )
  }
}

/**
 * Hero compacte per a pantalles baixes (horitzontal): `‹ Camp N ›` a dalt, temps centrat i botó
 * principal a sota, perquè tot cap en ~300 dp d'alçada. Si encara no hi cabés, el propi hero fa
 * scroll (la llista té el seu, no n'està ni un dins de l'altre).
 */
@Composable
private fun CompactHero(
  state: TimersUiState,
  timer: FieldTimer,
  now: Long,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onStopOrResume: () -> Unit,
) {
  val running = timer.isRunning
  val pending = state.pending != null
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp)
  ) {
    HeroTitleRow(
      title = heroTitle(state),
      assigned = state.selectedField != null,
      showArrows = showArrows(state),
      titleSize = if (state.selectedField == null) 18.sp else 26.sp,
      arrowSize = 40.dp,
      iconSize = 24.dp,
      onPrevious = onPrevious,
      onNext = onNext,
    )
    heroHint(state)?.let { hint ->
      Text(
        text = hint,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
      )
    }
    Spacer(Modifier.height(4.dp))
    TimerText(
      text = formatElapsed(timer.elapsed(now)),
      fontSize = 40.sp,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.fillMaxWidth(),
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(6.dp))
    HeroMainButton(
      labelRes = heroLabelRes(state, running),
      iconRes = if (running) R.drawable.ic_pause else R.drawable.ic_play,
      enabled = state.heroCanStart || state.canStopHero,
      onClick = onStopOrResume,
      height = 56.dp,
      fontSize = 18.sp,
      iconSize = 24.dp,
    )
  }
}

@Composable
private fun ArrowButton(
  @DrawableRes iconRes: Int,
  description: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  buttonSize: Dp = 56.dp,
  iconSize: Dp = 32.dp,
) {
  FilledIconButton(
    onClick = onClick,
    modifier = modifier.size(buttonSize),
    colors =
      IconButtonDefaults.filledIconButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
      ),
  ) {
    Icon(
      painter = painterResource(iconRes),
      contentDescription = description,
      modifier = Modifier.size(iconSize),
    )
  }
}

/**
 * Vista compacta dels camps amb temporitzador: tocar una fila selecciona aquell camp (D-12).
 *
 * L'ordre és sempre per número de camp i només s'hi llisten [fieldsWithTimer]. Mentre hi ha un
 * cronòmetre sense desar les files no són accionables ([clickable]): aquell temps encara no té camp
 * i triar-ne un de la llista duria a confusió (D-11).
 */
@Composable
private fun FieldsList(
  tournament: Tournament,
  fieldsWithTimer: List<Int>,
  selectedField: Int?,
  now: Long,
  clickable: Boolean,
  onSelectField: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier) {
    // Amb molts camps: dues columnes només si hi ha prou amplada (spec de disseny §1).
    val columns = if (maxWidth >= 600.dp) 2 else 1
    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      modifier = Modifier.fillMaxSize(),
      // Marge inferior: l'última fila no queda enganxada (ni tallada) pel peu.
      contentPadding = PaddingValues(bottom = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(fieldsWithTimer) { index ->
        FieldRow(
          fieldIndex = index,
          elapsed = tournament.fields[index].elapsed(now),
          running = tournament.fields[index].isRunning,
          selected = index == selectedField,
          clickable = clickable,
          onClick = { onSelectField(index) },
        )
      }
    }
  }
}

@Composable
private fun FieldRow(
  fieldIndex: Int,
  elapsed: Long,
  running: Boolean,
  selected: Boolean,
  clickable: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val hasTime = elapsed > 0
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(56.dp)
        .clip(RoundedCornerShape(12.dp))
        .background(
          if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent
        )
        .then(if (clickable) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .semantics { this.selected = selected }
        .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier
          .size(8.dp)
          .clip(CircleShape)
          .background(if (hasTime) MaterialTheme.colorScheme.primary else Color.Transparent)
    )
    Spacer(Modifier.width(12.dp))
    Text(
      text = stringResource(R.string.camp, fieldIndex + 1),
      fontSize = 24.sp,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      modifier = Modifier.weight(1f),
    )
    if (running) {
      Icon(
        painter = painterResource(R.drawable.ic_play),
        contentDescription = stringResource(R.string.running),
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Spacer(Modifier.width(8.dp))
    }
    TimerText(
      text = formatElapsed(elapsed),
      fontSize = 24.sp,
      color =
        if (hasTime) MaterialTheme.colorScheme.onSurface
        else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/** Peu fix: «Final de jornada» (deshabilitat si cap camp té temps). */
@Composable
private fun EndOfDayButton(
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    modifier = modifier.fillMaxWidth().height(END_OF_DAY_HEIGHT),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
      ),
  ) {
    Icon(
      painter = painterResource(R.drawable.ic_flag),
      contentDescription = null,
      modifier = Modifier.size(24.dp),
    )
    Spacer(Modifier.width(8.dp))
    Text(text = stringResource(R.string.end_of_day), fontSize = 18.sp)
  }
}

/**
 * Configuració: nombre de camps (1..99, D-02) i tema (Sistema / Clar / Fosc). S'obre amb la roda
 * dentada de la capçalera.
 *
 * El nombre es tria amb dos botons grans (48 dp) menys/plus i el valor al mig: amb el guant i el sol
 * de l'organitzador, prémer un botó gran és més segur que arrossegar un `Slider`. El tema són tres
 * files seleccionables de 48 dp amb el nom sencer, no un commutador: «Sistema» no és el contrari de
 * res i s'ha de poder llegir què hi ha triat sense obrir res més. L'estat és local ([selected] i
 * [selectedTheme]) i només s'aplica en confirmar amb «Desa».
 */
@Composable
private fun SettingsDialog(
  fieldCount: Int,
  themeMode: ThemeMode,
  canReset: Boolean,
  onResetClick: () -> Unit,
  onDismiss: () -> Unit,
  onConfirm: (Int, ThemeMode) -> Unit,
) {
  var selected by remember { mutableIntStateOf(fieldCount) }
  var selectedTheme by remember { mutableStateOf(themeMode) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.settings_title)) },
    text = {
      // Amb font gran o pantalla baixa el diàleg pot no cabre: fa scroll ell mateix.
      Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(
          text = stringResource(R.string.field_count_label),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          FieldCountButton(
            symbol = "\u2212",
            description = stringResource(R.string.field_count_decrease),
            enabled = selected > Tournament.MIN_FIELD_COUNT,
            onClick = { selected-- },
          )
          Text(
            text = pluralStringResource(R.plurals.field_count_value, selected, selected),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.weight(1f),
          )
          FieldCountButton(
            symbol = "+",
            description = stringResource(R.string.field_count_increase),
            enabled = selected < Tournament.MAX_FIELD_COUNT,
            onClick = { selected++ },
          )
        }
        Spacer(Modifier.height(20.dp))
        Text(
          text = stringResource(R.string.theme_label),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Column(Modifier.selectableGroup()) {
          ThemeMode.entries.forEach { mode ->
            ThemeOptionRow(
              label = stringResource(mode.labelRes()),
              selected = mode == selectedTheme,
              onSelect = { selectedTheme = mode },
            )
          }
        }
        Spacer(Modifier.height(20.dp))
        // Acció destructiva: lluny del «+» de crear i amb el text sencer, que demana confirmació.
        TextButton(
          onClick = onResetClick,
          enabled = canReset,
          colors =
            ButtonDefaults.textButtonColors(
              contentColor = MaterialTheme.colorScheme.error,
              disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
            ),
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
          Icon(
            painter = painterResource(R.drawable.ic_delete),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(text = stringResource(R.string.reset_day), fontSize = 16.sp)
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { onConfirm(selected, selectedTheme) }) {
        Text(stringResource(R.string.save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.cancel))
      }
    },
  )
}

/**
 * Fila seleccionable d'una opció de tema: tota la fila és l'objectiu (48 dp d'alçada mínima), no
 * només el cercle del `RadioButton`. Així es pot triar amb el guant i amb pressa.
 */
@Composable
private fun ThemeOptionRow(label: String, selected: Boolean, onSelect: () -> Unit) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
        .padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = null)
    Spacer(Modifier.width(12.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
    )
  }
}

/** Text de cada opció de tema (D-07: català). */
@StringRes
private fun ThemeMode.labelRes(): Int =
  when (this) {
    ThemeMode.SISTEMA -> R.string.theme_system
    ThemeMode.CLAR -> R.string.theme_light
    ThemeMode.FOSC -> R.string.theme_dark
  }

/**
 * Botó gran (48 dp) de menys/plus del diàleg de configuració.
 *
 * El símbol és un caràcter (no una icona) perquè no cal afegir cap drawable nou; queda centrat dins
 * el botó i la semàntica és la del botó («Menys camps»/«Més camps»), no la del glif.
 */
@Composable
private fun FieldCountButton(
  symbol: String,
  description: String,
  enabled: Boolean,
  onClick: () -> Unit,
) {
  FilledTonalIconButton(
    onClick = onClick,
    enabled = enabled,
    modifier = Modifier.size(48.dp),
  ) {
    Text(
      text = symbol,
      fontSize = 28.sp,
      fontWeight = FontWeight.Bold,
      maxLines = 1,
      modifier = Modifier.clearAndSetSemantics { contentDescription = description },
    )
  }
}
