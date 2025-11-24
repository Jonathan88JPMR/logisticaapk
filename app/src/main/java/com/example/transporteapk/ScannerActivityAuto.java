package com.example.transporteapk;

import android.content.pm.PackageManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.util.Log;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import android.media.AudioManager;
import android.media.ToneGenerator;

public class ScannerActivityAuto extends AppCompatActivity {

    private PreviewView previewView;
    private Camera camera;
    private ExecutorService cameraExecutor;
    public static WebView webViewRef;
    private static final int REQUEST_CAMERA_PERMISSION = 1001;
    private ToneGenerator toneGenerator;

    // 🔥 variable para controlar linterna
    private boolean linternaEncendida = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        toneGenerator = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
        setContentView(R.layout.activity_scanner);

        previewView = findViewById(R.id.previewView);
        cameraExecutor = Executors.newSingleThreadExecutor();

        // ✅ BOTÓN DE CERRAR FUNCIONAL
        Button btnCerrar = findViewById(R.id.btnCerrar);
        btnCerrar.setOnClickListener(v -> cerrarScanner());

        // 🔥 BOTÓN LINTERNAS FUNCIONAL
        Button btnLinterna = findViewById(R.id.btnLinterna);
        btnLinterna.setEnabled(true); // ahora sí activo
        btnLinterna.setOnClickListener(v -> toggleLinterna());

        if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        } else {
            ActivityCompat.requestPermissions(
                    this,
                    new String[]{android.Manifest.permission.CAMERA},
                    REQUEST_CAMERA_PERMISSION
            );
        }
    }

    private void cerrarScanner() {
        if (cameraExecutor != null && !cameraExecutor.isShutdown()) {
            cameraExecutor.shutdown();
        }
        finish(); // solo cierra la actividad, no la app
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        if (requestCode == REQUEST_CAMERA_PERMISSION &&
                grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                ImageAnalysis imageAnalysis =
                        new ImageAnalysis.Builder()
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .build();

                imageAnalysis.setAnalyzer(cameraExecutor, this::processImageProxy);

                CameraSelector cameraSelector = new CameraSelector.Builder()
                        .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                        .build();

                cameraProvider.unbindAll();
                camera = cameraProvider.bindToLifecycle(
                        this, cameraSelector, preview, imageAnalysis);

            } catch (ExecutionException | InterruptedException e) {
                Log.e("ScannerAuto", "Error al iniciar cámara", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void processImageProxy(ImageProxy image) {
        @SuppressWarnings("UnsafeOptInUsageError")
        InputImage inputImage = InputImage.fromMediaImage(
                image.getImage(), image.getImageInfo().getRotationDegrees());

        BarcodeScanning.getClient().process(inputImage)
                .addOnSuccessListener(this::handleBarcodes)
                .addOnCompleteListener(task -> image.close());
    }

    private void handleBarcodes(List<Barcode> barcodes) {
        for (Barcode barcode : barcodes) {
            String valor = barcode.getRawValue();
            if (valor != null) {

                enviarYSalir(valor); // solo 1 lectura
                break;
            }
        }
    }

    private void enviarYSalir(String codigo) {

        Log.d("ScannerAuto", "Código leído: " + codigo);

        // Beep
        if (toneGenerator != null) {
            toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 150);
        }

        // Enviar al WebView
        if (webViewRef != null) {
            runOnUiThread(() -> webViewRef.evaluateJavascript(
                    "window.onDniLeido && window.onDniLeido(\"" + codigo + "\")",
                    null
            ));
        }

        cerrarScanner(); // cierre ordenado
    }

    // 🔥 FUNCIONALIDAD DE LA LINTERNA
    private void toggleLinterna() {
        if (camera != null && camera.getCameraInfo().hasFlashUnit()) {
            linternaEncendida = !linternaEncendida;
            camera.getCameraControl().enableTorch(linternaEncendida);
        } else {
            Toast.makeText(this, "Este dispositivo no tiene flash", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) cameraExecutor.shutdown();
        if (toneGenerator != null) toneGenerator.release();
    }
}
