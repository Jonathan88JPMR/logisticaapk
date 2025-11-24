package com.example.transporteapk;

import android.app.Activity;
import android.content.Intent;
import android.webkit.JavascriptInterface;
import androidx.camera.core.Camera;

public class CamaraBridgeAuto {
    private Activity activity;
    private static Camera camera;

    public CamaraBridgeAuto(Activity activity) {
        this.activity = activity;
    }

    @JavascriptInterface
    public void leerDnisAuto() {
        Intent intent = new Intent(activity, ScannerActivityAuto.class);
        activity.startActivity(intent);
    }

    @JavascriptInterface
    public void toggleTorch(boolean encender) {
        if (camera != null && camera.getCameraInfo().hasFlashUnit()) {
            camera.getCameraControl().enableTorch(encender);
        }
    }

    public static void setCamera(Camera cam) {
        camera = cam;
    }
}
