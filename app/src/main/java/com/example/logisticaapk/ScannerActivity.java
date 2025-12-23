package com.example.logisticaapk;

import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.util.Base64;
import android.util.Log;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.CameraState;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.media.AudioManager;

public class ScannerActivity extends AppCompatActivity {
    private PreviewView previewView;
    private Camera camera;
    private ExecutorService cameraExecutor;
    public static WebView webViewRef; // referencia al WebView principal
    private static final int REQUEST_CAMERA_PERMISSION = 1001;
    private ToneGenerator toneGenerator;
    private Button BtnFoto;
    private int contador = 0;
    private final Set<String> codigosEscaneados = new HashSet<>();
    private boolean linternaEncendida = false;
    private ImageCapture imageCapture;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        toneGenerator = new ToneGenerator(AudioManager.STREAM_MUSIC, 100); // 100 = volumen
        setContentView(R.layout.activity_scanner);

        previewView = findViewById(R.id.previewView);
        cameraExecutor = Executors.newSingleThreadExecutor();

        // 🔹 Botón para cerrar la cámara
        Button btnCerrar = findViewById(R.id.btnCerrar);
        btnCerrar.setOnClickListener(v -> cerrarScanner());

        BtnFoto = findViewById(R.id.btnFoto);
        BtnFoto.setOnClickListener(v -> tomarFoto(BtnFoto));

        // 🔹 Botón para encender/apagar linterna
        Button btnLinterna = findViewById(R.id.btnLinterna);
        btnLinterna.setOnClickListener(v -> toggleLinterna(btnLinterna));

        // 🔹 Verificar permisos de cámara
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

    private void toggleLinterna(Button btnLinterna) {
        if (camera != null && camera.getCameraInfo().hasFlashUnit()) {
            linternaEncendida = !linternaEncendida;
            camera.getCameraControl().enableTorch(linternaEncendida);
            btnLinterna.setText(linternaEncendida ? "Apagar Linterna" : "Encender Linterna");
        } else {
            Toast.makeText(this, "Tu dispositivo no tiene linterna", Toast.LENGTH_SHORT).show();
        }
    }

    private void tomarFoto(Button btnFoto){
        if (camera == null || imageCapture == null) {
            Log.e("Camara", "No se puede tomar foto porque camera o imageCapture es null.");
            return;
        }

        CameraState cameraState = camera.getCameraInfo().getCameraState().getValue();
        if (cameraState == null || cameraState.getType() != CameraState.Type.OPEN) {
            Log.e("Camara", "La cámara no está lista.");
            return;
        }

        File archivo = new File(
                getExternalFilesDir(null),
                "foto_" + System.currentTimeMillis() + ".jpg"
        );

        ImageCapture.OutputFileOptions opciones =
                new ImageCapture.OutputFileOptions.Builder(archivo).build();

        imageCapture.takePicture(
                opciones,
                ContextCompat.getMainExecutor(this),
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults outputFileResults) {
                        Log.d("Camara", "Foto guardada en: " + archivo.getAbsolutePath());
                        Toast.makeText(ScannerActivity.this, "¡Foto tomada!", Toast.LENGTH_SHORT).show();

                        // 🚀 1. Leer foto a Bitmap
                        Bitmap bitmap = BitmapFactory.decodeFile(archivo.getAbsolutePath());

                        // 🚀 2. Convertir a Base64
                        ByteArrayOutputStream stream = new ByteArrayOutputStream();
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream);
                        String base64 = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP);

                        // 🚀 3. Enviar al WebView
                        if (webViewRef != null) {
                            runOnUiThread(() -> {
                                webViewRef.evaluateJavascript(
                                        "window.onPhoto && window.onPhoto('data:image/jpeg;base64," + base64 + "')",
                                        null
                                );
                            });
                        }
                        cerrarScanner();
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exc) {
                        Log.e("Camara", "Error al tomar foto: " + exc.getMessage());
                    }
                }
        );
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
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CAMERA_PERMISSION &&
                grantResults.length > 0 &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera();
        }
    }

    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture =
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                // PREVIEW
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                // CAPTURA DE FOTO
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build();

                // SELECTOR DE CÁMARA TRASERA
                CameraSelector cameraSelector = new CameraSelector.Builder()
                        .requireLensFacing(CameraSelector.LENS_FACING_BACK)
                        .build();

                // IMPORTANTE: BIND DE LA CÁMARA
                cameraProvider.unbindAll();
                camera = cameraProvider.bindToLifecycle(
                        this,
                        cameraSelector,
                        preview,
                        imageCapture
                );

                // Pasar instancia al bridge (si la usas)
                CamaraBridge.setCamera(camera);

            } catch (ExecutionException | InterruptedException e) {
                Log.e("ScannerActivity", "Error al iniciar cámara", e);
            }
        }, ContextCompat.getMainExecutor(this));
    }


    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
        if (toneGenerator != null) {
            toneGenerator.release();
            toneGenerator = null;
        }
    }
}
