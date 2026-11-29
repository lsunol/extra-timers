package dev.lluissunol.extratimers.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dev.lluissunol.extratimers.MainActivity
import dev.lluissunol.extratimers.R
import dev.lluissunol.extratimers.data.SharedPreferencesTimersRepository
import dev.lluissunol.extratimers.data.TimersRepository
import dev.lluissunol.extratimers.domain.Countdown
import dev.lluissunol.extratimers.domain.Tournament
import dev.lluissunol.extratimers.domain.formatRemaining
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Servei en primer pla del compte enrere (D-05).
 *
 * Manté una notificació persistent i programa una **alarma exacta** per a cada `endsAt`; quan
 * l'alarma dispara, sona el xiulet amb el volum multimèdia (D-09). El servei no compta el temps:
 * llegeix les marques de temps del repositori i les converteix a alarmes, així que ni Doze ni la
 * mort del procés no el fan perdre el fil.
 *
 * Es pot aturar amb [stop]; en recrear-se ([START_STICKY]) reprograma les alarmes que falten.
 */
class CountdownService : Service() {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private lateinit var repository: TimersRepository
  private lateinit var alarmManager: AlarmManager
  private lateinit var notificationManager: NotificationManager

  private var notificationJob: Job? = null
  private var mediaPlayer: MediaPlayer? = null
  private var wakeLock: PowerManager.WakeLock? = null
  private var stopAfterWhistle = false

  override fun onCreate() {
    super.onCreate()
    repository = SharedPreferencesTimersRepository(applicationContext)
    alarmManager = getSystemService(AlarmManager::class.java)
    notificationManager = getSystemService(NotificationManager::class.java)
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_STOP -> {
        // Aturar el compte enrere: cancel·la les alarmes i plega.
        cancelAlarms()
        stopSelf(startId)
      }
      ACTION_RING -> {
        startForegroundNotification()
        ring(intent.getIntExtra(EXTRA_FIELD_INDEX, NO_FIELD), startId)
      }
      else -> {
        // ACTION_SYNC o recreació del servei (intent nul): reprograma segons el repositori.
        startForegroundNotification()
        sync(startId)
      }
    }
    return START_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    notificationJob?.cancel()
    scope.cancel()
    cancelAlarms()
    releaseWhistle()
    stopForeground(STOP_FOREGROUND_REMOVE)
    super.onDestroy()
  }

  /**
   * Sincronitza el servei amb el repositori: cancel·la les alarmes velles, programa les que falten
   * i actualitza la notificació. Si no queda cap camp en compte enrere, plega.
   *
   * No plega mentre sona el xiulet (l'últim camp acabat): tallar-lo seria tallar l'avís del final.
   */
  private fun sync(startId: Int) {
    val pending = pendingCountdowns()
    cancelAlarms()
    if (pending.isEmpty()) {
      if (isWhistlePlaying()) stopAfterWhistle = true else stopSelf(startId)
      return
    }
    pending.forEach { (fieldIndex, countdown) -> scheduleAlarm(fieldIndex, countdown.endsAt) }
    updateNotification()
    startNotificationLoop()
  }

  /** Camps que encara compten enrere, ordenats pel que acaba abans. */
  private fun pendingCountdowns(): List<Pair<Int, Countdown>> {
    val tournament = loadTournament()
    val now = SystemClock.elapsedRealtime()
    return tournament.countdowns
      .mapIndexedNotNull { index, countdown ->
        countdown?.takeIf { !it.finished(now) }?.let { index to it }
      }
      .sortedBy { it.second.endsAt }
  }

  private fun loadTournament(): Tournament = repository.load().snapshot.toTournament()

  /** Programa una alarma exacta per a l'instant [endsAt] (que ve de `elapsedRealtime`). */
  private fun scheduleAlarm(fieldIndex: Int, endsAt: Long) {
    val pendingIntent = ringPendingIntent(fieldIndex)
    val delayMs = (endsAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
    if (canScheduleExactAlarms()) {
      // setAlarmClock: exacta fins i tot en Doze i no limitada per la franja de `setExactAndAllowWhileIdle`.
      val triggerAtMillis = System.currentTimeMillis() + delayMs
      val alarmClockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, openAppPendingIntent())
      runCatching { alarmManager.setAlarmClock(alarmClockInfo, pendingIntent) }
        .onFailure { scheduleExactAndAllowWhileIdle(pendingIntent, endsAt) }
    } else {
      scheduleExactAndAllowWhileIdle(pendingIntent, endsAt)
    }
  }

  /**
   * Alternativa quan no es poden programar alarmes exactes de rellotge.
   *
   * A API 31–32 sense permís d'alarmes exactes, `setExactAndAllowWhileIdle` llança una excepció de
   * seguretat. En aquest cas s'usa `setAndAllowWhileIdle` (inexacta, no necessita permís): el xiulet
   * pot arribar uns minuts tard, però sona.
   */
  private fun scheduleExactAndAllowWhileIdle(pendingIntent: PendingIntent, endsAt: Long) {
    runCatching {
      alarmManager.setExactAndAllowWhileIdle(
        AlarmManager.ELAPSED_REALTIME_WAKEUP,
        endsAt,
        pendingIntent,
      )
    }
      .onFailure {
        runCatching {
          alarmManager.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            endsAt,
            pendingIntent,
          )
        }
      }
  }

  private fun canScheduleExactAlarms(): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

  /** Cancel·la totes les alarmes de camps (rangs 0..[Tournament.MAX_FIELD_COUNT]). */
  private fun cancelAlarms() {
    for (index in 0 until Tournament.MAX_FIELD_COUNT) {
      val pendingIntent =
        PendingIntent.getForegroundService(
          this,
          REQUEST_CODE_RING + index,
          ringIntent(index),
          PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: continue
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
    }
  }

  /**
   * Xiulet d'un camp que ha arribat a zero (D-05, D-09).
   *
   * Si dos camps acaben alhora, el xiulet no es reinicia: només actualitza la notificació. Quan
   * queden camps per acabar, la notificació ha de seguir canviant de títol: per això també s'hi
   * arrenca el bucle d'actualització (el servei pot néixer directament amb [ACTION_RING], sense cap
   * [ACTION_SYNC] previ que l'hagi engegat).
   */
  private fun ring(fieldIndex: Int, startId: Int) {
    val tournament = loadTournament()
    val now = SystemClock.elapsedRealtime()
    val countdown = tournament.countdowns.getOrNull(fieldIndex)
    if (countdown == null || !countdown.finished(now)) {
      // L'alarma no correspon a un compte enrere vigent (s'ha aturat, reiniciat o el rellotge de
      // paret ha canviat): no és cap final, es resincronitza i prou.
      sync(startId)
      return
    }
    playWhistle()
    notifyRing(fieldIndex)
    if (tournament.allFinished(now)) {
      // Quan tots han acabat, el servei plega després del xiulet (o ara mateix si no sona).
      if (isWhistlePlaying()) stopAfterWhistle = true else stopSelf(startId)
    } else {
      startNotificationLoop()
    }
  }

  private fun playWhistle() {
    if (isWhistlePlaying()) return
    releaseWhistle()
    val attributes =
      AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    val player =
      MediaPlayer.create(this, R.raw.whistle, attributes, AUDIO_SESSION_ID_GENERATE)
        ?: return
    player.setOnCompletionListener { onWhistleFinished() }
    player.setOnErrorListener { _, _, _ ->
      onWhistleFinished()
      true
    }
    mediaPlayer = player
    acquireWakeLock()
    player.start()
    vibrate()
  }

  private fun onWhistleFinished() {
    releaseWhistle()
    if (stopAfterWhistle) {
      stopAfterWhistle = false
      stopSelf()
    }
  }

  private fun isWhistlePlaying(): Boolean =
    runCatching { mediaPlayer?.isPlaying == true }.getOrDefault(false)

  private fun releaseWhistle() {
    mediaPlayer?.runCatching { release() }
    mediaPlayer = null
    wakeLock?.let { if (it.isHeld) it.release() }
    wakeLock = null
  }

  /** Manté la CPU desperta mentre sona el xiulet (el so sol no la desperta). */
  private fun acquireWakeLock() {
    val powerManager = getSystemService(PowerManager::class.java)
    wakeLock =
      powerManager
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
        .apply {
          setReferenceCounted(false)
          // Timeout de seguretat: si el xiulet s'encalla, la CPU no queda desperta per sempre.
          acquire(WAKE_LOCK_TIMEOUT_MS)
        }
  }

  private fun vibrate() {
    val vibrator = getSystemService(Vibrator::class.java) ?: return
    if (!vibrator.hasVibrator()) return
    vibrator.vibrate(VibrationEffect.createOneShot(VIBRATION_MS, VibrationEffect.DEFAULT_AMPLITUDE))
  }

  private fun startForegroundNotification() {
    val notification = buildNotification()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      ServiceCompat.startForeground(
        this,
        NOTIFICATION_ID,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
      )
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  /** Actualitza la notificació com a molt cada [UPDATE_INTERVAL_MS] (no cal cada segon). */
  private fun startNotificationLoop() {
    if (notificationJob?.isActive == true) return
    notificationJob =
      scope.launch {
        while (isActive) {
          delay(UPDATE_INTERVAL_MS)
          if (pendingCountdowns().isEmpty() && !isWhistlePlaying()) {
            stopSelf()
            return@launch
          }
          updateNotification()
        }
      }
  }

  private fun updateNotification() {
    runCatching {
      NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, buildNotification())
    }
  }

  private fun notifyRing(fieldIndex: Int) {
    runCatching {
      NotificationManagerCompat.from(this)
        .notify(NOTIFICATION_ID, buildNotification(ringField = fieldIndex))
    }
  }

  private fun buildNotification(ringField: Int? = null): Notification {
    val pending = pendingCountdowns()
    val title: String
    val text: String
    if (ringField != null) {
      title = getString(R.string.notification_field_finished, ringField + 1)
      text = resources.getQuantityString(R.plurals.notification_countdown_title, pending.size, pending.size)
    } else if (pending.isEmpty()) {
      title = getString(R.string.all_finished)
      text = ""
    } else {
      title = resources.getQuantityString(R.plurals.notification_countdown_title, pending.size, pending.size)
      val (fieldIndex, countdown) = pending.first()
      text =
        getString(
          R.string.notification_next,
          getString(R.string.camp, fieldIndex + 1),
          formatRemaining(countdown.remaining(SystemClock.elapsedRealtime())),
        )
    }
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_stat_timer)
      .setContentTitle(title)
      .setContentText(text)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setShowWhen(false)
      .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
      .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
      .setContentIntent(openAppPendingIntent())
      .build()
  }

  private fun createNotificationChannel() {
    val channel =
      NotificationChannel(
        CHANNEL_ID,
        getString(R.string.notification_channel_countdown),
        NotificationManager.IMPORTANCE_LOW,
      )
        .apply {
          description = getString(R.string.notification_channel_countdown_description)
          setSound(null, null)
          enableVibration(false)
          setShowBadge(false)
        }
    notificationManager.createNotificationChannel(channel)
  }

  private fun ringIntent(fieldIndex: Int): Intent =
    Intent(this, CountdownService::class.java)
      .setAction(ACTION_RING)
      .putExtra(EXTRA_FIELD_INDEX, fieldIndex)

  private fun ringPendingIntent(fieldIndex: Int): PendingIntent =
    PendingIntent.getForegroundService(
      this,
      REQUEST_CODE_RING + fieldIndex,
      ringIntent(fieldIndex),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

  private fun openAppPendingIntent(): PendingIntent =
    PendingIntent.getActivity(
      this,
      REQUEST_CODE_OPEN,
      Intent(this, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

  companion object {
    private const val ACTION_SYNC = "dev.lluissunol.extratimers.action.SYNC"
    private const val ACTION_RING = "dev.lluissunol.extratimers.action.RING"
    private const val ACTION_STOP = "dev.lluissunol.extratimers.action.STOP"
    private const val EXTRA_FIELD_INDEX = "fieldIndex"
    private const val NO_FIELD = -1

    private const val CHANNEL_ID = "countdown"
    private const val NOTIFICATION_ID = 1
    private const val REQUEST_CODE_RING = 1_000
    private const val REQUEST_CODE_OPEN = 2_000
    private const val UPDATE_INTERVAL_MS = 5_000L
    private const val VIBRATION_MS = 200L
    private const val WAKE_LOCK_TIMEOUT_MS = 10_000L
    private const val AUDIO_SESSION_ID_GENERATE = 0
    private const val WAKE_LOCK_TAG = "ExtraTimers:whistle"

    /**
     * Arrenca (o reprograma) el servei amb l'estat actual del repositori.
     *
     * S'ha de cridar amb l'activitat en primer pla: és l'única manera permesa d'arrencar un servei
     * en primer pla des de l'app.
     */
    fun start(context: Context) {
      ContextCompat.startForegroundService(
        context,
        Intent(context, CountdownService::class.java).setAction(ACTION_SYNC),
      )
    }

    /** Atura el servei i cancel·la les alarmes pendents. */
    fun stop(context: Context) {
      context.startService(Intent(context, CountdownService::class.java).setAction(ACTION_STOP))
    }
  }
}
