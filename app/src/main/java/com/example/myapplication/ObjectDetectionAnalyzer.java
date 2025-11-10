package com.example.myapplication;

import android.graphics.RectF;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.camera.core.ExperimentalGetImage;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.label.ImageLabel;
import com.google.mlkit.vision.label.ImageLabeler;

import java.util.ArrayList;
import java.util.List;

public class ObjectDetectionAnalyzer implements ImageAnalysis.Analyzer {

    private static final String TAG = "ObjectDetectionAnalyzer";

    private final ImageLabeler labeler;
    private final ObjectDetectionOverlay overlay;
    private int viewWidth;
    private int viewHeight;
    private long lastTime = 0;
    private static final long INTERVAL = 500;

    private int frameCount = 0;
    private int labelCount = 0;

    // Smoothing: Keep labels for multiple frames
    private List<ObjectDetectionOverlay.DetectedObjectInfo> lastLabels = new ArrayList<>();
    private int framesSinceLastLabel = 0;
    private static final int FRAMES_TO_KEEP = 3;

    public ObjectDetectionAnalyzer(ImageLabeler lbl, ObjectDetectionOverlay ov,
                                   int w, int h) {
        this.labeler = lbl;
        this.overlay = ov;
        this.viewWidth = w;
        this.viewHeight = h;
        Log.d(TAG, "ObjectDetectionAnalyzer initialized with image labeling: " + w + "x" + h);
    }

    @androidx.camera.core.ExperimentalGetImage
    @Override
    public void analyze(@NonNull ImageProxy proxy) {
        long now = System.currentTimeMillis();

        frameCount++;
        framesSinceLastLabel++;

        if (frameCount % 30 == 0) {
            Log.d(TAG, "Frame: " + frameCount + ", Labels found: " + labelCount);
        }

        if (now - lastTime < INTERVAL) {
            proxy.close();
            return;
        }
        lastTime = now;

        android.media.Image img = proxy.getImage();
        if (img == null) {
            if (framesSinceLastLabel <= FRAMES_TO_KEEP) {
                final List<ObjectDetectionOverlay.DetectedObjectInfo> labelsToShow = lastLabels;
                overlay.post(() -> overlay.updateDetections(labelsToShow));
            }
            proxy.close();
            return;
        }

        try {
            int rotationDegrees = proxy.getImageInfo().getRotationDegrees();
            InputImage image = InputImage.fromMediaImage(img, rotationDegrees);

            labeler.process(image)
                    .addOnSuccessListener(labels -> {
                        List<ObjectDetectionOverlay.DetectedObjectInfo> infos = new ArrayList<>();

                        Log.d(TAG, "ML Kit returned " + labels.size() + " labels");

                        for (ImageLabel label : labels) {
                            String text = label.getText();
                            float confidence = label.getConfidence();

                            Log.d(TAG, "  - Label: " + text + ", Confidence: " + confidence);

                            if (confidence > 0.5f) {
                                RectF bbox = new RectF(
                                        viewWidth * 0.1f,
                                        viewHeight * 0.1f,
                                        viewWidth * 0.9f,
                                        viewHeight * 0.9f
                                );

                                infos.add(new ObjectDetectionOverlay.DetectedObjectInfo(bbox, text, confidence));
                                labelCount++;
                            }
                        }

                        if (infos.size() > 0) {
                            lastLabels = infos;
                            framesSinceLastLabel = 0;
                            Log.d(TAG, "Updating overlay with " + infos.size() + " labels");
                        } else {
                            if (framesSinceLastLabel <= FRAMES_TO_KEEP) {
                                infos = lastLabels;
                            } else {
                                lastLabels.clear();
                            }
                        }

                        final List<ObjectDetectionOverlay.DetectedObjectInfo> labelsToShow = infos;
                        overlay.post(() -> overlay.updateDetections(labelsToShow));
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "ML Kit labeling failed", e);
                    })
                    .addOnCompleteListener(t -> proxy.close());
        } catch (Exception e) {
            Log.e(TAG, "Error processing image", e);
            proxy.close();
        }
    }
}