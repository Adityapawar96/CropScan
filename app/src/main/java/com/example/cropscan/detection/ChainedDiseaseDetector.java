package com.example.cropscan.detection;

import android.content.Context;
import android.net.Uri;

import java.io.IOException;
import java.util.List;

public class ChainedDiseaseDetector implements DiseaseDetector {

    private final List<DiseaseDetector> detectors;

    public ChainedDiseaseDetector(List<DiseaseDetector> detectors) {
        this.detectors = detectors;
    }

    @Override
    public DetectionResult detect(Context context, Uri imageUri) throws IOException {
        IOException lastError = null;
        StringBuilder trace = new StringBuilder();

        for (DiseaseDetector detector : detectors) {
            if (detector == null) {
                continue;
            }

            String detectorName = detector.getClass().getSimpleName();

            try {
                DetectionResult result = detector.detect(context, imageUri);
                if (result != null) {
                    return result;
                }
                if (trace.length() > 0) trace.append(" | ");
                trace.append(detectorName).append(": returned null result");
            } catch (IOException e) {
                lastError = new IOException(detectorName + " failed: " + e.getMessage(), e);
                if (trace.length() > 0) trace.append(" | ");
                trace.append(detectorName).append(": ").append(e.getClass().getSimpleName());
            } catch (Throwable t) {
                lastError = new IOException(detectorName + " failed: " + t.getMessage(), t);
                if (trace.length() > 0) trace.append(" | ");
                trace.append(detectorName).append(": ").append(t.getClass().getSimpleName());
            }
        }

        if (lastError != null) {
            throw new IOException("No detector succeeded. " + trace, lastError);
        }
        throw new IOException("No detector produced a result.");
    }
}