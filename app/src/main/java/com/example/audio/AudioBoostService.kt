package com.example.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.DeviceAudioProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class AudioBoostService : Service() {

    private var observationJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val runtime = ClearBoostRuntime.getInstance(applicationContext)

        when (intent?.action) {
            ACTION_TURN_OFF -> {
                runtime.scope.launch {
                    runtime.repository.setBoostEnabled(false)
                    stopForegroundAndSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_RESET_SAFE -> {
                runtime.scope.launch {
                    runtime.resetToSafe()
                }
            }
        }

        startForegroundSafely(
            deviceName = runtime.deviceMonitor.snapshot.value.activeDevice.displayName,
            boostPercent = runtime.currentComputedProfile.value.effectiveBoostPercent,
            presetLabel = "Clean DSP"
        )

        observeStateForNotification(runtime)
        return START_STICKY
    }

    private fun observeStateForNotification(runtime: ClearBoostRuntime) {
        if (observationJob != null) return
        observationJob = runtime.scope.launch {
            combine(
                runtime.deviceMonitor.snapshot,
                runtime.repository.stateFlow,
                runtime.manualOutputOverride
            ) { hardware, stored, manualOverride ->
                Triple(hardware, stored, manualOverride)
            }.collect { (hardware, stored, manualOverride) ->
                if (!stored.boostEnabled) {
                    stopForegroundAndSelf()
                    return@collect
                }
                val profile = runtime.resolveEffectiveProfile(
                    detectedDevice = hardware.activeDevice,
                    manualOverride = manualOverride,
                    storedProfiles = stored.profiles
                )
                val notification = buildNotification(
                    deviceName = profile.deviceName,
                    boostPercent = profile.boostPercent,
                    presetLabel = profile.preset.label,
                    cautionMode = profile.boostPercent > DeviceAudioProfile.SAFE_BOOST_MAX
                )
                val manager = getSystemService(NotificationManager::class.java)
                manager?.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun startForegroundSafely(
        deviceName: String,
        boostPercent: Int,
        presetLabel: String
    ) {
        val notification = buildNotification(
            deviceName = deviceName,
            boostPercent = boostPercent,
            presetLabel = presetLabel,
            cautionMode = boostPercent > DeviceAudioProfile.SAFE_BOOST_MAX
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundAndSelf() {
        observationJob?.cancel()
        observationJob = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(
        deviceName: String,
        boostPercent: Int,
        presetLabel: String,
        cautionMode: Boolean
    ): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val turnOffIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, AudioBoostService::class.java).apply { action = ACTION_TURN_OFF },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resetSafeIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, AudioBoostService::class.java).apply { action = ACTION_RESET_SAFE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val modeSuffix = if (cautionMode) " · Caution Limiter" else " · Safe Mode"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clearboost)
            .setContentTitle("ClearBoost Active (+$boostPercent%)")
            .setContentText("$deviceName · $presetLabel$modeSuffix")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.action_reset_safe), resetSafeIntent)
            .addAction(0, getString(R.string.action_turn_off), turnOffIntent)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        observationJob?.cancel()
        observationJob = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "clearboost_dsp_channel"
        private const val NOTIFICATION_ID = 1042
        private const val ACTION_TURN_OFF = "com.example.action.TURN_OFF_BOOST"
        private const val ACTION_RESET_SAFE = "com.example.action.RESET_SAFE_BOOST"

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, AudioBoostService::class.java)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AudioBoostService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}
