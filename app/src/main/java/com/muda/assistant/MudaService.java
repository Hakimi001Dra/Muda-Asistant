package com.muda.assistant;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

public class MudaService extends Service {
    private static final String CHANNEL_ID = "MudaAssistantChannel";
    private VoskHelper voskHelper;

    @Override
    public void onCreate() {
        super.onCreate();
        voskHelper = new VoskHelper(this);
        createNotificationChannel();
        
        // Android 14 Requirement: Foreground service type must be specified
        Notification notification = getNotification("Muda Assistant is active");
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(1, notification);
        }
        
        voskHelper.initModel(() -> {
            updateNotification("Listening for 'Hey Muda'...");
            startVosk();
        });
    }

    private void startVosk() {
        if (!voskHelper.isModelReady()) {
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(this::startVosk, 2000);
            return;
        }

        // Strict grammar for wake-word to minimize battery usage and false positives
        String grammar = "[\"hey muda\", \"muda\", \"assistant\", \"buddy\", \"moodle\", \"moody\", \"mother\", \"[unk]\"]";

        voskHelper.startListening(grammar, new VoskHelper.VoskListener() {
            @Override
            public void onResult(String text) {
                if (text.isEmpty()) return;
                
                String voice = text.toLowerCase();
                if (voice.contains("muda") || voice.contains("assistant") || voice.contains("buddy") || 
                    voice.contains("moodle") || voice.contains("moody") || voice.contains("mother")) {

                    // RELEASE the microphone immediately so Activity can take it
                    voskHelper.stop();

                    // Haptic confirmation
                    android.os.Vibrator v = (android.os.Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
                    if (v != null) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            v.vibrate(android.os.VibrationEffect.createOneShot(150, android.os.VibrationEffect.DEFAULT_AMPLITUDE));
                        } else {
                            v.vibrate(150);
                        }
                    }

                    // Wake up the UI
                    Intent intent = new Intent(MudaService.this, MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                    intent.putExtra("trigger_mic", true);
                    startActivity(intent);
                }
            }

            @Override
            public void onPartialResult(String text) {}

            @Override
            public void onError(Exception e) {
                // Persistent restart
                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> startVosk(), 3000);
            }
        });
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel serviceChannel = new NotificationChannel(
                    CHANNEL_ID,
                    "Muda Assistant Service",
                    NotificationManager.IMPORTANCE_LOW
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(serviceChannel);
        }
    }

    private Notification getNotification(String contentText) {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this,
                0, notificationIntent, PendingIntent.FLAG_IMMUTABLE);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Muda Assistant")
                .setContentText(contentText)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private void updateNotification(String contentText) {
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null) manager.notify(1, getNotification(contentText));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (voskHelper != null) voskHelper.stop();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
