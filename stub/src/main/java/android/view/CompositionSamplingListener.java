package android.view;

import android.graphics.Rect;

import java.util.concurrent.Executor;

public abstract class CompositionSamplingListener {
    public CompositionSamplingListener(Executor executor) {
        throw new RuntimeException("Stub");
    }

    public abstract void onSampleCollected(float medianLuma);

    public static void register(CompositionSamplingListener listener, int displayId, SurfaceControl stopLayer, Rect samplingArea) {
        throw new RuntimeException("Stub");
    }

    public static void unregister(CompositionSamplingListener listener) {
        throw new RuntimeException("Stub");
    }
}
