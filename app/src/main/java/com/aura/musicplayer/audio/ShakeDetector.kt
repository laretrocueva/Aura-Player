package com.aura.musicplayer.audio

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

/**
 * Low-battery Accelerometer Shake-to-Skip controller with adjustable sensitivity and anti-double-trigger cooldown.
 */
class ShakeDetector(
    context: Context,
    private val onShake: () -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var registered = false
    private var lastTriggerMs = 0L

    // Sensitivity 0.0f (gentle) .. 1.0f (firm) -> maps to g-force threshold 1.8G .. 3.4G
    @Volatile
    var sensitivity: Float = 0.5f

    fun setEnabled(enabled: Boolean) {
        if (enabled && !registered && accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
            registered = true
        } else if (!enabled && registered) {
            sensorManager.unregisterListener(this)
            registered = false
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val gx = event.values[0] / SensorManager.GRAVITY_EARTH
        val gy = event.values[1] / SensorManager.GRAVITY_EARTH
        val gz = event.values[2] / SensorManager.GRAVITY_EARTH
        val gForce = sqrt(gx * gx + gy * gy + gz * gz)

        val threshold = 3.3f - (sensitivity.coerceIn(0f, 1f) * 1.45f)
        val now = System.currentTimeMillis()
        if (gForce > threshold && now - lastTriggerMs > 1250L) {
            lastTriggerMs = now
            onShake()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    fun release() {
        setEnabled(false)
    }
}
