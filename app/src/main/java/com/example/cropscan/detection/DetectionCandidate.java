package com.example.cropscan.detection;

public class DetectionCandidate {
    public final String label;
    public final float confidencePercent;

    public DetectionCandidate(String label, float confidencePercent) {
        this.label = label;
        this.confidencePercent = confidencePercent;
    }
}