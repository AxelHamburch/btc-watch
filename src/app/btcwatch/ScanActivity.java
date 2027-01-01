package app.btcwatch;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.List;

/**
 * Camera view that returns the first Bitcoin address found in a QR code.
 * Uses the old camera API on purpose: deprecated, but it works everywhere with a fraction of the code.
 */
@SuppressWarnings("deprecation")
public class ScanActivity extends Activity implements SurfaceHolder.Callback, Camera.PreviewCallback {
    static final String ADDRESS = "address";

    private FrameLayout root;
    private TextView hint;
    private SurfaceView view;
    private Camera camera;   // null while paused
    private Camera.Size size;
    private boolean asked;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Language.apply(base));
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        root.setFitsSystemWindows(true);
        hint = new TextView(this);
        hint.setText(R.string.scan_hint);
        hint.setTextColor(Color.WHITE);
        hint.setBackgroundColor(0x99000000);
        hint.setGravity(Gravity.CENTER);
        int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        hint.setPadding(pad, pad, pad, pad);
        root.addView(hint, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            start();
        } else if (!asked) {
            asked = true;
            requestPermissions(new String[] {Manifest.permission.CAMERA}, 1);
        }
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        // if granted, onResume follows and starts the camera
        if (results.length == 0 || results[0] != PackageManager.PERMISSION_GRANTED) {
            fail(R.string.camera_denied);
        }
    }

    @Override
    protected void onPause() {
        if (camera != null) {
            camera.setPreviewCallback(null);
            camera.release();
            camera = null;
            root.removeView(view);
        }
        super.onPause();
    }

    private void start() {
        int id = 0;
        Camera.CameraInfo info = new Camera.CameraInfo();
        int count = Camera.getNumberOfCameras();
        for (int i = count - 1; i >= 0; i--) {
            Camera.getCameraInfo(i, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) id = i;
        }
        int rotated;
        try {
            if (count == 0) throw new RuntimeException("no camera");
            Camera.getCameraInfo(id, info);
            camera = Camera.open(id);
            rotated = configure(info);
        } catch (RuntimeException e) {
            // the API reports a busy or blocked camera this way
            if (camera != null) camera.release();
            camera = null;
            fail(R.string.camera_unavailable);
            return;
        }
        boolean upright = rotated % 180 != 0;
        int w = upright ? size.height : size.width, h = upright ? size.width : size.height;
        view = new SurfaceView(this) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                // largest size with the camera's aspect ratio
                int maxW = MeasureSpec.getSize(widthSpec), maxH = MeasureSpec.getSize(heightSpec);
                if (maxW * h > maxH * w) setMeasuredDimension(maxH * w / h, maxH);
                else setMeasuredDimension(maxW, maxW * h / w);
            }
        };
        view.getHolder().addCallback(this);
        root.addView(view, 0, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
    }

    /** Returns by how many degrees the camera image is turned for display. */
    private int configure(Camera.CameraInfo info) {
        Camera.Parameters p = camera.getParameters();
        // about 1280x720 is sharp enough for QR codes and quick to decode
        size = p.getPreviewSize();
        for (Camera.Size s : p.getSupportedPreviewSizes()) {
            if (distance(s) < distance(size)) size = s;
        }
        p.setPreviewSize(size.width, size.height);
        List<String> focus = p.getSupportedFocusModes();
        if (focus != null && focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
            p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
        }
        camera.setParameters(p);

        int rotation = getWindowManager().getDefaultDisplay().getRotation();
        int degrees = rotation == Surface.ROTATION_90 ? 90 : rotation == Surface.ROTATION_180 ? 180
                : rotation == Surface.ROTATION_270 ? 270 : 0;
        boolean front = info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT;
        int turn = front ? (720 - info.orientation - degrees) % 360
                : (info.orientation - degrees + 360) % 360;
        camera.setDisplayOrientation(turn);
        return turn;
    }

    private static int distance(Camera.Size s) {
        return Math.abs(s.width * s.height - 1280 * 720);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        if (camera == null) return;
        try {
            camera.setPreviewDisplay(holder);
            camera.startPreview();
            camera.setOneShotPreviewCallback(this);
        } catch (IOException | RuntimeException e) {
            fail(R.string.camera_unavailable);
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) { }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) { }

    @Override
    public void onPreviewFrame(byte[] frame, Camera source) {
        int width = size.width, height = size.height;
        new Thread(() -> {
            // the NV21 frame starts with the grayscale image
            String text = Qr.decode(frame, width, height);
            String address = Logic.normalize(text);
            runOnUiThread(() -> {
                if (camera != source) return;
                if (address != null) {
                    setResult(RESULT_OK, new Intent().putExtra(ADDRESS, address));
                    finish();
                    return;
                }
                if (text != null) hint.setText(R.string.scan_invalid);
                // next frame only now, so frames never pile up
                camera.setOneShotPreviewCallback(this);
            });
        }).start();
    }

    private void fail(int message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        finish();
    }
}
