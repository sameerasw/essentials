package com.sameerasw.island.bridge.api;

import android.graphics.Rect;
import android.os.Bundle;
import android.view.SurfaceControl;

import com.sameerasw.island.bridge.api.IIslandClient;

// Add new methods at the end only, both apps update separately
interface IIslandBridge {
    int getVersion();
    // Returns null until the user approves the caller
    Bundle connect(IIslandClient client);
    oneway void reportState(boolean running, boolean dismissible, boolean dismissed);
    oneway void hideStatusBar(in List<String> flags);
    oneway void suppressHeadsUp(boolean suppressed);
    oneway void setRingerMode(int mode);
    oneway void openMediaOutput();
    oneway void runLongPressAction();
    boolean setBrightness(float value);
    boolean isChargeLimited();
    List<Bundle> getBluetoothBatteries();
    boolean isAppFrozen(String packageName);
    boolean unfreezeApp(String packageName);
    boolean openAsBubble(String packageName);
    Bundle getActiveMode();
    boolean isHotspotEnabled();
    Bundle getHotspotUsage();
    String getVpnOwner();
    String exportIslandConfig();
    oneway void reportDuo(boolean running);
    oneway void runDuoAction(String gesture);
    // Reports through onBackdropChanged until stopped. The layer is the caller's own window, which is left out
    oneway void startBackdrop(int displayId, in @nullable SurfaceControl layer, in Rect area);
    oneway void stopBackdrop();
    // Tells that the client can be switched on and off from here, and whether its Duo is in use
    oneway void reportSwitches(boolean duo);
}
