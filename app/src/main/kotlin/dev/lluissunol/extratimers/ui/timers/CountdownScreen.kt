package dev.lluissunol.extratimers.ui.timers

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.lluissunol.extratimers.R
import dev.lluissunol.extratimers.domain.Tournament
import dev.lluissunol.extratimers.domain.formatRemaining

/**
 * Pantalla de compte enrere (D-04, D-05).
 *
 * Versió amb estat propi: manté la pantalla encesa mentre dura, fa que el gest de retorn equivalgui
 * al botó del peu i n'hi ha prou amb un ticker (un de sol per pantalla). El dibuix viu a
 * [CountdownContent], que és el que proven els tests de Compose.
 */
@Composable
fun CountdownScreen(
  state: TimersUiState,
  onStopCountdown: () -> Unit,
  onNewDay: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val now = rememberTickerNow(active = !state.tournament.allFinished(SystemClock.elapsedRealtime()))
  CountdownContent(
    state = state,
    now = now,
    onStopCountdown = onStopCountdown,
    onNewDay = onNewDay,
    modifier = modifier,
  )
}

/**
 * Contingut de la pantalla de compte enrere amb l'instant [now] ja resolt.
 *
 * Jerarquia (spec de disseny §2): llista ordenada pel que acaba abans i peu fix. Sense capçalera ni
 * avisos: el que cal saber (quina li queda, qui ha acabat) ja és a cada fila.
 *
 * Quan els camps han acabat, el peu passa a «Nova jornada» i posa la jornada a zero (tornant a
 * l'estat inicial de la pantalla principal); el gest de retorn fa la mateixa acció que el botó.
 *
 * A sota del peu hi ha «Eliminar tots els cronos» (vermell ple, D-17): sortir de la ronda sense
 * esperar que s'acabi, posant tota la jornada a zero. Demana confirmació perquè és destructiu i el
 * botó és a tocar del peu.
 */
@Composable
internal fun CountdownContent(
  state: TimersUiState,
  now: Long,
  onStopCountdown: () -> Unit,
  onNewDay: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tournament = state.tournament
  val rows = tournament.countdownRows(now)
  val finished = tournament.allFinished(now)
  val finishedCount = rows.count { it.finished }

  // La llista no ha de seguir un camp que baixa al final quan acaba (D-04: baixa, no desapareix):
  // si es deixés ancorada a la fila, els camps que encara compten podrien quedar fora de vista.
  // Per això la llista no té `key` i, a cada canvi d'acabats, es torna a dalt (el que acaba abans).
  val listState = rememberLazyListState()
  LaunchedEffect(finishedCount) {
    if (finishedCount > 0) listState.scrollToItem(0)
  }

  // D-05: mentre dura el compte enrere la pantalla no s'apaga sola; si l'usuari l'apaga, el servei
  // en primer pla continua i el xiulet sona igualment.
  val view = LocalView.current
  DisposableEffect(view, finished) {
    view.keepScreenOn = !finished
    onDispose { view.keepScreenOn = false }
  }

  // El gest de retorn del sistema equival al botó visible (aturar o començar una jornada nova).
  BackHandler { if (finished) onNewDay() else onStopCountdown() }

  var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

  Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(rows) { row ->
        CountdownRow(
          row = row,
          fieldCount = tournament.fieldCount,
          highlighted = !finished && rows.isNotEmpty() && row == rows.first(),
        )
      }
    }
    Spacer(Modifier.height(12.dp))
    BottomButton(
      finished = finished,
      onStopCountdown = onStopCountdown,
      onNewDay = onNewDay,
    )
    // Amb tots els camps acabats el peu ja és «Nova jornada»: dos botons per al mateix sobrarien.
    if (!finished) {
      Spacer(Modifier.height(8.dp))
      Button(
        onClick = { showDeleteDialog = true },
        modifier = Modifier.fillMaxWidth().height(56.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
      ) {
        Icon(
          painter = painterResource(R.drawable.ic_delete),
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(text = stringResource(R.string.delete_all_timers), fontSize = 18.sp)
      }
    }
  }

  if (showDeleteDialog) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text(stringResource(R.string.confirm_delete_all_title)) },
      text = { Text(stringResource(R.string.confirm_delete_all_message)) },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteDialog = false
            onNewDay()
          },
          colors =
            ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
          Text(stringResource(R.string.delete))
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) {
          Text(stringResource(R.string.cancel))
        }
      },
    )
  }
}

/**
 * Fila de la llista de compte enrere.
 *
 * El número de camp és el més gran de la fila (32 sp, mínim 56 dp d'amplada) per trobar-lo de
 * seguida; el temps restant va a la dreta. La primera fila (la que acaba abans) es destaca amb
 * `primaryContainer` i el seu text en `onPrimaryContainer` per mantenir el contrast.
 */
@Composable
private fun CountdownRow(
  row: Tournament.Row,
  fieldCount: Int,
  highlighted: Boolean,
  modifier: Modifier = Modifier,
) {
  val container =
    when {
      highlighted -> MaterialTheme.colorScheme.primaryContainer
      row.finished -> MaterialTheme.colorScheme.surfaceContainer
      else -> MaterialTheme.colorScheme.surface
    }
  val content =
    if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onSurface
  val height = if (fieldCount >= 12) 64.dp else 72.dp
  val timeSize = if (fieldCount == 1) 48.sp else 40.sp
  // Lectura d'un sol cop i amb context: el número sol diria «3» i el temps, «01:12».
  val description =
    if (row.finished) {
      stringResource(R.string.countdown_row_finished, row.fieldIndex + 1)
    } else {
      stringResource(
        R.string.countdown_row_remaining,
        row.fieldIndex + 1,
        formatRemaining(row.remainingMs),
      )
    }

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(height)
        .clip(RoundedCornerShape(12.dp))
        .background(container)
        .semantics(mergeDescendants = true) { contentDescription = description }
        .padding(horizontal = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = (row.fieldIndex + 1).toString(),
      fontSize = 32.sp,
      fontWeight = FontWeight.Bold,
      color = content,
      maxLines = 1,
      modifier = Modifier.widthIn(min = 56.dp),
    )
    Spacer(Modifier.weight(1f))
    if (row.finished) {
      Icon(
        painter = painterResource(R.drawable.ic_check),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(24.dp),
      )
      Spacer(Modifier.width(4.dp))
      Text(
        text = stringResource(R.string.status_finished),
        fontSize = 16.sp,
        color = content,
      )
      Spacer(Modifier.width(12.dp))
    }
    TimerText(
      text = formatRemaining(row.remainingMs),
      fontSize = timeSize,
      color = content,
    )
  }
}

/** Peu fix: «Atura compte enrere» o, quan tots han acabat, «Nova jornada» (posa tot a zero). */
@Composable
private fun BottomButton(
  finished: Boolean,
  onStopCountdown: () -> Unit,
  onNewDay: () -> Unit,
  modifier: Modifier = Modifier,
) {
  OutlinedButton(
    onClick = if (finished) onNewDay else onStopCountdown,
    modifier = modifier.fillMaxWidth().height(56.dp),
    colors =
      ButtonDefaults.outlinedButtonColors(
        contentColor =
          if (finished) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
      ),
  ) {
    Icon(
      painter = painterResource(if (finished) R.drawable.ic_restart else R.drawable.ic_pause),
      contentDescription = null,
      modifier = Modifier.size(20.dp),
    )
    Spacer(Modifier.width(8.dp))
    Text(
      text = stringResource(if (finished) R.string.new_day else R.string.stop_countdown),
      fontSize = 18.sp,
    )
  }
}
