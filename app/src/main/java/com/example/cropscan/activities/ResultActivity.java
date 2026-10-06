package com.example.cropscan.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.util.Log;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.cropscan.R;
import com.example.cropscan.database.ScanRecord;
import com.example.cropscan.detection.DetectionCandidate;
import com.example.cropscan.detection.DetectionResult;
import com.example.cropscan.detection.DetectorProvider;
import com.example.cropscan.repository.ScanRepository;
import com.example.cropscan.utils.BottomNavHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;

import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ResultActivity extends AppCompatActivity {
    private static final String TAG = "ResultActivity";
    private static final float LOW_CONFIDENCE_THRESHOLD = 40f; // Matched with Detector

    private String imageUri;
    private ScanRepository repository;
    private MaterialButton btnSave;
    private TextView tvDisease;
    private TextView tvConfidence;
    private TextView tvTopPredictions;
    private TextView tvSeverity;
    private TextView tvDescription;
    private TextView tvTreatment;

    private String predictedDiseaseName;
    private float predictedConfidence;
    private String predictedCropType;
    private boolean detectionSuccessful;
    private final ExecutorService detectionExecutor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        imageUri = getIntent().getStringExtra("image_uri");
        if (imageUri == null && getIntent().getData() != null) {
            imageUri = getIntent().getData().toString();
        }
        ImageView ivResult = findViewById(R.id.ivResultImage);
        btnSave = findViewById(R.id.btnSaveHistory);
        if (getIntent().getBooleanExtra("from_history", false)) {
            btnSave.setVisibility(android.view.View.GONE);
        }
        MaterialButton btnScanAgain = findViewById(R.id.btnScanAgain);
        tvDisease = findViewById(R.id.tvDisease);
        tvConfidence = findViewById(R.id.tvConfidence);
        tvTopPredictions = findViewById(R.id.tvTopPredictions);
        tvSeverity = findViewById(R.id.tvSeverity);
        tvDescription = findViewById(R.id.tvDescription);
        tvTreatment = findViewById(R.id.tvTreatment);
        BottomNavigationView bottomNav = findViewById(R.id.bottomNav);

        if (imageUri != null) {
            Glide.with(this)
                    .load(Uri.parse(imageUri))
                    .skipMemoryCache(true)
                    .into(ivResult);
        }

        repository = new ScanRepository(this);
        setLoadingState();
        runDetection();

        if (bottomNav != null) {
            BottomNavHelper.setup(this, bottomNav, R.id.nav_scan);
        }

        btnSave.setOnClickListener(v -> {
            if (!detectionSuccessful) {
                showSnack(getString(R.string.analysis_unavailable));
                return;
            }

            String date = DateFormat.format("dd MMM yyyy, hh:mm a", new Date()).toString();
            String disease = predictedDiseaseName == null
                ? getString(R.string.result_pending_short)
                : predictedDiseaseName;
            
            ScanRecord record = new ScanRecord(
                imageUri == null ? "" : imageUri,
                disease,
                predictedConfidence,
                date,
                predictedCropType == null ? getString(R.string.crop_unknown) : predictedCropType,
                false
            );
            repository.insert(record, id -> runOnUiThread(() -> {
                showSnack(getString(R.string.saved_to_history));
                startActivity(new Intent(this, HistoryActivity.class));
                finish();
            }));
        });

        btnScanAgain.setOnClickListener(v -> {
            Intent intent = new Intent(this, ScanActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
            finish();
        });

        MaterialButton btnShareResult = findViewById(R.id.btnShareResult);
        btnShareResult.setOnClickListener(v -> {
            if (!detectionSuccessful) {
                showSnack(getString(R.string.analysis_unavailable));
                return;
            }
            String shareText = "CropScan Diagnosis:\n\n" +
                    "Disease: " + predictedDiseaseName + "\n" +
                    "Confidence: " + String.format(Locale.US, "%.1f%%", predictedConfidence) + "\n" +
                    "Severity: " + tvSeverity.getText() + "\n\n" +
                    "Treatment:\n" + tvTreatment.getText();

            Intent sendIntent = new Intent();
            sendIntent.setAction(Intent.ACTION_SEND);
            sendIntent.putExtra(Intent.EXTRA_TEXT, shareText);
            sendIntent.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_subject));
            sendIntent.setType("text/plain");

            Intent shareIntent = Intent.createChooser(sendIntent, null);
            startActivity(shareIntent);
        });

        MaterialButton btnSearchCure = findViewById(R.id.btnSearchCure);
        btnSearchCure.setOnClickListener(v -> {
            if (!detectionSuccessful || predictedDiseaseName == null) {
                showSnack(getString(R.string.analysis_unavailable));
                return;
            }
            String query = predictedDiseaseName + " treatment cure";
            Intent searchIntent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query)));
            startActivity(searchIntent);
        });
    }

    private void showSnack(String text) {
        Snackbar.make(findViewById(android.R.id.content), text, Snackbar.LENGTH_LONG).show();
    }

    private void setLoadingState() {
        predictedDiseaseName = getString(R.string.result_pending_short);
        predictedConfidence = 0f;
        predictedCropType = getString(R.string.crop_unknown);
        detectionSuccessful = false;

        tvDisease.setText(getString(R.string.analyzing_image));
        tvConfidence.setText(getString(R.string.confidence_percent, 0f));
        tvTopPredictions.setText(getString(R.string.detection_engine_message));
        tvSeverity.setText(getString(R.string.severity_low));
        tvSeverity.setBackgroundResource(R.drawable.bg_badge_low);
        tvDescription.setText(getString(R.string.analyzing_image));
        tvTreatment.setText(getString(R.string.please_wait));
        btnSave.setEnabled(false);
    }

    private void runDetection() {
        if (imageUri == null || imageUri.trim().isEmpty()) {
            showFailureState(new Exception("Image missing"));
            return;
        }

        detectionExecutor.execute(() -> {
            try {
                // Strictly use the provider which is configured for TFLite only
                DetectionResult result = DetectorProvider.getDetector().detect(this, Uri.parse(imageUri));
                runOnUiThread(() -> showDetectionResult(result));
            } catch (Throwable e) {
                Log.e(TAG, "Detection failed", e);
                runOnUiThread(() -> showFailureState(e));
            }
        });
    }

    private void showDetectionResult(DetectionResult result) {
        boolean lowConfidence = result.lowConfidence || result.confidencePercent < LOW_CONFIDENCE_THRESHOLD;

        predictedDiseaseName = result.diseaseName;
        predictedConfidence = result.confidencePercent;
        predictedCropType = result.cropType;
        detectionSuccessful = true;

        String diseaseDisplay = lowConfidence
                ? getString(R.string.uncertain_result_with_guess, result.diseaseName)
                : result.diseaseName;

        String descriptionText = result.description;
        String treatmentText = result.treatment;
        String severityText = result.severity;

        tvDisease.setText(getString(R.string.disease_format, diseaseDisplay));
        tvConfidence.setText(getString(R.string.confidence_percent, result.confidencePercent));
        tvTopPredictions.setText(formatTopPredictions(result.topPredictions));
        tvSeverity.setText(severityText);
        tvSeverity.setBackgroundResource(getSeverityBackground(severityText));
        tvDescription.setText(descriptionText);
        tvTreatment.setText(treatmentText);
        btnSave.setEnabled(true);
    }

    private void showFailureState(Throwable error) {
        predictedDiseaseName = getString(R.string.result_pending_short);
        predictedConfidence = 0f;
        predictedCropType = getString(R.string.crop_unknown);
        detectionSuccessful = false;

        String message = error != null ? error.getMessage() : "Unknown Error";
        tvDisease.setText(getString(R.string.disease_format, "Failed"));
        tvConfidence.setText(getString(R.string.confidence_percent, 0f));
        tvTopPredictions.setText(getString(R.string.error_format, message));
        tvSeverity.setText(getString(R.string.severity_low));
        tvSeverity.setBackgroundResource(R.drawable.bg_badge_low);
        tvDescription.setText(getString(R.string.analysis_unavailable));
        tvTreatment.setText(getString(R.string.retake_and_try));
        btnSave.setEnabled(false);
    }

    private String formatTopPredictions(List<DetectionCandidate> topPredictions) {
        if (topPredictions == null || topPredictions.isEmpty()) {
            return getString(R.string.top_predictions_unavailable);
        }

        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < topPredictions.size(); i++) {
            DetectionCandidate item = topPredictions.get(i);
            if (builder.length() > 0) {
                builder.append('\n');
            }
            builder.append(i + 1).append(". ").append(item.label).append(" - ")
                    .append(String.format(Locale.US, "%.1f%%", item.confidencePercent));
        }
        return builder.toString();
    }

    private int getSeverityBackground(String severity) {
        if ("High".equalsIgnoreCase(severity)) return R.drawable.bg_badge_high;
        if ("Medium".equalsIgnoreCase(severity)) return R.drawable.bg_badge_medium;
        return R.drawable.bg_badge_low;
    }

    @Override
    protected void onDestroy() {
        detectionExecutor.shutdown();
        super.onDestroy();
    }
}
