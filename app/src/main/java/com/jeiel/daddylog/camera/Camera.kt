package com.jeiel.daddylog.camera

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.util.Log
import android.util.Rational
import android.view.Surface
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.jeiel.daddylog.data.Gravity
import com.jeiel.daddylog.domain.Light
import com.jeiel.daddylog.domain.Tilt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.concurrent.Executors

/** 카메라 하나를 켜고, 기울기와 밝기를 재고, 찍는다. 화면이 사라지면 [close]한다. */
class Camera(private val context: Context) : SensorEventListener {
    enum class State { STARTING, READY, FAILED }

    private val sensors = context.getSystemService(SensorManager::class.java)
    private val analysis = Executors.newSingleThreadExecutor()
    private var provider: ProcessCameraProvider? = null
    private var capture: ImageCapture? = null
    private var closed = false

    val state = MutableStateFlow(State.STARTING)

    /** 지금 켜진 렌즈가 앞쪽인지. 바란 렌즈가 없는 기기에서는 다른 쪽을 켠다. */
    val isFront = MutableStateFlow(false)
    private val gravityFlow = MutableStateFlow<Gravity?>(null)
    val gravity: StateFlow<Gravity?> = gravityFlow
    private val lightFlow = MutableStateFlow<Float?>(null)
    val light: StateFlow<Float?> = lightFlow

    @Volatile private var exposure = 0L
    @Volatile private var iso = 0
    private var smoothed = FloatArray(3)

    init {
        // 중력 센서가 없는 기기는 가속도계를 부드럽게 만들어 쓴다. 둘 다 없으면 기울기를 맞추지 않을 뿐이다.
        (sensors.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER))
            ?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val keep = if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) 0.8f else 0f
        for (i in 0..2) smoothed[i] = keep * smoothed[i] + (1 - keep) * event.values[i]
        gravityFlow.value = Tilt.normalized(smoothed[0], smoothed[1], smoothed[2])
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    fun start(owner: LifecycleOwner, view: PreviewView, front: Boolean) {
        state.value = State.STARTING
        lightFlow.value = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (closed) return@addListener
            try {
                bind(future.get().also { provider = it }, owner, view, front)
                state.value = State.READY
            } catch (e: Exception) {
                Log.e(TAG, "카메라를 켜지 못함", e)
                state.value = State.FAILED
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bind(provider: ProcessCameraProvider, owner: LifecycleOwner, view: PreviewView, front: Boolean) {
        val wanted = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val other = if (front) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
        val selector = if (provider.hasCamera(wanted)) wanted else other
        isFront.value = selector == CameraSelector.DEFAULT_FRONT_CAMERA
        // 화면에 보이는 것과 찍히는 것이 같아야 지난 사진에 맞출 수 있다. 모두 3:4로 둔다.
        val shape = ResolutionSelector.Builder().setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO)).build()
        val preview = Preview.Builder().setResolutionSelector(shape).setTargetRotation(Surface.ROTATION_0).also(::watchExposure).build()
        val shot = ImageCapture.Builder().setResolutionSelector(shape).setTargetRotation(Surface.ROTATION_0).setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setFlashMode(ImageCapture.FLASH_MODE_OFF).build()
        val meter = ImageAnalysis.Builder().setResolutionSelector(shape).setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
        meter.setAnalyzer(analysis) { image ->
            image.use {
                val plane = it.planes[0]
                val buffer = plane.buffer
                var sum = 0L
                var n = 0
                for (row in 0 until it.height step 16) for (column in 0 until it.width step 16) {
                    sum += buffer.get(row * plane.rowStride + column * plane.pixelStride).toInt() and 0xFF
                    n++
                }
                if (n > 0) Light.of(sum.toFloat() / n, exposure, iso)?.let { now -> lightFlow.value = lightFlow.value?.let { old -> old * 0.8f + now * 0.2f } ?: now }
            }
        }
        provider.unbindAll()
        val group = UseCaseGroup.Builder().setViewPort(ViewPort.Builder(Rational(3, 4), Surface.ROTATION_0).build())
            .addUseCase(preview).addUseCase(shot).addUseCase(meter).build()
        provider.bindToLifecycle(owner, selector, group)
        preview.surfaceProvider = view.surfaceProvider
        capture = shot
    }

    /** 자동 노출이 화면 밝기를 늘 비슷하게 맞추므로, 노출 시간과 감도를 알아야 방이 어두워진 것을 안다. */
    @androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
    private fun watchExposure(builder: Preview.Builder) {
        Camera2Interop.Extender(builder).setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
            override fun onCaptureCompleted(session: CameraCaptureSession, request: CaptureRequest, result: TotalCaptureResult) {
                exposure = result.get(CaptureResult.SENSOR_EXPOSURE_TIME) ?: 0L
                iso = result.get(CaptureResult.SENSOR_SENSITIVITY) ?: 0
            }
        })
    }

    fun shoot(file: File, done: (Boolean) -> Unit) {
        val shot = capture ?: return done(false)
        shot.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(output: ImageCapture.OutputFileResults) { if (!closed) done(true) }
            override fun onError(e: ImageCaptureException) {
                Log.e(TAG, "찍지 못함", e)
                if (!closed) done(false)
            }
        })
    }

    fun close() {
        closed = true
        sensors.unregisterListener(this)
        provider?.unbindAll()
        analysis.shutdown()
    }

    private companion object { const val TAG = "Camera" }
}
