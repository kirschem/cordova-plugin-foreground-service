diff --git a/src/android/com/davidbriglio/foreground/ForegroundService.java b/src/android/com/davidbriglio/foreground/ForegroundService.java
index 1111111..2222222 100644
--- a/src/android/com/davidbriglio/foreground/ForegroundService.java
+++ b/src/android/com/davidbriglio/foreground/ForegroundService.java
@@ -8,6 +8,8 @@ import android.os.IBinder;
 import android.os.Bundle;
 import android.annotation.TargetApi;
+import android.os.Build;
+import android.content.pm.ServiceInfo;
 
 public class ForegroundService extends Service {
     @Override
@@ -78,9 +80,44 @@ public class ForegroundService extends Service {
         } catch (NumberFormatException e) {
             id = 0;
         }
 
-        // Put service in foreground and show notification (id of 0 is not allowed)
-        startForeground(id != 0 ? id : 197812504, notification);
+        // Resolve foreground service type (defaults to mediaPlayback)
+        int type = resolveForegroundServiceType(extras);
+
+        // Put service in foreground and show notification (id of 0 is not allowed)
+        int notifId = (id != 0) ? id : 197812504;
+        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
+            startForeground(notifId, notification, type);
+        } else {
+            startForeground(notifId, notification);
+        }
     }
 
+    private int resolveForegroundServiceType(Bundle extras) {
+        String typeStr = (extras != null) ? extras.getString("type") : null;
+        if (typeStr == null || typeStr.trim().isEmpty()) {
+            return ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK;
+        }
+        int mask = 0;
+        for (String raw : typeStr.split("\\|")) {
+            String t = raw.trim();
+            switch (t) {
+                case "mediaPlayback":    mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK; break;
+                case "dataSync":         mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC; break;
+                case "connectedDevice":  mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE; break;
+                case "location":         mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION; break;
+                case "microphone":       mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE; break;
+                case "camera":           mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA; break;
+                case "phoneCall":        mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL; break;
+                case "mediaProjection":  mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION; break;
+                case "remoteMessaging":  mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING; break;
+                case "health":           mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH; break;
+                case "shortService":     mask |= ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE; break;
+                default: /* ignore */    break;
+            }
+        }
+        return (mask == 0) ? ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK : mask;
+    }
+
     @Override
     public IBinder onBind(Intent intent) {
         throw new UnsupportedOperationException("Not yet implemented");
