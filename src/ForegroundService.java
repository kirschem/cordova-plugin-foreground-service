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

public class ForegroundService extends Service {
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if ("start".equals(intent.getAction())) {
            // Start the service
            startPluginForegroundService(intent.getExtras());
        } else {
            // Stop the service
            stopForeground(true);
            stopSelf();
        }

        return START_STICKY;
    }

    @TargetApi(26)
    private void startPluginForegroundService(Bundle extras) {
        Context context = getApplicationContext();

        // Delete notification channel if it already exists
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);

        // Prevent RuntimeException: Not allowed to delete channel with a foreground service
        try {
            manager.deleteNotificationChannel("foreground.service.channel");
        } catch(Exception e) {
            e.printStackTrace();
        }

        // Get notification channel importance
        Integer importance;
        try {
            importance = Integer.parseInt((String) extras.get("importance"));
        } catch (NumberFormatException e) {
            importance = 1;
        }

        switch(importance) {
            case 2:
                importance = NotificationManager.IMPORTANCE_DEFAULT;
                break;
            case 3:
                importance = NotificationManager.IMPORTANCE_HIGH;
                break;
            default:
                importance = NotificationManager.IMPORTANCE_LOW;
            // Not using IMPORTANCE_MIN because we want the notification to be visible
        }

        // Create notification channel
        NotificationChannel channel = new NotificationChannel("foreground.service.channel", "Background Services", importance);
        channel.setDescription("Enables background processing.");
        getSystemService(NotificationManager.class).createNotificationChannel(channel);

        // Get notification icon
        int icon = getResources().getIdentifier((String) extras.get("icon"), "drawable", context.getPackageName());

        // Make notification
        Notification notification = new Notification.Builder(context, "foreground.service.channel")
            .setContentTitle((CharSequence) extras.get("title"))
            .setContentText((CharSequence) extras.get("text"))
            .setOngoing(true)
            .setSmallIcon(icon == 0 ? 17301514 : icon) // Default is the star icon
            .build();

        // Get notification ID
        Integer id;
        try {
            id = Integer.parseInt((String) extras.get("id"));
        } catch (NumberFormatException e) {
            id = 0;
        }

        // Resolve foreground service type (defaults to mediaPlayback)
        int type = resolveForegroundServiceType(extras);

        // Put service in foreground and show notification (id of 0 is not allowed)
        int notifId = (id != 0) ? id : 197812504;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ requires the type to be passed at runtime (Android 14+ enforces this)
            startForeground(notifId, notification, type);
        } else {
            // Pre-Android 10 fallback
            startForeground(notifId, notification);
        }
    }

    /**
     * Map extras["type"] (e.g. "mediaPlayback|dataSync") to the ServiceInfo bitmask.
     * If absent/empty, default to MEDIA_PLAYBACK to support audio apps without JS changes.
     */
    private int resolveForegroundServiceType(Bundle extras) {
        String typeStr = (extras != null) ? extras.getString("type") : null;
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

    @Override
    public IBinder onBind(Intent intent) {
        throw new UnsupportedOperationException("Not yet implemented");
    }
}
