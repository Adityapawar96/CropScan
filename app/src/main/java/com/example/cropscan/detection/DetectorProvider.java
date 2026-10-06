package com.example.cropscan.detection;

import android.util.Log;

import java.util.ArrayList;
import java.util.List;

public final class DetectorProvider {

    private static final String TAG = "DetectorProvider";
    private static DiseaseDetector detector;

    private DetectorProvider() {
    }

    /**
     * Returns the disease detector. Fallbacks (Heuristic/Dataset) have been disabled
     * to ensure results are strictly from the TFLite model.
     */
    public static synchronized DiseaseDetector getDetector() {
        if (detector != null) {
            return detector;
        }

        List<DiseaseDetector> chain = new ArrayList<>();

        // Primary TFLite detector
        try {
            chain.add(new TfliteDiseaseDetector());
        } catch (Throwable t) {
            Log.e(TAG, "TFLite detector initialization failed.", t);
        }

        // Fallbacks have been removed as per requirement to strictly use TFLite results.
        // If the TFLite detector fails to initialize, the chain will be empty 
        // and an exception will be thrown during detection, which is preferred over dummy results.

        if (chain.isEmpty()) {
            // If TFLite failed to even instantiate, we return a failing detector 
            // rather than a dummy one to avoid misleading the user.
            detector = (context, imageUri) -> {
                throw new java.io.IOException("ML Detection Engine (TFLite) is unavailable.");
            };
        } else {
            detector = new ChainedDiseaseDetector(chain);
        }
        
        return detector;
    }
}
