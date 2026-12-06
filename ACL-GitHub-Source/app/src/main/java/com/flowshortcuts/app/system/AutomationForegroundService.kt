package com.flowshortcuts.app.system

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.flowshortcuts.app.FlowShortcutsApp
import com.flowshortcuts.app.R
import com.flowshortcuts.app.domain.model.RingerModeType
import com.flowshortcuts.app.domain.model.ScreenEventType
import com.flowshortcuts.app.domain.model.TriggerConfig
import com.flowshortcuts.app.domain.model.VolumeStream
import com.flowshortcuts.app.ui.MainActivity
import kotlin.math.roundToInt
import kotlin.math.sqrt

class AutomationForegroundService : Service() {

    private var wifiCallback: ConnectivityManager.NetworkCallback? = null
    private var cellularCallback: ConnectivityManager.NetworkCallback? = null
    private var volumeObserver: ContentObserver? = null
    private var shakeListener: SensorEventListener? = null

    private val dynamicReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context, intent: Intent) {
            val coordinator = FlowShortcutsApp.instance.automationCoordinator
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    if (level >= 0 && scale > 0) {
                        coordinator.handleBatteryChanged((level * 100) / scale)
                    }
                }
                Intent.ACTION_POWER_CONNECTED -> coordinator.handlePowerConnected(true)
                Intent.ACTION_POWER_DISCONNECTED -> coordinator.handlePowerConnected(false)
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val name = runCatching { device?.name }.getOrNull().orEmpty()
                    val addr = runCatching { device?.address }.getOrNull().orEmpty()
                    coordinator.handleBluetoothChanged(name, addr, true)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val device = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    val name = runCatching { device?.name }.getOrNull().orEmpty()
                    val addr = runCatching { device?.address }.getOrNull().orEmpty()
                    coordinator.handleBluetoothChanged(name, addr, false)
                }
                ACTION_VOLUME_CHANGED -> {
                    val streamType = intent.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1)
                    dispatchVolumeStream(streamType)
                }
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val modeInt = intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, AudioManager.RINGER_MODE_NORMAL)
                    val mode = when (modeInt) {
                        AudioManager.RINGER_MODE_SILENT -> RingerModeType.SILENT
                        AudioManager.RINGER_MODE_VIBRATE -> RingerModeType.VIBRATE
                        else -> RingerModeType.NORMAL
                    }
                    coordinator.handleRingerModeChanged(mode)
                }
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    val dndOn = nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
                    coordinator.handleDndChanged(dndOn)
                }
                Intent.ACTION_HEADSET_PLUG -> {
                    val state = intent.getIntExtra("state", -1)
                    if (state == 0 || state == 1) {
                        coordinator.handleHeadsetChanged(state == 1)
                    }
                }
                Intent.ACTION_SCREEN_ON -> coordinator.handleScreenEvent(ScreenEventType.SCREEN_ON)
                Intent.ACTION_SCREEN_OFF -> coordinator.handleScreenEvent(ScreenEventType.SCREEN_OFF)
                Intent.ACTION_USER_PRESENT -> coordinator.handleScreenEvent(ScreenEventType.USER_UNLOCKED)
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                    val enabled = intent.getBooleanExtra("state", false)
                    coordinator.handleAirplaneModeChanged(enabled)
                }
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
                    coordinator.handlePowerSaverChanged(pm.isPowerSaveMode)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        startForegroundNotification()
        registerDynamicReceivers()
        registerVolumeObserver()
        registerNetworkCallbacks()
        syncShakeSensor()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        syncShakeSensor()
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(dynamicReceiver) }
        volumeObserver?.let { runCatching { contentResolver.unregisterContentObserver(it) } }
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        wifiCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        cellularCallback?.let { runCatching { cm.unregisterNetworkCallback(it) } }
        shakeListener?.let {
            val sm = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            runCatching { sm?.unregisterListener(it) }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "automation_service"
        if (nm.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId,
                getString(R.string.channel_automation_service),
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_shortcut_bolt)
            .setContentTitle(getString(R.string.fgs_notification_title))
            .setContentText(getString(R.string.fgs_notification_text))
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun registerDynamicReceivers() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(ACTION_VOLUME_CHANGED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            dynamicReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    private fun registerVolumeObserver() {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                dispatchVolumeStream(AudioManager.STREAM_MUSIC)
                dispatchVolumeStream(AudioManager.STREAM_RING)
                dispatchVolumeStream(AudioManager.STREAM_ALARM)
                dispatchVolumeStream(AudioManager.STREAM_NOTIFICATION)
            }
        }
        volumeObserver = observer
        runCatching {
            contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        }
    }

    private fun dispatchVolumeStream(streamType: Int) {
        val streamEnum = when (streamType) {
            AudioManager.STREAM_MUSIC -> VolumeStream.MEDIA
            AudioManager.STREAM_RING -> VolumeStream.RING
            AudioManager.STREAM_ALARM -> VolumeStream.ALARM
            AudioManager.STREAM_NOTIFICATION -> VolumeStream.NOTIFICATION
            else -> return
        }
        val audio = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(streamType).coerceAtLeast(1)
        val cur = audio.getStreamVolume(streamType)
        val pct = ((cur.toFloat() / max) * 100f).roundToInt().coerceIn(0, 100)
        FlowShortcutsApp.instance.automationCoordinator.handleVolumeChanged(streamEnum, pct)
    }

    private fun registerNetworkCallbacks() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        val wifiReq = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        val wifiCb = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                    val wifiInfo = networkCapabilities.transportInfo as? WifiInfo
                    val ssid = SystemIntegrationHelper.cleanSsid(wifiInfo?.ssid)
                    FlowShortcutsApp.instance.automationCoordinator.handleWifiChanged(true, ssid)
                }

                override fun onAvailable(network: Network) {
                    val ssid = SystemIntegrationHelper.getCurrentWifiSsid(this@AutomationForegroundService)
                    FlowShortcutsApp.instance.automationCoordinator.handleWifiChanged(true, ssid)
                }

                override fun onLost(network: Network) {
                    FlowShortcutsApp.instance.automationCoordinator.handleWifiChanged(false, "")
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val ssid = SystemIntegrationHelper.getCurrentWifiSsid(this@AutomationForegroundService)
                    FlowShortcutsApp.instance.automationCoordinator.handleWifiChanged(true, ssid)
                }

                override fun onLost(network: Network) {
                    FlowShortcutsApp.instance.automationCoordinator.handleWifiChanged(false, "")
                }
            }
        }
        wifiCallback = wifiCb
        runCatching { cm.registerNetworkCallback(wifiReq, wifiCb) }

        val cellReq = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
            .build()
        val cellCb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                FlowShortcutsApp.instance.automationCoordinator.handleMobileDataChanged(true)
            }

            override fun onLost(network: Network) {
                FlowShortcutsApp.instance.automationCoordinator.handleMobileDataChanged(false)
            }
        }
        cellularCallback = cellCb
        runCatching { cm.registerNetworkCallback(cellReq, cellCb) }
    }

    private fun syncShakeSensor() {
        val shakeRules = FlowShortcutsApp.instance.repository.automations.value
            .filter { it.enabled && it.trigger is TriggerConfig.ShakeGesture }
        val sm = getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return

        if (shakeRules.isEmpty()) {
            shakeListener?.let {
                runCatching { sm.unregisterListener(it) }
                shakeListener = null
            }
            return
        }

        if (shakeListener != null) return
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        val threshold = (shakeRules.minOfOrNull {
            (it.trigger as TriggerConfig.ShakeGesture).sensitivity
        } ?: 15).toFloat().coerceIn(8f, 35f)

        val listener = object : SensorEventListener {
            private var lastShakeAt = 0L

            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val gForce = sqrt((x * x + y * y + z * z).toDouble()).toFloat() - SensorManager.GRAVITY_EARTH
                if (gForce > threshold) {
                    val now = System.currentTimeMillis()
                    if (now - lastShakeAt > 1800L) {
                        lastShakeAt = now
                        FlowShortcutsApp.instance.automationCoordinator.handleShakeDetected()
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        shakeListener = listener
        runCatching { sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI) }
    }

    companion object {
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"

        fun start(context: Context) {
            val intent = Intent(context, AutomationForegroundService::class.java)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, AutomationForegroundService::class.java)
            runCatching { context.stopService(intent) }
        }
    }
}
