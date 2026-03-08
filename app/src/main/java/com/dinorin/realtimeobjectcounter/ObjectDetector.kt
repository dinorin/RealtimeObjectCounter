package com.dinorin.realtimeobjectcounter

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.util.Log
import com.dinorin.realtimeobjectcounter.data.DetectedObject
import com.dinorin.realtimeobjectcounter.ui.theme.DetectionColors
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ObjectDetector(context: Context) : AutoCloseable {

    companion object {
        const val TAG         = "ObjDetector"
        private const val MODEL_FILE  = "Yolo-v8-Detection.tflite"
        private const val CONF_THRESH = 0.30f
        private const val IOU_THRESH  = 0.45f
        private const val MAX_RESULTS = 25
        private const val NUM_CLASSES = 80
    }

    private val interpreter: Interpreter

    private val inputW: Int
    private val inputH: Int
    private val isNCHW: Boolean

    private val outputCount: Int
    private val isTwoOutput: Boolean
    private val isTransposed: Boolean
    private val numBoxes: Int
    private val numAttrs: Int

    init {
        Log.i(TAG, "=== ObjectDetector init ===")
        Log.i(TAG, "Opening asset: $MODEL_FILE")

        val rawBytes = context.assets.open(MODEL_FILE).use { it.readBytes() }
        Log.i(TAG, "Model loaded — size=${rawBytes.size} bytes")
        // TFLite flatbuffer magic: bytes[4..7] == "TFL3"
        val header = rawBytes.take(8).map { String.format("%02X", it) }.joinToString(" ")
        Log.i(TAG, "Model header (first 8 bytes): $header")

        val modelBuf = ByteBuffer.allocateDirect(rawBytes.size).also {
            it.order(ByteOrder.nativeOrder())
            it.put(rawBytes)
            it.rewind()
        }
        Log.i(TAG, "Model ByteBuffer ready (capacity=${modelBuf.capacity()})")

        val opts = Interpreter.Options().apply { numThreads = 4 }
        Log.i(TAG, "Creating Interpreter (numThreads=4)…")
        interpreter = try {
            Interpreter(modelBuf, opts)
        } catch (e: Exception) {
            Log.e(TAG, "Interpreter() FAILED: ${e::class.java.name}: ${e.message}", e)
            throw e
        } catch (e: Error) {
            Log.e(TAG, "Interpreter() ERROR (native?): ${e::class.java.name}: ${e.message}", e)
            throw e
        }
        Log.i(TAG, "Interpreter created OK")

        // ── Input tensor ──
        val inTensor = interpreter.getInputTensor(0)
        val inShape  = inTensor.shape()
        Log.i(TAG, "INPUT  tensor[0]: shape=${inShape.toList()}  dtype=${inTensor.dataType()}  name=${inTensor.name()}")

        isNCHW = inShape.size == 4 && inShape[1] == 3
        inputW = if (isNCHW) inShape[3] else inShape[2]
        inputH = if (isNCHW) inShape[2] else inShape[1]
        Log.i(TAG, "INPUT  layout: ${if (isNCHW) "NCHW" else "NHWC"}  W=$inputW  H=$inputH")

        // ── Output tensors ──
        outputCount = interpreter.outputTensorCount
        Log.i(TAG, "OUTPUT tensor count: $outputCount")
        for (i in 0 until outputCount) {
            val t = interpreter.getOutputTensor(i)
            Log.i(TAG, "OUTPUT tensor[$i]: shape=${t.shape().toList()}  dtype=${t.dataType()}  name=${t.name()}")
        }

        isTwoOutput = outputCount >= 2
        if (isTwoOutput) {
            val s0   = interpreter.getOutputTensor(0).shape()
            numBoxes = s0.last()
            numAttrs = 4 + NUM_CLASSES
            isTransposed = false
            Log.i(TAG, "LAYOUT: two-output  numBoxes=$numBoxes")
        } else {
            val s = interpreter.getOutputTensor(0).shape()
            isTransposed = s[1] > s[2]
            numAttrs     = if (isTransposed) s[2] else s[1]
            numBoxes     = if (isTransposed) s[1] else s[2]
            Log.i(TAG, "LAYOUT: single-output  isTransposed=$isTransposed  numAttrs=$numAttrs  numBoxes=$numBoxes")
        }

        Log.i(TAG, "=== ObjectDetector ready ===")
    }

    fun detect(bitmap: Bitmap, rotation: Int = 0): List<DetectedObject> {
        Log.d(TAG, "detect() — bmp=${bitmap.width}x${bitmap.height}  rotation=$rotation")

        val oriented = rotateBitmap(bitmap, rotation)
        val scaled   = Bitmap.createScaledBitmap(oriented, inputW, inputH, false)
        Log.d(TAG, "detect() — scaled to ${scaled.width}x${scaled.height}")

        val input = buildInputBuffer(scaled)
        Log.d(TAG, "detect() — input buffer capacity=${input.capacity()} bytes")

        val raw = if (isTwoOutput) {
            Log.d(TAG, "detect() — running two-output inference")
            inferTwoOutputs(input)
        } else {
            Log.d(TAG, "detect() — running single-output inference")
            inferSingleOutput(input)
        }

        val results = postProcess(raw)
        Log.d(TAG, "detect() — raw=${raw.size}  after NMS=${results.size}")
        return results
    }

    // ── Inference ─────────────────────────────────────────────────────────────

    private fun inferSingleOutput(input: ByteBuffer): List<RawDet> {
        return if (!isTransposed) {
            val buf = Array(1) { Array(numAttrs) { FloatArray(numBoxes) } }
            Log.d(TAG, "run() single [1,$numAttrs,$numBoxes]")
            interpreter.run(input, buf)
            Log.d(TAG, "run() done")
            parseCols(buf[0])
        } else {
            val buf = Array(1) { Array(numBoxes) { FloatArray(numAttrs) } }
            Log.d(TAG, "run() single transposed [1,$numBoxes,$numAttrs]")
            interpreter.run(input, buf)
            Log.d(TAG, "run() done")
            parseRows(buf[0])
        }
    }

    private fun inferTwoOutputs(input: ByteBuffer): List<RawDet> {
        val s0      = interpreter.getOutputTensor(0).shape()
        val boxIdx  = if (s0[1] == 4 || s0[s0.lastIndex - 1] == 4) 0 else 1
        val scoreIdx = 1 - boxIdx
        val n       = interpreter.getOutputTensor(boxIdx).shape().last()
        Log.d(TAG, "run() two-output  boxIdx=$boxIdx  scoreIdx=$scoreIdx  n=$n")

        val boxes  = Array(1) { Array(4)          { FloatArray(n) } }
        val scores = Array(1) { Array(NUM_CLASSES) { FloatArray(n) } }
        val outMap = mutableMapOf<Int, Any>(boxIdx to boxes, scoreIdx to scores)

        interpreter.runForMultipleInputsOutputs(arrayOf(input), outMap)
        Log.d(TAG, "run() done")

        val cands = mutableListOf<RawDet>()
        for (i in 0 until n) {
            var maxConf = 0f; var classId = 0
            for (c in 0 until NUM_CLASSES) {
                val s = scores[0][c][i]
                if (s > maxConf) { maxConf = s; classId = c }
            }
            if (maxConf < CONF_THRESH) continue
            cands += rawDet(boxes[0][0][i], boxes[0][1][i], boxes[0][2][i], boxes[0][3][i], maxConf, classId)
        }
        return cands
    }

    // ── Parsers ───────────────────────────────────────────────────────────────

    private fun parseCols(arr: Array<FloatArray>): List<RawDet> {
        val cands = mutableListOf<RawDet>()
        for (i in 0 until numBoxes) {
            var maxConf = 0f; var classId = 0
            for (c in 0 until NUM_CLASSES) {
                val s = arr[4 + c][i]
                if (s > maxConf) { maxConf = s; classId = c }
            }
            if (maxConf < CONF_THRESH) continue
            cands += rawDet(arr[0][i], arr[1][i], arr[2][i], arr[3][i], maxConf, classId)
        }
        Log.d(TAG, "parseCols() → ${cands.size} candidates above thresh=$CONF_THRESH")
        return cands
    }

    private fun parseRows(arr: Array<FloatArray>): List<RawDet> {
        val cands = mutableListOf<RawDet>()
        for (i in 0 until numBoxes) {
            var maxConf = 0f; var classId = 0
            for (c in 0 until NUM_CLASSES) {
                val s = arr[i][4 + c]
                if (s > maxConf) { maxConf = s; classId = c }
            }
            if (maxConf < CONF_THRESH) continue
            cands += rawDet(arr[i][0], arr[i][1], arr[i][2], arr[i][3], maxConf, classId)
        }
        Log.d(TAG, "parseRows() → ${cands.size} candidates above thresh=$CONF_THRESH")
        return cands
    }

    // ── Post-processing ───────────────────────────────────────────────────────

    private fun rawDet(cx: Float, cy: Float, w: Float, h: Float, conf: Float, classId: Int): RawDet {
        val scale = if (maxOf(cx, cy, w, h) > 1.5f) inputW.toFloat() else 1f
        val l = ((cx - w / 2f) / scale).coerceIn(0f, 1f)
        val t = ((cy - h / 2f) / scale).coerceIn(0f, 1f)
        val r = ((cx + w / 2f) / scale).coerceIn(0f, 1f)
        val b = ((cy + h / 2f) / scale).coerceIn(0f, 1f)
        return RawDet(RectF(l, t, r, b), conf, classId)
    }

    private fun postProcess(raw: List<RawDet>): List<DetectedObject> =
        nms(raw).take(MAX_RESULTS).mapIndexed { idx, d ->
            DetectedObject(
                id          = idx,
                label       = COCO_LABELS.getOrElse(d.classId) { "object" },
                confidence  = d.confidence,
                boundingBox = d.box,
                color       = DetectionColors[d.classId % DetectionColors.size],
            )
        }

    private fun nms(dets: List<RawDet>): List<RawDet> {
        val sorted = dets.sortedByDescending { it.confidence }
        val keep   = mutableListOf<RawDet>()
        val used   = BooleanArray(sorted.size)
        for (i in sorted.indices) {
            if (used[i]) continue
            keep += sorted[i]
            for (j in i + 1 until sorted.size) {
                if (!used[j] && iou(sorted[i].box, sorted[j].box) > IOU_THRESH) used[j] = true
            }
        }
        Log.d(TAG, "nms() ${dets.size} → ${keep.size} detections")
        return keep
    }

    private fun iou(a: RectF, b: RectF): Float {
        val il = maxOf(a.left, b.left);   val it = maxOf(a.top, b.top)
        val ir = minOf(a.right, b.right); val ib = minOf(a.bottom, b.bottom)
        val inter = maxOf(0f, ir - il) * maxOf(0f, ib - it)
        if (inter == 0f) return 0f
        return inter / (a.width() * a.height() + b.width() * b.height() - inter)
    }

    // ── Input prep ────────────────────────────────────────────────────────────

    private fun buildInputBuffer(bitmap: Bitmap): ByteBuffer {
        val byteCount = 1 * inputH * inputW * 3 * 4
        val buf = ByteBuffer.allocateDirect(byteCount)
        buf.order(ByteOrder.nativeOrder())
        val pixels = IntArray(inputW * inputH)
        bitmap.getPixels(pixels, 0, inputW, 0, 0, inputW, inputH)
        if (isNCHW) {
            for (px in pixels) buf.putFloat(((px shr 16) and 0xFF) / 255f)
            for (px in pixels) buf.putFloat(((px shr 8)  and 0xFF) / 255f)
            for (px in pixels) buf.putFloat(( px         and 0xFF) / 255f)
        } else {
            for (px in pixels) {
                buf.putFloat(((px shr 16) and 0xFF) / 255f)
                buf.putFloat(((px shr 8)  and 0xFF) / 255f)
                buf.putFloat(( px         and 0xFF) / 255f)
            }
        }
        buf.rewind()
        return buf
    }

    private fun rotateBitmap(src: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return src
        val m = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    override fun close() {
        Log.i(TAG, "Interpreter closed")
        interpreter.close()
    }

    private data class RawDet(val box: RectF, val confidence: Float, val classId: Int)
}

private val COCO_LABELS = listOf(
    "person", "bicycle", "car", "motorcycle", "airplane", "bus", "train", "truck", "boat",
    "traffic light", "fire hydrant", "stop sign", "parking meter", "bench", "bird", "cat",
    "dog", "horse", "sheep", "cow", "elephant", "bear", "zebra", "giraffe", "backpack",
    "umbrella", "handbag", "tie", "suitcase", "frisbee", "skis", "snowboard", "sports ball",
    "kite", "baseball bat", "baseball glove", "skateboard", "surfboard", "tennis racket",
    "bottle", "wine glass", "cup", "fork", "knife", "spoon", "bowl", "banana", "apple",
    "sandwich", "orange", "broccoli", "carrot", "hot dog", "pizza", "donut", "cake", "chair",
    "couch", "potted plant", "bed", "dining table", "toilet", "tv", "laptop", "mouse",
    "remote", "keyboard", "cell phone", "microwave", "oven", "toaster", "sink", "refrigerator",
    "book", "clock", "vase", "scissors", "teddy bear", "hair drier", "toothbrush",
)
