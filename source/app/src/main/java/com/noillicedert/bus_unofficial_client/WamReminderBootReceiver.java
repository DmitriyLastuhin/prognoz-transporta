package com.noillicedert.bus_unofficial_client;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Восстанавливает активные напоминания после перезагрузки.
 *
 * Само напоминание хранится в SharedPreferences и переживает перезагрузку,
 * но foreground-служба без BOOT_COMPLETED-приёма автоматически не запускается.
 */
public final class WamReminderBootReceiver extends BroadcastReceiver {
    private static final String TAG = "WamReminderBoot";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null
                || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        try {
            WamReminderStore.removeExpired(context, System.currentTimeMillis());
            int count = WamReminderStore.load(context).size();
            if (count > 0) {
                WamReminderService.start(context);
                Log.i(TAG, "restored reminders after boot: " + count);
            }
        } catch (Exception | LinkageError error) {
            Log.w(TAG, "не удалось восстановить напоминания", error);
        }
    }
}
