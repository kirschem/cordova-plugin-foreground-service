package com.davidbriglio.foreground;

import android.content.Intent;
import android.content.Context;
import android.app.Service;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.IBinder;
import android.os.Bundle;
import android.annotation.TargetApi;
import android.os.Build;
import android.content.pm.ServiceInfo;
import android.content.SharedPreferences;

public class ForegroundService extends Service {

    private static final String DEFAULT_CHANNEL_ID = "foreground.service.channel";
    private static final String DEFAULT_CHANNEL_NAME = "Background Services";
    private static final String PREFS = "fgs_prefs";
    // keys we persist
    private static final String K_TITLE = "title";
    private static final String K_TEXT = "text";
    private static final String K_ICON = "icon";
    private static final String K_ID = "id";
    private static final String K_IMPORTANCE = "importance";
    private static final String K_CHANNEL_ID = "channelId";
    private static final String K_CHANNEL_NAME = "channelName";
    private static final String K_TYPE = "type";

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // Android may call us with a null Intent (process restart when returning START_STICKY).
        String action = intent != null ? intent.getAction() : null;
        Bundle extras = intent != null ? intent.getExtras() : null;

        if ("start".equals(action) || (action == null && extras != null)) {
            startPluginForegroundService(extras);
            return START_STICKY;
        } else if ("stop".equals(action)) {
            stopForeground(true);
            stopSelf();
            clearPersistedConfig();
            return START_NOT_STICKY;
        } else if (intent == null) {
            // Process was restarted and we got a null intent. Try to restore last config.
            Bundle restored = loadPersistedConfig();
            if (restored != null) {
                startPluginForegroundService(restored);
                return START_STICKY;
            } else {
                // Nothing to restore; avoid restart loops.
                stopSelf();
                return START_NOT_STICKY;
            }
        } else {
            // Unknown action: ignore safely.
            return START_STICKY;
        }
    }

    @TargetApi(26)
    private void startPluginForegroundService(Bundle extras) {
        Context context = getApplicationContext();
        NotificationManager nm = getSystemService(NotificationManager.class);

        // Determine channel ID/name (allow overrides from extras)
        String channelId = (extras != null && extras.getString(K_CHANNEL_ID) != null)
                ? extras.getString(K_CHANNEL_ID) : DEFAULT_CHANNEL_ID;
        String channelName = (extras != null && extras.getString(K_CHANNEL_NAME) != null)
                ? extras.getString(K_CHANNEL_NAME) : DEFAULT_CHANNEL_NAME;

        // Parse desired importance from extras (1=LOW [default], 2=DEFAULT, 3=HIGH)
        int importanceSetting = 1;
        try {
            if (extras != null && extras.get(K_IMPORTANCE) != null) {
                importanceSetting = Integer.parseInt((String) extras.get(K_IMPORTANCE));
            }
        } catch (Exception ignored) { /* keep default */ }

        int importance;
        switch (importanceSetting) {
            case 2:  importance = NotificationManager.IMPORTANCE_DEFAULT; break;
            case 3:  importance = NotificationManager.IMPORTANCE_HIGH; break;
            default: importance = NotificationManager.IMPORTANCE_LOW;  break;
        }

        // Create the channel IF missing. (Do NOT delete existing channels.)
        NotificationChannel existing = nm.getNotificationChannel(channelId);
        if (existing == null) {
            NotificationChannel ch = new NotificationChannel(channelId, channelName, importance);
            ch.setDescription("Enables background processing.");
            nm.createNotificationChannel(ch);
        }
        // Note: channel importance cannot be changed once created. Use a new channelId if needed.

        // Resolve small icon
        int icon = 0;
        if (extras != null && extras.getString(K_ICON) != null) {
            icon = getResources().getIdentifier(extras.getString(K_ICON), "drawable", context.getPackageName());
        }

        // Build notification
        CharSequence title = (extras != null && extras.get(K_TITLE) != null)
                ? (CharSequence) extras.get(K_TITLE) : "Running";
        CharSequence text  = (extras != null && extras.get(K_TEXT) != null)
                ? (CharSequence) extras.get(K_TEXT)  : "Background service active";

        Notification notification = new Notification.Builder(context, channelId)
                .setContentTitle(title)
                .setContentText(text)
                .setOngoing(true)
                .setSmallIcon(icon == 0 ? 17301514 : icon) // fallback to star icon
                .build();

        // Notification ID
        int id = 0;
        try {
            if (extras != null && extras.get(K_ID) != null) {
                id = Integer.parseInt((String) extras.get(K_ID));
            }
        } catch (Exception ignored) { /* keep default */ }
        int notifId = (id != 0) ? id : 197812504;

        // Foreground Service TYPE (defaults to mediaPlayback). Accepts pipe-separated list.
        int typeMask = resolveForegroundServiceType(extras);

        // Persist config so we can restore on null-intent restarts
        persistConfig(extras, channelId, channelName);

        // Promote to foreground (use the 3-arg overload on Android 10+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(notifId, notification, typeMask);
        } else {
            startForeground(notifId, notification);
        }
    }

    private int resolveForegroundServiceType(Bundle extras) {
        String typeStr = (extras != null) ? extras.getString(K_TYPE) : null;
        if (typeStr == null || typeStr.trim().isEmpty()) {
            return ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK;
        }
        int mask = 0;
        for (String raw : typeStr.split("\\|")) {
            String t = raw.trim();
            switch (t) {
                case "mediaPlayback":
                    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK; break;
                case "dataSync":
                    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC; break;
                case "connectedDevice":
                    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE; break;
                case "location":
                    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION; break;
                case "microphone":
                    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE; break;
                case "camera":
                    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA; break;
                case "phoneCall":
                    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL; break;
                case "mediaProjection":
                    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION; break;
                case "remoteMessaging":
                    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING; break;
                case "health":
                    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH; break;
                case "shortService":
                    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE; break;
                default:
                    // ignore unknown tokens
            }
        }
        return (mask == 0) ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK : mask;
    }

    private void persistConfig(Bundle extras, String channelId, String channelName) {
        if (extras == null) return;
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        SharedPreferences.Editor ed = sp.edit();
        ed.putString(K_TITLE, extras.getString(K_TITLE, null));
        ed.putString(K_TEXT, extras.getString(K_TEXT, null));
        ed.putString(K_ICON, extras.getString(K_ICON, null));
        ed.putString(K_ID, extras.getString(K_ID, null));
        ed.putString(K_IMPORTANCE, extras.getString(K_IMPORTANCE, null));
        ed.putString(K_CHANNEL_ID, channelId);
        ed.putString(K_CHANNEL_NAME, channelName);
        ed.putString(K_TYPE, extras.getString(K_TYPE, null));
        ed.apply();
    }

    private Bundle loadPersistedConfig() {
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (!sp.contains(K_CHANNEL_ID) && !sp.contains(K_TITLE) && !sp.contains(K_TEXT)) {
            return null;
        }
        Bundle b = new Bundle();
        b.putString(K_TITLE, sp.getString(K_TITLE, null));
        b.putString(K_TEXT, sp.getString(K_TEXT, null));
        b.putString(K_ICON, sp.getString(K_ICON, null));
        b.putString(K_ID, sp.getString(K_ID, null));
        b.putString(K_IMPORTANCE, sp.getString(K_IMPORTANCE, "1"));
        b.putString(K_CHANNEL_ID, sp.getString(K_CHANNEL_ID, DEFAULT_CHANNEL_ID));
        b.putString(K_CHANNEL_NAME, sp.getString(K_CHANNEL_NAME, DEFAULT_CHANNEL_NAME));
        b.putString(K_TYPE, sp.getString(K_TYPE, "mediaPlayback"));
        return b;
    }

    private void clearPersistedConfig() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().clear().apply();
    }

    @Override
    public IBinder onBind(Intent intent) {
        throw new UnsupportedOperationException("Not yet implemented");
    }
}
