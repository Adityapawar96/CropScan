package com.example.cropscan.detection;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class DatasetProfileDiseaseDetector implements DiseaseDetector {

    private static final String PROFILE_ASSET = "detector_profile.json";
    private static final int INPUT_SIZE = 224;
    private static final float LOW_CONFIDENCE_THRESHOLD = 60f;

    private final DiseaseDetector fallbackDetector;
    private volatile List<ProfileClass> cachedProfile;

    public DatasetProfileDiseaseDetector(DiseaseDetector fallbackDetector) {
        this.fallbackDetector = fallbackDetector;
    }

    @Override
    public DetectionResult detect(Context context, Uri imageUri) throws IOException {
        try {
            List<ProfileClass> profile = getProfile(context);
            if (profile.isEmpty()) {
                throw new IOException("Detector profile has no classes.");
            }

            Bitmap bitmap = decodeBitmapFromUri(context, imageUri);
            Bitmap prepared = Bitmap.createScaledBitmap(centerCropSquare(bitmap), INPUT_SIZE, INPUT_SIZE, true);
            ColorStats stats = analyzeColors(prepared);

            List<ScoredClass> ranked = scoreClasses(stats, profile);
            if (ranked.isEmpty()) {
                throw new IOException("Unable to score classes from detector profile.");
            }

            ScoredClass best = ranked.get(0);
            boolean lowConfidence = best.confidencePercent < LOW_CONFIDENCE_THRESHOLD;

            List<DetectionCandidate> topPredictions = new ArrayList<>();
            int topLimit = Math.min(3, ranked.size());
            for (int i = 0; i < topLimit; i++) {
                ScoredClass item = ranked.get(i);
                topPredictions.add(new DetectionCandidate(item.displayLabel, item.confidencePercent));
            }

            return new DetectionResult(
                    best.displayLabel,
                    best.confidencePercent,
                    resolveSeverity(best.displayLabel, best.confidencePercent),
                    buildDescription(best.displayLabel, stats, lowConfidence),
                    buildTreatment(best.displayLabel, lowConfidence),
                    best.cropType,
                    topPredictions,
                    lowConfidence
            );
        } catch (Exception error) {
            if (fallbackDetector != null) {
                return fallbackDetector.detect(context, imageUri);
            }
            if (error instanceof IOException) {
                throw (IOException) error;
            }
            throw new IOException("Dataset profile detection failed.", error);
        }
    }

    private List<ProfileClass> getProfile(Context context) throws Exception {
        List<ProfileClass> local = cachedProfile;
        if (local != null) {
            return local;
        }

        synchronized (this) {
            if (cachedProfile == null) {
                cachedProfile = loadProfile(context);
            }
            return cachedProfile;
        }
    }

    private static List<ProfileClass> loadProfile(Context context) throws Exception {
        String jsonText;
        try (InputStream input = context.getAssets().open(PROFILE_ASSET);
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8 * 1024];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            jsonText = output.toString(StandardCharsets.UTF_8.name());
        }

        JSONObject root = new JSONObject(jsonText);
        JSONArray classesArray = root.optJSONArray("classes");
        if (classesArray == null || classesArray.length() == 0) {
            return new ArrayList<>();
        }

        List<ProfileClass> classes = new ArrayList<>();
        for (int i = 0; i < classesArray.length(); i++) {
            JSONObject item = classesArray.optJSONObject(i);
            if (item == null) {
                continue;
            }

            JSONArray centroid = item.optJSONArray("centroid");
            if (centroid == null || centroid.length() < 4) {
                continue;
            }

            String label = item.optString("label", "Unknown");
            String displayLabel = item.optString("displayLabel", toDisplayLabel(label));
            String cropType = item.optString("cropType", detectCropType(label));

            classes.add(new ProfileClass(
                    label,
                    displayLabel,
                    cropType,
                    (float) centroid.optDouble(0, 0.25),
                    (float) centroid.optDouble(1, 0.25),
                    (float) centroid.optDouble(2, 0.25),
                    (float) centroid.optDouble(3, 0.25)
            ));
        }
        return classes;
    }

    private static List<ScoredClass> scoreClasses(ColorStats stats, List<ProfileClass> profile) {
        List<ScoredClass> scored = new ArrayList<>();
        float scoreSum = 0f;

        for (ProfileClass item : profile) {
            float distance = euclideanDistance(
                    stats.greenRatio, stats.brownRatio, stats.yellowRatio, stats.darkRatio,
                    item.greenRatio, item.brownRatio, item.yellowRatio, item.darkRatio
            );

            float rawScore = (float) Math.exp(-distance * 8f);
            scoreSum += rawScore;
            scored.add(new ScoredClass(item.label, item.displayLabel, item.cropType, rawScore));
        }

        if (scoreSum <= 1e-7f) {
            float equal = 100f / Math.max(1, scored.size());
            for (ScoredClass item : scored) {
                item.confidencePercent = equal;
            }
        } else {
            for (ScoredClass item : scored) {
                item.confidencePercent = (item.rawScore / scoreSum) * 100f;
            }
        }

        scored.sort(Comparator.comparingDouble(c -> -c.confidencePercent));
        return scored;
    }

    private static float euclideanDistance(float a1, float a2, float a3, float a4,
                                           float b1, float b2, float b3, float b4) {
        float d1 = a1 - b1;
        float d2 = a2 - b2;
        float d3 = a3 - b3;
        float d4 = a4 - b4;
        return (float) Math.sqrt((d1 * d1) + (d2 * d2) + (d3 * d3) + (d4 * d4));
    }

    private static String resolveSeverity(String label, float confidencePercent) {
        String lower = label.toLowerCase(Locale.US);
        if (lower.contains("healthy")) {
            return "Low";
        }
        if (confidencePercent >= 75f) {
            return "High";
        }
        if (confidencePercent >= 60f) {
            return "Medium";
        }
        return "Low";
    }

    private static String buildDescription(String label, ColorStats stats, boolean lowConfidence) {
        String lower = label.toLowerCase(Locale.US);
        String base;
        if (lower.contains("healthy")) {
            base = "Leaf pattern matches healthy samples from your dataset split.";
        } else if (lower.contains("sigatoka") || lower.contains("spot")) {
            base = "Leaf pattern is close to spot/sigatoka-like classes from your dataset profile.";
        } else if (lower.contains("rust")) {
            base = "Leaf pattern is close to rust-like classes from your dataset profile.";
        } else if (lower.contains("blight")) {
            base = "Leaf pattern is close to blight-like classes from your dataset profile.";
        } else {
            base = "Leaf pattern matches one of the trained classes in your dataset profile.";
        }

        String ratios = String.format(
                Locale.US,
                " Color profile - green: %.0f%%, brown: %.0f%%, yellow: %.0f%%, dark: %.0f%%.",
                stats.greenRatio * 100f,
                stats.brownRatio * 100f,
                stats.yellowRatio * 100f,
                stats.darkRatio * 100f
        );

        if (lowConfidence) {
            return base + " Confidence is low for this image." + ratios;
        }
        return base + ratios;
    }

    private static String buildTreatment(String label, boolean lowConfidence) {
        String lower = label.toLowerCase(Locale.US);
        String action;
        if (lower.contains("healthy")) {
            action = "Continue normal care and periodic scouting.";
        } else if (lower.contains("sigatoka") || lower.contains("spot")) {
            action = "Remove affected leaves, improve airflow, and follow local fungicide guidance.";
        } else if (lower.contains("rust")) {
            action = "Monitor spread and use crop-specific rust management practices.";
        } else if (lower.contains("blight")) {
            action = "Isolate infected plants and apply recommended bacterial blight control practices.";
        } else {
            action = "Retake image and consult local extension support before treatment decisions.";
        }

        if (lowConfidence) {
            return "Retake in brighter natural light with one leaf centered. " + action;
        }
        return action;
    }

    private static String detectCropType(String rawLabel) {
        String lower = rawLabel.toLowerCase(Locale.US);
        if (lower.contains("banana")) return "Banana";
        if (lower.contains("brinjal")) return "Brinjal";
        if (lower.contains("cotton")) return "Cotton";
        if (lower.contains("maize") || lower.contains("corn")) return "Maize";
        return "Unknown";
    }

    private static String toDisplayLabel(String raw) {
        String normalized = raw.replace('_', ' ').trim();
        if (normalized.isEmpty()) {
            return "Unknown";
        }
        String[] words = normalized.split("\\s+");
        StringBuilder builder = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            builder.append(Character.toUpperCase(word.charAt(0)));
            if (word.length() > 1) {
                builder.append(word.substring(1).toLowerCase(Locale.US));
            }
            builder.append(' ');
        }
        return builder.toString().trim();
    }

    private static Bitmap decodeBitmapFromUri(Context context, Uri uri) throws IOException {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.Source source = ImageDecoder.createSource(context.getContentResolver(), uri);
                return ImageDecoder.decodeBitmap(source, (decoder, info, src) -> decoder.setMutableRequired(false));
            }
        } catch (Exception ignored) {
            // Fall through to legacy decode path.
        }

        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                return MediaStore.Images.Media.getBitmap(context.getContentResolver(), uri);
            }
        } catch (Exception ignored) {
            // Fall through to stream decode path.
        }

        try (InputStream inputStream = context.getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                throw new IOException("Unable to open image stream.");
            }
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
            if (bitmap == null) {
                throw new IOException("Unable to decode image stream.");
            }
            return bitmap;
        }
    }

    private static Bitmap centerCropSquare(Bitmap source) {
        int size = Math.min(source.getWidth(), source.getHeight());
        int x = (source.getWidth() - size) / 2;
        int y = (source.getHeight() - size) / 2;
        return Bitmap.createBitmap(source, x, y, size, size);
    }

    private static ColorStats analyzeColors(Bitmap bitmap) {
        int width = bitmap.getWidth();
        int height = bitmap.getHeight();

        int[] pixels = new int[width * height];
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height);

        int total = pixels.length;
        int green = 0;
        int brown = 0;
        int yellow = 0;
        int dark = 0;

        float[] hsv = new float[3];
        for (int color : pixels) {
            Color.colorToHSV(color, hsv);
            float h = hsv[0];
            float s = hsv[1];
            float v = hsv[2];

            if (v < 0.22f) {
                dark++;
            }
            if (s > 0.2f && v > 0.2f && h >= 70f && h <= 170f) {
                green++;
            }
            if (s > 0.2f && v > 0.18f && h >= 8f && h <= 35f) {
                brown++;
            }
            if (s > 0.18f && v > 0.25f && h >= 35f && h <= 70f) {
                yellow++;
            }
        }

        return new ColorStats(
                ratio(green, total),
                ratio(brown, total),
                ratio(yellow, total),
                ratio(dark, total)
        );
    }

    private static float ratio(int count, int total) {
        if (total <= 0) {
            return 0f;
        }
        return (float) count / (float) total;
    }

    private static class ProfileClass {
        final String label;
        final String displayLabel;
        final String cropType;
        final float greenRatio;
        final float brownRatio;
        final float yellowRatio;
        final float darkRatio;

        ProfileClass(String label,
                     String displayLabel,
                     String cropType,
                     float greenRatio,
                     float brownRatio,
                     float yellowRatio,
                     float darkRatio) {
            this.label = label;
            this.displayLabel = displayLabel;
            this.cropType = cropType;
            this.greenRatio = greenRatio;
            this.brownRatio = brownRatio;
            this.yellowRatio = yellowRatio;
            this.darkRatio = darkRatio;
        }
    }

    private static class ScoredClass {
        final String label;
        final String displayLabel;
        final String cropType;
        final float rawScore;
        float confidencePercent;

        ScoredClass(String label, String displayLabel, String cropType, float rawScore) {
            this.label = label;
            this.displayLabel = displayLabel;
            this.cropType = cropType;
            this.rawScore = rawScore;
        }
    }

    private static class ColorStats {
        final float greenRatio;
        final float brownRatio;
        final float yellowRatio;
        final float darkRatio;

        ColorStats(float greenRatio, float brownRatio, float yellowRatio, float darkRatio) {
            this.greenRatio = greenRatio;
            this.brownRatio = brownRatio;
            this.yellowRatio = yellowRatio;
            this.darkRatio = darkRatio;
        }
    }
}