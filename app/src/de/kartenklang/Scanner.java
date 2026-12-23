package de.kartenklang;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.view.TextureView;

import java.util.List;

/** Kameravorschau, die QR-Codes liest. Nutzt die alte Camera-API: klein und auf allen Geräten vorhanden. */
@SuppressWarnings("deprecation")
final class Scanner extends TextureView implements TextureView.SurfaceTextureListener, Camera.PreviewCallback {
    interface Listener { void onCode(String text); void onScanError(String error); void onCameraError(); }

    private final Listener listener;
    private final QrDecoder decoder = new QrDecoder();
    private Camera camera;
    private Camera.Size size;
    private volatile boolean busy;
    private volatile int frameInImage = 400;
    /** Kantenlänge des gelben Rahmens auf dem Bildschirm in dp. */
    static final int FRAME_DP = 250;

    Scanner(Context c, Listener l) {
        super(c);
        listener = l;
        setSurfaceTextureListener(this);
    }

    private void open(SurfaceTexture st) {
        if (camera != null) return;
        try {
            int id = 0;
            Camera.CameraInfo info = new Camera.CameraInfo();
            for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
                Camera.getCameraInfo(i, info);
                if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) { id = i; break; }
            }
            Camera.getCameraInfo(id, info);
            camera = Camera.open(id);
            Camera.Parameters p = camera.getParameters();
            size = null;
            for (Camera.Size s : p.getSupportedPreviewSizes()) {
                if (s.width > 1920) continue;
                if (size == null || s.width * s.height > size.width * size.height) size = s;
            }
            if (size == null) size = p.getPreviewSize();
            p.setPreviewSize(size.width, size.height);
            List<String> modes = p.getSupportedFocusModes();
            if (modes != null && modes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            }
            camera.setParameters(p);
            camera.setDisplayOrientation(info.orientation); // App läuft nur im Hochformat
            camera.setPreviewTexture(st);
            camera.setPreviewCallback(this);
            camera.startPreview();
            fit();
        } catch (Exception e) {
            close();
            post(listener::onCameraError);
        }
    }

    /** Füllt die Ansicht aus, ohne das Bild zu verzerren. */
    private void fit() {
        if (size == null || getWidth() == 0) return;
        float vw = getWidth(), vh = getHeight(), pw = size.height, ph = size.width;
        float k = Math.max(vw / pw, vh / ph);
        frameInImage = Math.round(FRAME_DP * getResources().getDisplayMetrics().density / k);
        Matrix m = new Matrix();
        m.setScale(k * pw / vw, k * ph / vh, vw / 2, vh / 2);
        setTransform(m);
    }

    void close() {
        if (camera == null) return;
        camera.setPreviewCallback(null);
        try { camera.stopPreview(); } catch (RuntimeException ignored) { }
        camera.release();
        camera = null;
    }

    @Override public void onPreviewFrame(byte[] data, Camera c) {
        if (busy || data == null || size == null) return;
        busy = true;
        final int w = size.width, h = size.height;
        final int frame = frameInImage;
        final byte[] copy = data.clone();
        new Thread(() -> {
            try {
                String text = decoder.readCenter(copy, w, h, frame);
                if (text != null) post(() -> { if (camera != null) listener.onCode(text); });
            } catch (RuntimeException | LinkageError e) {
                post(() -> listener.onScanError(e.toString()));
            } finally {
                busy = false;
            }
        }).start();
    }

    @Override public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { open(st); }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { fit(); }
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { close(); return true; }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture st) { }
}
