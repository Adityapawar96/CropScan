package com.example.cropscan.detection;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.util.Log;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.Tensor;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TfliteDiseaseDetector implements DiseaseDetector {

    private static final String TAG = "TfliteDiseaseDetector";
    private static final String MODEL_FILE = "model.tflite";
    private static final String LABELS_FILE = "labels.txt";
    private static final float CONFIDENCE_THRESHOLD = 0.40f;

    @Override
    public DetectionResult detect(Context context, Uri imageUri) throws IOException {
        List<String> labels = loadLabels(context);
        if (labels.isEmpty()) {
            throw new IOException("Label file is empty.");
        }

        ByteBuffer modelBuffer = loadModelFile(context);
        
        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(4);

        try (Interpreter interpreter = new Interpreter(modelBuffer, options)) {
            Tensor inputTensor = interpreter.getInputTensor(0);
            int[] inputShape = inputTensor.shape();
            if (inputShape.length != 4) {
                throw new IOException("Unsupported input tensor shape.");
            }
            
            // Auto-detect input size and format
            int inputSize;
            boolean isChannelFirst = false;
            if (inputShape[1] == 3) {
                isChannelFirst = true;
                inputSize = inputShape[2];
            } else {
                inputSize = inputShape[1];
            }
            if (inputSize <= 0) {
                throw new IOException("Invalid model input size.");
            }
            
            DataType inputDataType = inputTensor.dataType();

            Bitmap original = decodeAndFixOrientation(context, imageUri);
            if (original == null) {
                throw new IOException("Unable to decode image.");
            }
            
            // Replaced destructive centerCrop with direct resize to preserve edge features
            Bitmap resized = Bitmap.createScaledBitmap(original, inputSize, inputSize, true);

            int[] outputShape = interpreter.getOutputTensor(0).shape();
            int classCount = outputShape[outputShape.length - 1];
            if (classCount <= 0) {
                throw new IOException("Invalid model output tensor.");
            }

            // Implement Test Time Augmentation (TTA) to significantly improve inference accuracy
            Bitmap[] augmentations = new Bitmap[]{
                resized,
                createFlippedBitmap(resized, true, false), // Horizontal flip
                createFlippedBitmap(resized, false, true)  // Vertical flip
            };

            float[] ensembleScores = new float[classCount];

            for (Bitmap aug : augmentations) {
                ByteBuffer inputBuffer = convertBitmapToBuffer(aug, inputDataType, inputSize, isChannelFirst);
                float[][] output = new float[1][classCount];
                interpreter.run(inputBuffer, output);
                
                float[] probs = normalizeScores(output[0]);
                for (int i = 0; i < classCount; i++) {
                    ensembleScores[i] += probs[i];
                }
            }

            // Average the probabilities from the ensemble
            for (int i = 0; i < classCount; i++) {
                ensembleScores[i] /= augmentations.length;
            }

            List<ScoredLabel> results = rankResults(ensembleScores, labels);
            if (results.isEmpty()) throw new IOException("No result from model.");

            ScoredLabel best = results.get(0);
            Log.d(TAG, "Top Result (TTA Ensemble): " + best.raw + " (" + (best.score * 100) + "%)");

            String disease = toDisplayLabel(best.raw);
            boolean lowConfidence = best.score < CONFIDENCE_THRESHOLD;

            List<DetectionCandidate> topThree = new ArrayList<>();
            for (int i = 0; i < Math.min(3, results.size()); i++) {
                ScoredLabel s = results.get(i);
                topThree.add(new DetectionCandidate(toDisplayLabel(s.raw), s.score * 100f));
            }

            return new DetectionResult(
                    disease,
                    best.score * 100f,
                    resolveSeverity(best.raw, best.score),
                    generateDescription(best.raw, lowConfidence),
                    generateTreatment(best.raw, lowConfidence),
                    extractCropName(best.raw),
                    topThree,
                    lowConfidence
            );
        } catch (Exception e) {
            Log.e(TAG, "Detection failed", e);
            throw new IOException("ML Engine Error: " + e.getMessage(), e);
        }
    }

    private ByteBuffer convertBitmapToBuffer(Bitmap bitmap, DataType type, int size, boolean channelFirst) {
        int bytesPerChannel = (type == DataType.FLOAT32) ? 4 : 1;
        ByteBuffer buffer = ByteBuffer.allocateDirect(size * size * 3 * bytesPerChannel);
        buffer.order(ByteOrder.nativeOrder());

        int[] pixels = new int[size * size];
        bitmap.getPixels(pixels, 0, size, 0, 0, size, size);

        if (channelFirst) {
            // RRRR...GGGG...BBBB
            for (int pixel : pixels) putChannel(buffer, type, (pixel >> 16) & 0xFF);
            for (int pixel : pixels) putChannel(buffer, type, (pixel >> 8) & 0xFF);
            for (int pixel : pixels) putChannel(buffer, type, (pixel) & 0xFF);
        } else {
            // RGBRGBRGB...
            for (int pixel : pixels) {
                putChannel(buffer, type, (pixel >> 16) & 0xFF);
                putChannel(buffer, type, (pixel >> 8) & 0xFF);
                putChannel(buffer, type, (pixel) & 0xFF);
            }
        }
        buffer.rewind();
        return buffer;
    }

    private void putChannel(ByteBuffer buffer, DataType type, int val) {
        if (type == DataType.FLOAT32) {
            // EfficientNet export from Keras includes rescaling layers; feed raw float RGB.
            buffer.putFloat((float) val);
        } else {
            buffer.put((byte) val);
        }
    }

    private Bitmap decodeAndFixOrientation(Context context, Uri uri) throws IOException {
        InputStream is = context.getContentResolver().openInputStream(uri);
        Bitmap bitmap = BitmapFactory.decodeStream(is);
        if (is != null) is.close();

        int rotation = 0;
        try (InputStream exifStream = context.getContentResolver().openInputStream(uri)) {
            if (exifStream != null) {
                ExifInterface exif = new ExifInterface(exifStream);
                int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
                switch (orientation) {
                    case ExifInterface.ORIENTATION_ROTATE_90: rotation = 90; break;
                    case ExifInterface.ORIENTATION_ROTATE_180: rotation = 180; break;
                    case ExifInterface.ORIENTATION_ROTATE_270: rotation = 270; break;
                }
            }
        } catch (Exception ignored) {}

        if (rotation != 0) {
            Matrix matrix = new Matrix();
            matrix.postRotate(rotation);
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        }
        return bitmap;
    }

    private Bitmap createFlippedBitmap(Bitmap source, boolean xFlip, boolean yFlip) {
        Matrix matrix = new Matrix();
        matrix.postScale(xFlip ? -1 : 1, yFlip ? -1 : 1, source.getWidth() / 2f, source.getHeight() / 2f);
        return Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
    }

    private List<ScoredLabel> rankResults(float[] scores, List<String> labels) {
        List<ScoredLabel> list = new ArrayList<>();
        for (int i = 0; i < Math.min(scores.length, labels.size()); i++) {
            list.add(new ScoredLabel(labels.get(i), Math.max(0f, scores[i])));
        }
        list.sort((a, b) -> Float.compare(b.score, a.score));
        return list;
    }

    private float[] normalizeScores(float[] raw) {
        float[] scores = raw.clone();
        float sum = 0f;
        boolean hasNegative = false;
        for (float s : scores) {
            sum += s;
            if (s < 0f) {
                hasNegative = true;
            }
        }

        boolean needsSoftmax = hasNegative || sum <= 0.01f || sum > 1.5f;
        if (needsSoftmax) {
            float max = Float.NEGATIVE_INFINITY;
            for (float v : scores) {
                if (v > max) max = v;
            }
            float expSum = 0f;
            for (int i = 0; i < scores.length; i++) {
                scores[i] = (float) Math.exp(scores[i] - max);
                expSum += scores[i];
            }
            if (expSum > 0f) {
                for (int i = 0; i < scores.length; i++) {
                    scores[i] /= expSum;
                }
            }
            return scores;
        }

        if (sum > 0f) {
            for (int i = 0; i < scores.length; i++) {
                scores[i] /= sum;
            }
        }
        return scores;
    }

    private String extractCropName(String label) {
        String s = label.split("_")[0];
        return s.substring(0,1).toUpperCase() + s.substring(1).toLowerCase();
    }

    private String toDisplayLabel(String rawLabel) {
        String[] words = rawLabel.replace("_", " ").split("\\s+");
        StringBuilder builder = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) continue;
            if (builder.length() > 0) builder.append(' ');
            builder.append(word.substring(0, 1).toUpperCase(Locale.US));
            if (word.length() > 1) {
                builder.append(word.substring(1).toLowerCase(Locale.US));
            }
        }
        return builder.toString();
    }

    private String resolveSeverity(String label, float score) {
        if (label.toLowerCase(Locale.US).contains("healthy")) return "Low";
        return score > 0.75 ? "High" : "Medium";
    }

    private String generateDescription(String rawLabel, boolean lowConfidence) {
        String lower = rawLabel.toLowerCase(Locale.US);
        if (lower.contains("healthy")) return "The leaf appears to be healthy with no visible signs of infection.";
        if (lower.contains("spot") || lower.contains("sigatoka")) return "Visual patterns suggest the presence of spot-like lesions on the leaf surface.";
        if (lower.contains("rust")) return "The analysis detected rust-colored speckling, typically caused by fungal activity.";
        if (lower.contains("blight")) return "Symptoms indicate blight, which often appears as water-soaked or necrotic patches.";
        return "Model detected disease-related visual patterns in the leaf structure.";
    }

    private String generateTreatment(String rawLabel, boolean lowConfidence) {
        String lower = rawLabel.toLowerCase(Locale.US);
        if (lower.contains("healthy")) return "Continue regular monitoring and maintain balanced soil nutrition.";
        if (lower.contains("spot") || lower.contains("sigatoka")) return "Remove infected leaves, improve air circulation, and apply recommended fungicides.";
        if (lower.contains("rust")) return "Avoid overhead watering and apply sulfur-based sprays or appropriate fungicides.";
        if (lower.contains("blight")) return "Isolate infected plants, prune diseased areas, and apply copper-based treatments.";
        return "Retake a clearer image and consult local agricultural experts for a precise treatment plan.";
    }

    private ByteBuffer loadModelFile(Context context) throws IOException {
        try (AssetFileDescriptor fd = context.getAssets().openFd(MODEL_FILE);
             FileInputStream fis = new FileInputStream(fd.getFileDescriptor())) {
            return fis.getChannel().map(FileChannel.MapMode.READ_ONLY, fd.getStartOffset(), fd.getDeclaredLength());
        } catch (IOException mappedOpenFailure) {
            byte[] bytes = readAssetBytes(context, MODEL_FILE);
            ByteBuffer buffer = ByteBuffer.allocateDirect(bytes.length).order(ByteOrder.nativeOrder());
            buffer.put(bytes);
            buffer.rewind();
            return buffer;
        }
    }

    private byte[] readAssetBytes(Context context, String fileName) throws IOException {
        try (InputStream inputStream = context.getAssets().open(fileName)) {
            byte[] temp = new byte[16 * 1024];
            int read;
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            while ((read = inputStream.read(temp)) != -1) {
                output.write(temp, 0, read);
            }
            return output.toByteArray();
        }
    }

    private List<String> loadLabels(Context context) throws IOException {
        List<String> labels = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(context.getAssets().open(LABELS_FILE)))) {
            String line;
            while ((line = reader.readLine()) != null) if (!line.trim().isEmpty()) labels.add(line.trim());
        }
        return labels;
    }

    private static class ScoredLabel {
        final String raw; final float score;
        ScoredLabel(String r, float s) { raw = r; score = s; }
    }
}
