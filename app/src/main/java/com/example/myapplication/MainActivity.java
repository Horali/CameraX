package com.example.myapplication;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.label.ImageLabeling;
import com.google.mlkit.vision.label.ImageLabeler;
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements ObjectDetectionOverlay.OnObjectClickListener {

    private static final String TAG = "MainActivity";

    private PreviewView previewView;
    private ObjectDetectionOverlay overlayView;
    private DrawerLayout drawerLayout;
    private TextView sidebarObjectName;
    private TextView sidebarContent;
    private Button closeSidebarButton;

    private ExecutorService cameraExecutor;
    private ImageLabeler imageLabeler;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    Log.d(TAG, "Camera permission granted");
                    startCamera();
                } else {
                    Toast.makeText(this, "Camera permission is required", Toast.LENGTH_SHORT).show();
                    finish();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        previewView = findViewById(R.id.preview_view);
        overlayView = findViewById(R.id.overlay_view);
        drawerLayout = findViewById(R.id.drawer_layout);
        sidebarObjectName = findViewById(R.id.sidebar_object_name);
        sidebarContent = findViewById(R.id.sidebar_content);
        closeSidebarButton = findViewById(R.id.btn_close_sidebar);

        overlayView.setOnObjectClickListener(this);
        closeSidebarButton.setOnClickListener(v -> drawerLayout.closeDrawers());

        cameraExecutor = Executors.newSingleThreadExecutor();

        // Configure ML Kit Image Labeler
        ImageLabelerOptions options = new ImageLabelerOptions.Builder()
                .setConfidenceThreshold(0.5f)
                .build();
        imageLabeler = ImageLabeling.getClient(options);

        Log.d(TAG, "ML Kit Image Labeler initialized");

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            Log.d(TAG, "Camera permission already granted, starting camera");
            startCamera();
        } else {
            Log.d(TAG, "Requesting camera permission");
            requestPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                Log.d(TAG, "Camera provider obtained");
                bindCameraUseCases(cameraProvider);
            } catch (ExecutionException | InterruptedException e) {
                Log.e(TAG, "Error starting camera", e);
                Toast.makeText(this, "Error starting camera: " + e.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void bindCameraUseCases(@NonNull ProcessCameraProvider cameraProvider) {
        // Preview use case
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        // Wait for the view to be properly laid out before starting analysis
        previewView.post(() -> {
            int viewWidth = previewView.getWidth();
            int viewHeight = previewView.getHeight();

            Log.d(TAG, "PreviewView dimensions: " + viewWidth + "x" + viewHeight);

            // Image analysis use case
            ImageAnalysis imageAnalysis = new ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build();

            imageAnalysis.setAnalyzer(cameraExecutor, new ObjectDetectionAnalyzer(
                    imageLabeler,
                    overlayView,
                    viewWidth,
                    viewHeight
            ));

            CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;

            try {
                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(
                        this,
                        cameraSelector,
                        preview,
                        imageAnalysis
                );
                Log.d(TAG, "Camera bound successfully with preview and image labeling");
            } catch (Exception e) {
                Log.e(TAG, "Failed to bind camera", e);
                Toast.makeText(this, "Failed to bind camera: " + e.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onObjectClicked(String objectLabel) {
        Log.d(TAG, "Object clicked: " + objectLabel);
        new AlertDialog.Builder(this)
                .setTitle("Learn More")
                .setMessage("Ask SENOPATI about: " + objectLabel + "?")
                .setPositiveButton("Yes", (dialog, which) -> askSenopatiAboutObject(objectLabel))
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void askSenopatiAboutObject(String objectName) {
        sidebarObjectName.setText(objectName);
        sidebarContent.setText("🤖 SENOPATI is thinking...");
        drawerLayout.openDrawer(findViewById(R.id.senopati_sidebar));

        new android.os.Handler().postDelayed(() -> {
            String response = generateMockSenopatiResponse(objectName);
            sidebarContent.setText(response);
        }, 1500);
    }

    private String generateMockSenopatiResponse(String objectName) {
        return "Informasi tentang " + objectName + ":\n\n" +
                objectName + " adalah objek yang memiliki berbagai fungsi dan kegunaan. " +
                "Dalam konteks pendidikan, memahami " + objectName + " penting untuk " +
                "pengembangan pengetahuan praktis.\n\nKarakteristik utama:\n" +
                "• Dapat ditemukan di berbagai lingkungan\n" +
                "• Memiliki fungsi spesifik dalam kehidupan sehari-hari\n" +
                "• Relevan dengan pembelajaran di berbagai bidang\n\n" +
                "💡 Tips: Perhatikan detail dan fungsi dari " + objectName +
                " untuk memahami penerapannya lebih dalam!\n\n" +
                "(Respons ini akan digantikan dengan SENOPATI API ketika tersedia)";
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        cameraExecutor.shutdown();
        imageLabeler.close();
        Log.d(TAG, "Camera executor and image labeler closed");
    }
}