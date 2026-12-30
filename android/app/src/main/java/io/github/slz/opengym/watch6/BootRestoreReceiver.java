package io.github.slz.opengym.watch6;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restores the foreground watch relay service after device reboot or app upgrade. */
public final class BootRestoreReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String act = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(act) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(act)) {
            return;
        }
        boolean keepAlive = context.getSharedPreferences("opengym_bridge", Context.MODE_PRIVATE)
                .getBoolean("keep_alive", true);
        if (keepAlive) {
            RelaySyncService.start(context);
        }
    }
}
