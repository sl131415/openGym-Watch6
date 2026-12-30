package io.github.slz.opengym.watch6;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import androidx.annotation.Nullable;

/** Lightweight foreground service that keeps the watch Bluetooth link alive and refreshes readiness. */
public final class RelaySyncService extends Service {
    private static final String CHANNEL_ID = "opengym_bridge_channel";
    private static final int NOTIF_ID = 601;
    private static final long REFRESH_MS = 15 * 60 * 1000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable periodicSync = new Runnable() {
        @Override
        public void run() {
            WatchRelayBridge bridge = ((OpenGymApp) getApplication()).bridge;
            if (!bridge.isWatchConnected()) bridge.connectWatch(false);
            else if (bridge.isPaired()) bridge.syncReadinessToWatch();
            handler.postDelayed(this, REFRESH_MS);
        }
    };

    public static void start(Context ctx) {
        Intent intent = new Intent(ctx, RelaySyncService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(intent);
        else ctx.startService(intent);
    }

    public static void stop(Context ctx) {
        ctx.stopService(new Intent(ctx, RelaySyncService.class));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        ensureChannel();
        startForeground(NOTIF_ID, buildNotification("openGym 腕上桥后台互联运行中"));
        handler.postDelayed(periodicSync, REFRESH_MS);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(periodicSync);
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }

    private void ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "openGym 手表互联", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            getSystemService(NotificationManager.class).createNotificationChannel(ch);
        }
    }

    private Notification buildNotification(String text) {
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        return b.setSmallIcon(R.drawable.ic_pulse)
                .setContentTitle("openGym 腕上桥 · SLZ")
                .setContentText(text)
                .setOngoing(true)
                .setContentIntent(pi)
                .build();
    }
}
