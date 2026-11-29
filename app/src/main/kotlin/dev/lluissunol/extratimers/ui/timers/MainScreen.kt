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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
  onToggleCurrent: () -> Unit,
  onEndDay: () -> Unit,
  onResetDay: () -> Unit,
  onFieldCountChange: (Int) -> Unit,
  onThemeModeChange: (ThemeMode) -> Unit,
  modifier: Modifier = Modifier,
) {
  val now = rememberTickerNow(active = state.tournament.fields.any { it.isRunning })
  MainContent(
    state = state,
    now = now,
    onSelectField = onSelectField,
    onPreviousField = onPreviousField,
    onNextField = onNextField,
    onToggleCurrent = onToggleCurrent,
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
  onToggleCurrent: () -> Unit,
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
  // acumulat (D-03) o una ronda de compte enrere en curs.
  val canReset = tournament.hasActiveFields(now) || tournament.countdownRoundActive

  BoxWithConstraints(modifier = modifier.fillMaxSize().padding(16.dp)) {
    val landscape = maxWidth > maxHeight
    if (landscape) {
      Column(Modifier.fillMaxSize()) {
        Header(
          onSettingsClick = { showSettingsDialog = true },
          onResetClick = { showResetDialog = true },
          resetEnabled = canReset,
          compact = true,
        )
        Row(
          modifier = Modifier.fillMaxWidth().weight(1f),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          HeroCard(
            field = state.currentField,
            fieldIndex = state.selectedField,
            fieldCount = tournament.fieldCount,
            now = now,
            onPrevious = onPreviousField,
            onNext = onNextField,
            onToggle = onToggleCurrent,
            compact = true,
            modifier = Modifier.weight(1f).fillMaxHeight(),
          )
          FieldsList(
            tournament = tournament,
            fieldsWithTimer = fieldsWithTimer,
            selectedField = state.selectedField,
            now = now,
            onSelectField = onSelectField,
            modifier = Modifier.weight(1f).fillMaxHeight(),
          )
        }
        EndOfDayButton(
          enabled = tournament.hasActiveFields(now),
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
            onResetClick = { showResetDialog = true },
            resetEnabled = canReset,
            compact = dense,
          )
          HeroCard(
            field = state.currentField,
            fieldIndex = state.selectedField,
            fieldCount = tournament.fieldCount,
            now = now,
            onPrevious = onPreviousField,
            onNext = onNextField,
            onToggle = onToggleCurrent,
            dense = dense,
          )
          Spacer(Modifier.height(if (dense) 8.dp else 12.dp))
          FieldsList(
            tournament = tournament,
            fieldsWithTimer = fieldsWithTimer,
            selectedField = state.selectedField,
            now = now,
            onSelectField = onSelectField,
            modifier = Modifier.weight(1f),
          )
        }
        EndOfDayButton(
          enabled = tournament.hasActiveFields(now),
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
 * Capçalera: icona de l'app, nom, paperera de reinici de jornada i accés a la configuració (la roda
 * dentada obre el diàleg del nombre de camps, D-02).
 *
 * La paperera va immediatament a l'esquerra de la roda dentada (mateixa fila, alineació dreta) i
 * queda apagada quan no hi ha res a reiniciar ([resetEnabled]): així no sembla una acció morta i
 * no cal amagar-la ni afegir-hi text.
 */
@Composable
private fun Header(
  onSettingsClick: () -> Unit,
  onResetClick: () -> Unit,
  resetEnabled: Boolean,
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
    IconButton(
      onClick = onResetClick,
      enabled = resetEnabled,
      colors =
        IconButtonDefaults.iconButtonColors(
          contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
          disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        ),
    ) {
      Icon(
        painter = painterResource(R.drawable.ic_delete),
        contentDescription = stringResource(R.string.reset_day),
        modifier = Modifier.size(24.dp),
      )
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

/** Hero del camp actual: `‹ Camp N ›`, temps acumulat centrat i botó principal. */
@Composable
private fun HeroCard(
  field: FieldTimer,
  fieldIndex: Int,
  fieldCount: Int,
  now: Long,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
  dense: Boolean = false,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
  ) {
    if (compact) {
      CompactHero(
        field = field,
        fieldIndex = fieldIndex,
        fieldCount = fieldCount,
        now = now,
        onPrevious = onPrevious,
        onNext = onNext,
        onToggle = onToggle,
      )
    } else {
      FullHero(
        field = field,
        fieldIndex = fieldIndex,
        fieldCount = fieldCount,
        now = now,
        onPrevious = onPrevious,
        onNext = onNext,
        onToggle = onToggle,
        dense = dense,
      )
    }
  }
}

/**
 * Fila del títol de l'hero (D-03): `‹ Camp N ›`. Les fletxes comparteixen fila amb el títol, que
 * queda centrat; amb un sol camp s'amaguen (no deshabilitades: no han de semblar trencades).
 */
@Composable
private fun HeroTitleRow(
  fieldIndex: Int,
  fieldCount: Int,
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
    if (fieldCount > 1) {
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
      text = stringResource(R.string.camp, fieldIndex + 1),
      fontSize = titleSize,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
      textAlign = TextAlign.Center,
      maxLines = 1,
      modifier = Modifier.weight(1f),
    )
    if (fieldCount > 1) {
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
 * Hero complet (vertical): `‹ Camp N ›`, temps a 72 sp centrat i botó principal.
 *
 * Amb [dense] (pantalles baixes o font gran) baixa temps, tipografia i separacions: l'hero ha de
 * deixar almenys una fila visible de la llista de camps. És la mateixa jerarquia, més justa.
 */
@Composable
private fun FullHero(
  field: FieldTimer,
  fieldIndex: Int,
  fieldCount: Int,
  now: Long,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onToggle: () -> Unit,
  dense: Boolean = false,
) {
  val verticalPadding = when {
    dense -> 10.dp
    fieldCount == 1 -> 32.dp
    else -> 20.dp
  }
  val arrowSize = if (dense) 48.dp else 56.dp
  Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = verticalPadding)) {
    HeroTitleRow(
      fieldIndex = fieldIndex,
      fieldCount = fieldCount,
      titleSize = if (dense) 32.sp else 40.sp,
      arrowSize = arrowSize,
      iconSize = if (dense) 28.dp else 32.dp,
      onPrevious = onPrevious,
      onNext = onNext,
    )
    Spacer(Modifier.height(if (dense) 8.dp else 12.dp))
    TimerText(
      text = formatElapsed(field.elapsed(now)),
      fontSize = if (dense) 56.sp else 72.sp,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.fillMaxWidth(),
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(if (dense) 10.dp else 16.dp))
    Button(
      onClick = onToggle,
      modifier = Modifier.fillMaxWidth().height(if (dense) 56.dp else 64.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
      Icon(
        painter =
          painterResource(
            if (field.isRunning) R.drawable.ic_pause else R.drawable.ic_play
          ),
        contentDescription = null,
        modifier = Modifier.size(if (dense) 24.dp else 28.dp),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text = stringResource(if (field.isRunning) R.string.pause else R.string.start),
        fontSize = if (dense) 18.sp else 20.sp,
      )
    }
  }
}

/**
 * Hero compacte per a pantalles baixes (horitzontal): `‹ Camp N ›` a dalt, temps centrat i botó
 * principal a sota, perquè tot cap en ~300 dp d'alçada. Si encara no hi cabés, el propi hero fa
 * scroll (la llista té el seu, no n'està ni un dins de l'altre).
 */
@Composable
private fun CompactHero(
  field: FieldTimer,
  fieldIndex: Int,
  fieldCount: Int,
  now: Long,
  onPrevious: () -> Unit,
  onNext: () -> Unit,
  onToggle: () -> Unit,
) {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp)
  ) {
    HeroTitleRow(
      fieldIndex = fieldIndex,
      fieldCount = fieldCount,
      titleSize = 26.sp,
      arrowSize = 40.dp,
      iconSize = 24.dp,
      onPrevious = onPrevious,
      onNext = onNext,
    )
    Spacer(Modifier.height(4.dp))
    TimerText(
      text = formatElapsed(field.elapsed(now)),
      fontSize = 40.sp,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.fillMaxWidth(),
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(6.dp))
    Button(
      onClick = onToggle,
      modifier = Modifier.fillMaxWidth().height(56.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
      Icon(
        painter =
          painterResource(
            if (field.isRunning) R.drawable.ic_pause else R.drawable.ic_play
          ),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text = stringResource(if (field.isRunning) R.string.pause else R.string.start),
        fontSize = 18.sp,
        maxLines = 1,
      )
    }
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
 * Vista compacta dels camps amb temporitzador: tocar una fila selecciona aquell camp.
 *
 * L'ordre és sempre per número de camp i només s'hi llisten [fieldsWithTimer].
 */
@Composable
private fun FieldsList(
  tournament: Tournament,
  fieldsWithTimer: List<Int>,
  selectedField: Int,
  now: Long,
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
          selected = index == selectedField,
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
  selected: Boolean,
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
        .clickable(role = Role.Button, onClick = onClick)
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
