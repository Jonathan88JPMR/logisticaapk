package com.example.transporteapk;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import androidx.camera.core.Camera;
import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;

public class CamaraBridge {
    private Activity activity;
    private static Camera camera; // Cámara global para controlar torch

    public CamaraBridge(Activity activity) {
        this.activity = activity;
    }

    @JavascriptInterface
    public void leerDnis() {
        Intent intent = new Intent(activity, ScannerActivity.class);
        activity.startActivity(intent);
    }

    @JavascriptInterface
    public void toggleTorch(boolean encender) {
        if (camera != null && camera.getCameraInfo().hasFlashUnit()) {
            camera.getCameraControl().enableTorch(encender);
        }
    }

    @JavascriptInterface
    public void savePdf(String base64, String filename) {
        try {
            byte[] pdfAsBytes = Base64.decode(base64, Base64.DEFAULT);
            File file = new File(activity.getExternalFilesDir(null), filename); // 🔹 usar activity
            FileOutputStream fos = new FileOutputStream(file);
            fos.write(pdfAsBytes);
            fos.close();

            // Abrir con un visor de PDF externo
            Uri uri = FileProvider.getUriForFile(activity,
                    activity.getPackageName() + ".provider", file);

            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/pdf");
            intent.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NO_HISTORY);
            activity.startActivity(intent);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void setCamera(Camera cam) {
        camera = cam;
    }
}
