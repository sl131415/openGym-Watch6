package io.github.slz.opengym.watch6;

import android.app.Application;

/** Singleton holder for the Xiaomi Wear Interconnect relay bridge. */
public final class OpenGymApp extends Application {
    public WatchRelayBridge bridge;

    @Override
    public void onCreate() {
        super.onCreate();
        bridge = new WatchRelayBridge(this);
    }
}
