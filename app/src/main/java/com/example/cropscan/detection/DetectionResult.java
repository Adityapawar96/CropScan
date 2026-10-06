package com.example.cropscan.detection;

import java.util.List;

public class DetectionResult {
    public final String diseaseName;
    public final float confidencePercent;
    public final String severity;
    public final String description;
    public final String treatment;
    public final String cropType;
    public final List<DetectionCandidate> topPredictions;
    public final boolean lowConfidence;

    public DetectionResult(String diseaseName,
                           float confidencePercent,
                           String severity,
                           String description,
                           String treatment,
                           String cropType,
                           List<DetectionCandidate> topPredictions,
                           boolean lowConfidence) {
        this.diseaseName = diseaseName;
        this.confidencePercent = confidencePercent;
        this.severity = severity;
        this.description = description;
        this.treatment = treatment;
        this.cropType = cropType;
        this.topPredictions = topPredictions;
        this.lowConfidence = lowConfidence;
    }
}