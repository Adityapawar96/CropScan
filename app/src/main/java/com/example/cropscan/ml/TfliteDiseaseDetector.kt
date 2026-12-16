package com.example.cropscan.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.util.Locale
import kotlin.math.exp

/**
 * TFLite/LiteRT disease classifier with EXIF orientation correction and 3-pass TTA ensemble.
 */
class TfliteDiseaseDetector(
    private val context: Context
) : DiseaseDetector {

    override suspend fun detect(imageUri: Uri): DetectionResult = withContext(Dispatchers.Default) {
        val labels = loadLabels()
        if (labels.isEmpty()) {
            throw IOException("Label file is empty.")
        }

        val modelBuffer = loadModelFile()
        val options = Interpreter.Options().apply { setNumThreads(4) }

        try {
            Interpreter(modelBuffer, options).use { interpreter ->
                val inputTensor = interpreter.getInputTensor(0)
                val inputShape = inputTensor.shape()
                if (inputShape.size != 4) {
                    throw IOException("Unsupported input tensor shape.")
                }

                val isChannelFirst = inputShape[1] == 3
                val inputSize = if (isChannelFirst) inputShape[2] else inputShape[1]
                if (inputSize <= 0) {
                    throw IOException("Invalid model input size.")
                }

                val inputDataType = inputTensor.dataType()
                val original = decodeAndFixOrientation(imageUri)
                    ?: throw IOException("Unable to decode image.")

                val resized = Bitmap.createScaledBitmap(original, inputSize, inputSize, true)

                val outputShape = interpreter.getOutputTensor(0).shape()
                val classCount = outputShape.lastOrNull() ?: 0
                if (classCount <= 0) {
                    throw IOException("Invalid model output tensor.")
                }

                val augmentations = listOf(
                    resized,
                    createFlippedBitmap(resized, xFlip = true, yFlip = false),
                    createFlippedBitmap(resized, xFlip = false, yFlip = true)
                )

                val ensembleScores = FloatArray(classCount)
                for (aug in augmentations) {
                    val inputBuffer = convertBitmapToBuffer(aug, inputDataType, inputSize, isChannelFirst)
                    val output = Array(1) { FloatArray(classCount) }
                    interpreter.run(inputBuffer, output)

                    val probs = normalizeScores(output[0])
                    for (i in 0 until classCount) {
                        ensembleScores[i] += probs[i]
                    }
                }

                for (i in 0 until classCount) {
                    ensembleScores[i] /= augmentations.size.toFloat()
                }

                val results = rankResults(ensembleScores, labels)
                val best = results.firstOrNull() ?: throw IOException("No result from model.")
                Log.d(TAG, "Top Result (TTA Ensemble): ${best.raw} (${best.score * 100}%)")

                val disease = toDisplayLabel(best.raw)
                val lowConfidence = best.score < CONFIDENCE_THRESHOLD

                val topThree = results.take(3).map {
                    DetectionCandidate(
                        label = toDisplayLabel(it.raw),
                        confidencePercent = it.score * 100f
                    )
                }

                DetectionResult(
                    diseaseName = disease,
                    confidencePercent = best.score * 100f,
                    severity = resolveSeverity(best.raw, best.score),
                    description = generateDescription(best.raw),
                    treatment = generateTreatment(best.raw),
                    cropType = extractCropName(best.raw),
                    topPredictions = topThree,
                    lowConfidence = lowConfidence
                )
            }
        } catch (e: IOException) {
            Log.e(TAG, "Detection failed", e)
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Detection failed", e)
            throw IOException("ML Engine Error: ${e.message}", e)
        }
    }

    private fun convertBitmapToBuffer(
        bitmap: Bitmap,
        type: DataType,
        size: Int,
        channelFirst: Boolean
    ): ByteBuffer {
        val bytesPerChannel = if (type == DataType.FLOAT32) 4 else 1
        val buffer = ByteBuffer.allocateDirect(size * size * 3 * bytesPerChannel)
            .order(ByteOrder.nativeOrder())

        val pixels = IntArray(size * size)
        bitmap.getPixels(pixels, 0, size, 0, 0, size, size)

        if (channelFirst) {
            for (pixel in pixels) putChannel(buffer, type, (pixel shr 16) and 0xFF)
            for (pixel in pixels) putChannel(buffer, type, (pixel shr 8) and 0xFF)
            for (pixel in pixels) putChannel(buffer, type, pixel and 0xFF)
        } else {
            for (pixel in pixels) {
                putChannel(buffer, type, (pixel shr 16) and 0xFF)
                putChannel(buffer, type, (pixel shr 8) and 0xFF)
                putChannel(buffer, type, pixel and 0xFF)
            }
        }
        buffer.rewind()
        return buffer
    }

    private fun putChannel(buffer: ByteBuffer, type: DataType, value: Int) {
        if (type == DataType.FLOAT32) {
            // EfficientNet export from Keras includes rescaling layers; feed raw float RGB.
            buffer.putFloat(value.toFloat())
        } else {
            buffer.put(value.toByte())
        }
    }

    private fun decodeAndFixOrientation(uri: Uri): Bitmap? {
        val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return null

        val rotation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { exifStream ->
                val exif = ExifInterface(exifStream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)

        if (rotation != 0f) {
            val matrix = Matrix().apply { postRotate(rotation) }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }
        return bitmap
    }

    private fun createFlippedBitmap(source: Bitmap, xFlip: Boolean, yFlip: Boolean): Bitmap {
        val matrix = Matrix().apply {
            postScale(
                if (xFlip) -1f else 1f,
                if (yFlip) -1f else 1f,
                source.width / 2f,
                source.height / 2f
            )
        }
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }

    private fun rankResults(scores: FloatArray, labels: List<String>): List<ScoredLabel> {
        val count = minOf(scores.size, labels.size)
        return (0 until count)
            .map { idx -> ScoredLabel(labels[idx], maxOf(0f, scores[idx])) }
            .sortedByDescending { it.score }
    }

    private fun normalizeScores(raw: FloatArray): FloatArray {
        val scores = raw.copyOf()
        var sum = 0f
        var hasNegative = false
        for (s in scores) {
            sum += s
            if (s < 0f) hasNegative = true
        }

        val needsSoftmax = hasNegative || sum <= 0.01f || sum > 1.5f
        if (needsSoftmax) {
            val max = scores.maxOrNull() ?: 0f
            var expSum = 0f
            for (i in scores.indices) {
                scores[i] = exp((scores[i] - max).toDouble()).toFloat()
                expSum += scores[i]
            }
            if (expSum > 0f) {
                for (i in scores.indices) scores[i] /= expSum
            }
            return scores
        }

        if (sum > 0f) {
            for (i in scores.indices) scores[i] /= sum
        }
        return scores
    }

    private fun extractCropName(label: String): String {
        val rawCrop = label.split("_").firstOrNull().orEmpty()
        if (rawCrop.isEmpty()) return "Unknown"
        return rawCrop.replaceFirstChar { it.titlecase(Locale.US) }
    }

    private fun toDisplayLabel(rawLabel: String): String {
        return rawLabel
            .replace("_", " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .joinToString(" ") { word ->
                word.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
            }
    }

    private fun resolveSeverity(label: String, score: Float): String {
        if (label.lowercase(Locale.US).contains("healthy")) return "Low"
        return if (score > 0.75f) "High" else "Medium"
    }

    private fun generateDescription(rawLabel: String): String {
        val lower = rawLabel.lowercase(Locale.US)
        return when {
            lower.contains("healthy") ->
                "The leaf appears to be healthy with no visible signs of infection."
            lower.contains("spot") || lower.contains("sigatoka") ->
                "Visual patterns suggest the presence of spot-like lesions on the leaf surface."
            lower.contains("rust") ->
                "The analysis detected rust-colored speckling, typically caused by fungal activity."
            lower.contains("blight") ->
                "Symptoms indicate blight, which often appears as water-soaked or necrotic patches."
            else ->
                "Model detected disease-related visual patterns in the leaf structure."
        }
    }

    private fun generateTreatment(rawLabel: String): String {
        val lower = rawLabel.lowercase(Locale.US)
        return when {
            lower.contains("healthy") ->
                "Continue regular monitoring and maintain balanced soil nutrition."
            lower.contains("spot") || lower.contains("sigatoka") ->
                "Remove infected leaves, improve air circulation, and apply recommended fungicides."
            lower.contains("rust") ->
                "Avoid overhead watering and apply sulfur-based sprays or appropriate fungicides."
            lower.contains("blight") ->
                "Isolate infected plants, prune diseased areas, and apply copper-based treatments."
            else ->
                "Retake a clearer image and consult local agricultural experts for a precise treatment plan."
        }
    }

    private fun loadModelFile(): ByteBuffer {
        return try {
            context.assets.openFd(MODEL_FILE).use { fd ->
                FileInputStream(fd.fileDescriptor).use { fis ->
                    fis.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
                }
            }
        } catch (_: IOException) {
            val bytes = readAssetBytes(MODEL_FILE)
            ByteBuffer.allocateDirect(bytes.size)
                .order(ByteOrder.nativeOrder())
                .apply {
                    put(bytes)
                    rewind()
                }
        }
    }

    private fun readAssetBytes(fileName: String): ByteArray {
        context.assets.open(fileName).use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                output.write(buffer, 0, read)
            }
            return output.toByteArray()
        }
    }

    private fun loadLabels(): List<String> {
        return context.assets.open(LABELS_FILE).bufferedReader().useLines { lines ->
            lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
        }
    }

    private data class ScoredLabel(val raw: String, val score: Float)

    companion object {
        private const val TAG = "TfliteDiseaseDetector"
        private const val MODEL_FILE = "model.tflite"
        private const val LABELS_FILE = "labels.txt"
        const val CONFIDENCE_THRESHOLD = 0.40f
    }
}
