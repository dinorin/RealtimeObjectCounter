package com.dinorin.realtimeobjectcounter

import android.app.Application
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.lifecycle.AndroidViewModel
import com.dinorin.realtimeobjectcounter.data.DetectedObject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainViewModel(app: Application) : AndroidViewModel(app) {

    companion object {
        private const val TAG = "MainViewModel"
    }

    private val _detectedObjects = MutableStateFlow<List<DetectedObject>>(emptyList())
    val detectedObjects: StateFlow<List<DetectedObject>> = _detectedObjects.asStateFlow()

    private val _isDetecting = MutableStateFlow(false)
    val isDetecting: StateFlow<Boolean> = _isDetecting.asStateFlow()

    private val _fps = MutableStateFlow(0)
    val fps: StateFlow<Int> = _fps.asStateFlow()

    private val _lensFacing = MutableStateFlow(CameraSelector.LENS_FACING_BACK)
    val lensFacing: StateFlow<Int> = _lensFacing.asStateFlow()

    private var detectorInstance: ObjectDetector? = null
    private val detector: ObjectDetector
        get() {
            if (detectorInstance == null) {
                Log.i(TAG, "Creating ObjectDetector…")
                detectorInstance = ObjectDetector(getApplication())
                Log.i(TAG, "ObjectDetector created OK")
            }
            return detectorInstance!!
        }

    private var lastFpsTime  = System.currentTimeMillis()
    private var frameCounter = 0

    // ── Analyzer ──────────────────────────────────────────────────────────────

    val analyzer = ImageAnalysis.Analyzer { imageProxy ->
        if (!_isDetecting.value) {
            imageProxy.close()
            return@Analyzer
        }
        try {
            Log.d(TAG, "frame received — format=${imageProxy.format}  ${imageProxy.width}x${imageProxy.height}  rotation=${imageProxy.imageInfo.rotationDegrees}")

            val bmp      = imageProxy.toBitmap()
            Log.d(TAG, "toBitmap() OK — ${bmp.width}x${bmp.height}  config=${bmp.config}")

            val rotation = imageProxy.imageInfo.rotationDegrees
            val results  = detector.detect(bmp, rotation)

            _detectedObjects.value = results
            tickFps()

            Log.d(TAG, "frame done — ${results.size} objects  fps=${_fps.value}")
        } catch (e: Exception) {
            Log.e(TAG, "analyzer CRASHED: ${e::class.simpleName}: ${e.message}", e)
        } finally {
            imageProxy.close()
        }
    }

    // ── Actions ───────────────────────────────────────────────────────────────

    fun toggleDetection() {
        val next = !_isDetecting.value
        Log.i(TAG, "toggleDetection() → isDetecting=$next")
        _isDetecting.value = next
        if (!next) {
            _detectedObjects.value = emptyList()
            _fps.value      = 0
            frameCounter    = 0
            lastFpsTime     = System.currentTimeMillis()
        }
    }

    fun flipCamera() {
        val next = if (_lensFacing.value == CameraSelector.LENS_FACING_BACK)
            CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
        Log.i(TAG, "flipCamera() → lensFacing=$next")
        _lensFacing.value = next
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun tickFps() {
        frameCounter++
        val now = System.currentTimeMillis()
        if (now - lastFpsTime >= 1_000L) {
            _fps.value   = frameCounter
            frameCounter = 0
            lastFpsTime  = now
        }
    }

    override fun onCleared() {
        super.onCleared()
        Log.i(TAG, "onCleared()")
        detectorInstance?.close()
    }
}
