package com.example.cropscan.ml

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.IOException

/**
 * Executes detectors sequentially and captures a trace of failures if none succeed.
 */
class ChainedDiseaseDetector(
    private val detectors: List<DiseaseDetector>
) : DiseaseDetector {

    override suspend fun detect(imageUri: Uri): DetectionResult {
        var lastError: IOException? = null
        val trace = StringBuilder()

        for (detector in detectors) {
            val detectorName = detector::class.java.simpleName
            try {
                return detector.detect(imageUri)
            } catch (e: IOException) {
                lastError = IOException("$detectorName failed: ${e.message}", e)
                if (trace.isNotEmpty()) trace.append(" | ")
                trace.append("$detectorName: ${e::class.java.simpleName}")
            } catch (t: Throwable) {
                lastError = IOException("$detectorName failed: ${t.message}", t)
                if (trace.isNotEmpty()) trace.append(" | ")
                trace.append("$detectorName: ${t::class.java.simpleName}")
            }
        }

        if (lastError != null) {
            throw IOException("No detector succeeded. $trace", lastError)
        }
        throw IOException("No detector produced a result.")
    }
}

/**
 * Provides the configured ML detector (strictly TFLite, fallbacks disabled).
 */
object DetectorProvider {
    private const val TAG = "DetectorProvider"

    fun create(context: Context): DiseaseDetector {
        val chain = buildList {
            runCatching { TfliteDiseaseDetector(context.applicationContext) }
                .onSuccess { add(it) }
                .onFailure { Log.e(TAG, "TFLite detector initialization failed.", it) }
        }

        return if (chain.isEmpty()) {
            DiseaseDetector {
                throw IOException("ML Detection Engine (TFLite) is unavailable.")
            }
        } else {
            ChainedDiseaseDetector(chain)
        }
    }
}
