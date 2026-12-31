package com.sameerasw.island.bridge.api;

import android.os.Bundle;

// Add new methods at the end only, both apps update separately
oneway interface IIslandClient {
    void openBrief();
    void openHub();
    void showDismissed();
    void onStatusChanged(in Bundle status);
    void onBackdropChanged(int backdrop);
    void setIslandEnabled(boolean enabled);
    void setDuoEnabled(boolean enabled);
    void showSwipeHint(boolean shown, boolean expandsApp, float proximity);
}
