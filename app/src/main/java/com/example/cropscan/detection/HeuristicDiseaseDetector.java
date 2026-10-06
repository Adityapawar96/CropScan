package com.example.cropscan.detection;

import android.content.Context;
import android.net.Uri;
import java.io.IOException;
import java.util.ArrayList;

/**
 * Heuristic detector has been disabled to ensure results are strictly from ML models.
 */
public class HeuristicDiseaseDetector implements DiseaseDetector {

    @Override
    public DetectionResult detect(Context context, Uri imageUri) throws IOException {
        // Force an error so the system knows ML failed instead of showing dummy results.
        throw new IOException("ML Detection required. Heuristic fallback is disabled.");
    }
}
