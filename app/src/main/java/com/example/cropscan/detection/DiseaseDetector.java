package com.example.cropscan.detection;

import android.content.Context;
import android.net.Uri;

import java.io.IOException;

public interface DiseaseDetector {
    DetectionResult detect(Context context, Uri imageUri) throws IOException;
}