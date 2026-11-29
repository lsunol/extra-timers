package dev.lluissunol.extratimers.ui.timers

import androidx.annotation.DrawableRes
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lluissunol.extratimers.R
import dev.lluissunol.extratimers.domain.FieldTimer
import dev.lluissunol.extratimers.domain.Tournament
import dev.lluissunol.extratimers.domain.formatElapsed
import kotlin.math.roundToInt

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
    modifier = modifier,
  )
}

/**
 * Contingut de la pantalla principal amb l'instant [now] ja resolt.
 *
 * Jerarquia (spec de disseny §1): capçalera, hero del camp actual, vista compacta de tots els camps
 * i peu fix amb «Final de jornada». L'hero queda fix dalt; només la llista fa scroll.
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
  modifier: Modifier = Modifier,
) {
  var showEndDialog by rememberSaveable { mutableStateOf(false) }
  var showResetDialog by rememberSaveable { mutableStateOf(false) }
  var showFieldCountDialog by rememberSaveable { mutableStateOf(false) }

  val tournament = state.tournament
  val activeFields = tournament.activeFieldCount(now)
  // Aquesta pantalla només es mostra fora del compte enrere: n'hi ha prou amb els camps amb temps.
  val showReset = tournament.hasActiveFields(now)

  BoxWithConstraints(modifier = modifier.fillMaxSize().padding(16.dp)) {
    val landscape = maxWidth > maxHeight
    if (landscape) {
      Column(Modifier.fillMaxSize()) {
        Header(
          activeFields = activeFields,
          fieldCount = tournament.fieldCount,
          onFieldCountClick = { showFieldCountDialog = true },
          compact = true,
          onResetClick = if (showReset) ({ showResetDialog = true }) else null,
        )
        Spacer(Modifier.height(8.dp))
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
            selectedField = state.selectedField,
            now = now,
            onSelectField = onSelectField,
            modifier = Modifier.weight(1f).fillMaxHeight(),
          )
        }
        Spacer(Modifier.height(8.dp))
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
            activeFields = activeFields,
            fieldCount = tournament.fieldCount,
            onFieldCountClick = { showFieldCountDialog = true },
            compact = dense,
          )
          if (showReset) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
              TextButton(onClick = { showResetDialog = true }) {
                Text(
                  text = stringResource(R.string.reset_day),
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
            }
          }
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

  if (showFieldCountDialog) {
    FieldCountDialog(
      fieldCount = tournament.fieldCount,
      onDismiss = { showFieldCountDialog = false },
      onConfirm = { count ->
        showFieldCountDialog = false
        onFieldCountChange(count)
      },
    )
  }
}

/**
 * Capçalera: títol de l'app i comptador «Camps amb temps: n/N» (obre l'ajust de camps, D-02).
 *
 * En horitzontal ([compact], mida més justa) el reinici de jornada cap a la mateixa fila per no
 * gastar alçada; en vertical té la seva pròpia fila sota la capçalera.
 */
@Composable
private fun Header(
  activeFields: Int,
  fieldCount: Int,
  onFieldCountClick: () -> Unit,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
  onResetClick: (() -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth().heightIn(min = if (compact) 48.dp else 56.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = stringResource(R.string.app_name),
      style =
        if (compact) MaterialTheme.typography.titleMedium
        else MaterialTheme.typography.titleLarge,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      modifier = Modifier.weight(1f),
    )
    FieldsCounter(
      activeFields = activeFields,
      fieldCount = fieldCount,
      onClick = onFieldCountClick,
      compact = compact,
    )
    if (onResetClick != null) {
      TextButton(onClick = onResetClick) {
        Text(
          text = stringResource(R.string.reset_day),
          style = MaterialTheme.typography.bodyMedium,
        )
      }
    }
  }
}

/**
 * Comptador «Camps amb temps: n/N»: és l'únic accés a l'ajust del nombre de camps, així que la
 * semàntica diu què fa (no només el text visible, que no explica que sigui tocable).
 */
@Composable
private fun FieldsCounter(
  activeFields: Int,
  fieldCount: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  compact: Boolean = false,
) {
  val action = stringResource(R.string.fields_with_time_action, activeFields, fieldCount)
  Box(
    modifier =
      modifier
        .heightIn(min = 48.dp)
        .clip(RoundedCornerShape(8.dp))
        .clickable(role = Role.Button, onClick = onClick)
        // El text visible no diu que sigui un botó: es relleva per una descripció que diu què fa
        // sense perdre la informació del comptador.
        .clearAndSetSemantics { contentDescription = action }
        .padding(horizontal = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = stringResource(R.string.fields_with_time, activeFields, fieldCount),
      style =
        if (compact) MaterialTheme.typography.bodySmall
        else MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
    )
  }
}

/** Hero del camp actual: nom gran, estat, temps acumulat, fletxes i botó principal. */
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
 * Hero complet (vertical): camp gran, estat, temps a 72 sp, fletxes i botó principal.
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
    Text(
      text = stringResource(R.string.camp, fieldIndex + 1),
      fontSize = if (dense) 32.sp else 40.sp,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
    )
    Spacer(Modifier.height(if (dense) 6.dp else 8.dp))
    StatusPill(isRunning = field.isRunning)
    Spacer(Modifier.height(if (dense) 8.dp else 12.dp))
    TimerText(
      text = formatElapsed(field.elapsed(now)),
      fontSize = if (dense) 56.sp else 72.sp,
      color = MaterialTheme.colorScheme.onSurface,
    )
    if (fieldCount > 1) {
      Spacer(Modifier.height(if (dense) 6.dp else 8.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        ArrowButton(
          iconRes = R.drawable.ic_chevron_left,
          description = stringResource(R.string.previous_camp),
          onClick = onPrevious,
          buttonSize = arrowSize,
        )
        ArrowButton(
          iconRes = R.drawable.ic_chevron_right,
          description = stringResource(R.string.next_camp),
          onClick = onNext,
          buttonSize = arrowSize,
        )
      }
    }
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
 * Hero compacte per a pantalles baixes (horitzontal): títol i estat en una fila, temps a 44 sp i
 * fletxes + botó principal en una altra, perquè tot cap en ~360 dp d'alçada. Si encara no hi cabés,
 * el propi hero fa scroll (la llista té el seu, no n'està ni un dins de l'altre).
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
        .padding(horizontal = 16.dp, vertical = 10.dp)
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text(
        text = stringResource(R.string.camp, fieldIndex + 1),
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
      Spacer(Modifier.width(10.dp))
      StatusPill(isRunning = field.isRunning)
    }
    Spacer(Modifier.height(2.dp))
    TimerText(
      text = formatElapsed(field.elapsed(now)),
      fontSize = 44.sp,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
      if (fieldCount > 1) {
        ArrowButton(
          iconRes = R.drawable.ic_chevron_left,
          description = stringResource(R.string.previous_camp),
          onClick = onPrevious,
          buttonSize = 48.dp,
          iconSize = 28.dp,
        )
        Spacer(Modifier.width(8.dp))
        ArrowButton(
          iconRes = R.drawable.ic_chevron_right,
          description = stringResource(R.string.next_camp),
          onClick = onNext,
          buttonSize = 48.dp,
          iconSize = 28.dp,
        )
        Spacer(Modifier.width(12.dp))
      }
      Button(
        onClick = onToggle,
        modifier = Modifier.weight(1f).height(56.dp),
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
}

/** Pastilla d'estat: icona + text, amb fons sòlid (no només color) per a ple sol. */
@Composable
private fun StatusPill(isRunning: Boolean, modifier: Modifier = Modifier) {
  val container =
    if (isRunning) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.secondaryContainer
  val content =
    if (isRunning) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSecondaryContainer
  Surface(
    modifier = modifier.height(32.dp),
    shape = RoundedCornerShape(50),
    color = container,
    contentColor = content,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        painter = painterResource(if (isRunning) R.drawable.ic_pause else R.drawable.ic_play),
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = stringResource(if (isRunning) R.string.status_running else R.string.status_stopped),
        fontSize = 16.sp,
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

/** Vista compacta de tots els camps: tocar una fila selecciona aquell camp. */
@Composable
private fun FieldsList(
  tournament: Tournament,
  selectedField: Int,
  now: Long,
  onSelectField: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier) {
    // 12 camps: dues columnes només si hi ha prou amplada (spec de disseny §1).
    val columns = if (maxWidth >= 600.dp) 2 else 1
    LazyVerticalGrid(
      columns = GridCells.Fixed(columns),
      modifier = Modifier.fillMaxSize(),
      // Marge inferior: l'última fila no queda enganxada (ni tallada) pel peu.
      contentPadding = PaddingValues(bottom = 8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(tournament.fieldCount) { index ->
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

/** Diàleg per ajustar el nombre de camps (1..12, D-02). */
@Composable
private fun FieldCountDialog(
  fieldCount: Int,
  onDismiss: () -> Unit,
  onConfirm: (Int) -> Unit,
) {
  var selected by remember { mutableIntStateOf(fieldCount) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.field_count_title)) },
    text = {
      Column {
        Text(
          text = pluralStringResource(R.plurals.field_count_value, selected, selected),
          style = MaterialTheme.typography.bodyLarge,
        )
        Slider(
          value = selected.toFloat(),
          onValueChange = { selected = it.roundToInt() },
          valueRange = Tournament.MIN_FIELD_COUNT.toFloat()..Tournament.MAX_FIELD_COUNT.toFloat(),
          steps = Tournament.MAX_FIELD_COUNT - Tournament.MIN_FIELD_COUNT - 1,
        )
      }
    },
    confirmButton = {
      TextButton(onClick = { onConfirm(selected) }) {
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
