package com.sameerasw.essentials.utils.backdrop;

import android.graphics.Rect;
import android.view.SurfaceControl;
import com.sameerasw.essentials.utils.backdrop.ILumaCallback;

interface ILumaSampler {
    void start(int key, int displayId, in @nullable SurfaceControl stopLayer, in Rect area, ILumaCallback callback) = 1;

    void stop(int key) = 2;

    void destroy() = 16777114;
}
