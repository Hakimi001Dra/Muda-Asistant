package com.muda.assistant;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.bluetooth.BluetoothAdapter;
import android.telephony.SmsManager;
import android.os.Build;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.util.Log;
import android.widget.Toast;
import java.util.List;
import java.util.Locale;

public class SystemManager implements TextToSpeech.OnInitListener {
    private Context context;
    private TextToSpeech tts;
    private boolean isTtsReady = false;

    public interface OnSpeechFinishedListener {
        void onFinished();
    }

    private OnSpeechFinishedListener speechListener;

    public SystemManager(Context context) {
        this.context = context;
        tts = new TextToSpeech(context, this);
    }

    public void setOnSpeechFinishedListener(OnSpeechFinishedListener listener) {
        this.speechListener = listener;
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            tts.setLanguage(Locale.US);
            tts.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener() {
                @Override
                public void onStart(String utteranceId) {}

                @Override
                public void onDone(String utteranceId) {
                    if (speechListener != null) speechListener.onFinished();
                }

                @Override
                public void onError(String utteranceId) {}
            });
            isTtsReady = true;
        }
    }

    public void speak(String text) {
        if (isTtsReady && tts != null) {
            android.os.Bundle params = new android.os.Bundle();
            params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "");
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "MudaSpeech");
        }
    }

    public void launchApp(String appName) {
        if (appName == null || appName.isEmpty()) return;
        
        PackageManager pm = context.getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(0);
        
        String bestMatchPackage = null;
        int highestScore = 0;
        String searchKey = getPhoneticKey(appName);

        for (ApplicationInfo app : apps) {
            String label = pm.getApplicationLabel(app).toString().toLowerCase();
            String labelKey = getPhoneticKey(label);
            
            int score = 0;
            if (label.equals(appName.toLowerCase())) score = 100;
            else if (label.contains(appName.toLowerCase())) score = 80;
            else if (labelKey.equals(searchKey)) score = 70;
            else if (labelKey.contains(searchKey) || searchKey.contains(labelKey)) score = 50;

            if (score > highestScore) {
                highestScore = score;
                bestMatchPackage = app.packageName;
            }
        }

        if (bestMatchPackage != null && highestScore > 40) {
            Intent intent = pm.getLaunchIntentForPackage(bestMatchPackage);
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
                return;
            }
        }
        
        speak("I couldn't find an app that sounds like " + appName + ". Can you say it differently?");
    }

    // Professional Phonetic Algorithm: Mimics how Alexa handles accents
    private String getPhoneticKey(String s) {
        if (s == null) return "";
        return s.toLowerCase()
                .replaceAll("[aeiouy]", "") // Remove vowels
                .replaceAll("p", "b")       // Collapse similar sounds
                .replaceAll("t", "d")
                .replaceAll("k", "g")
                .replaceAll("s", "z")
                .replaceAll("f", "v")
                .replaceAll("(.)\\1+", "$1") // Remove duplicates (tt -> t)
                .trim();
    }

    public void toggleFlashlight(boolean on) {
        try {
            android.hardware.camera2.CameraManager camManager = (android.hardware.camera2.CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            String cameraId = camManager.getCameraIdList()[0];
            camManager.setTorchMode(cameraId, on);
        } catch (Exception e) {
            Log.e("SystemManager", "Flashlight error", e);
        }
    }

    public void makeCall(String number) {
        Intent intent = new Intent(Intent.ACTION_CALL);
        intent.setData(Uri.parse("tel:" + number));
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    public void setAlarm(int hour, int minute, String message) {
        Intent intent = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, hour)
                .putExtra(AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(AlarmClock.EXTRA_MESSAGE, message)
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    public void openSpeechSettings() {
        Intent intent = new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
        } catch (Exception e) {
            intent = new Intent(Settings.ACTION_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        }
    }

    public void stopTts() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
    }

    public void toggleWifi(boolean enabled) {
        WifiManager wifiManager = (WifiManager) context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent panelIntent = new Intent(Settings.Panel.ACTION_WIFI);
            panelIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(panelIntent);
        } else if (wifiManager != null) {
            wifiManager.setWifiEnabled(enabled);
        }
    }

    public void toggleBluetooth(boolean enabled) {
        BluetoothAdapter bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
        if (bluetoothAdapter != null) {
            try {
                if (enabled) {
                    bluetoothAdapter.enable();
                } else {
                    bluetoothAdapter.disable();
                }
            } catch (SecurityException e) {
                Log.e("SystemManager", "Bluetooth permission denied", e);
            }
        }
    }

    public void setVolume(int percentage) {
        AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (audioManager != null) {
            int maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int volume = (maxVolume * percentage) / 100;
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, volume, AudioManager.FLAG_SHOW_UI);
        }
    }

    public void setBrightness(int percentage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (Settings.System.canWrite(context)) {
                int brightness = (255 * percentage) / 100;
                Settings.System.putInt(context.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, brightness);
            } else {
                Intent intent = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS);
                intent.setData(Uri.parse("package:" + context.getPackageName()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
            }
        }
    }

    public void openMobileDataSettings() {
        Intent intent = new Intent(Settings.ACTION_DATA_ROAMING_SETTINGS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    public void openHotspotSettings() {
        Intent intent = new Intent();
        intent.setClassName("com.android.settings", "com.android.settings.TetherSettings");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
        } catch (Exception e) {
            intent = new Intent(Settings.ACTION_WIRELESS_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        }
    }

    public void openPowerSavingSettings() {
        Intent intent = new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }

    public String getLastSmsFrom(String contactName) {
        return "I'm sorry, I cannot read your messages yet. I need more permissions.";
    }

    public String getContactNumber(String name) {
        return null;
    }

    public void sendSMS(String number, String message) {
        if (number == null || number.isEmpty()) {
            Intent intent = new Intent(Intent.ACTION_SENDTO);
            intent.setData(Uri.parse("smsto:"));
            intent.putExtra("sms_body", message);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } else {
            try {
                SmsManager smsManager;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    smsManager = context.getSystemService(SmsManager.class);
                } else {
                    smsManager = SmsManager.getDefault();
                }
                if (smsManager != null) {
                    smsManager.sendTextMessage(number, null, message, null, null);
                }
            } catch (Exception e) {
                Log.e("SystemManager", "SMS error", e);
            }
        }
    }

    public void acceptCall() {
        Log.d("SystemManager", "Accept call requested");
    }

    public void sendWhatsAppMessage(String name, String message) {
        try {
            String url = "https://api.whatsapp.com/send?text=" + Uri.encode(message);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(Uri.parse(url));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (Exception e) {
            speak("WhatsApp is not installed.");
        }
    }

    public void searchWhatsApp(String name) {
        launchApp("WhatsApp");
    }
    
    public void requestIgnoreBatteryOptimizations() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent intent = new Intent();
            String packageName = context.getPackageName();
            android.os.PowerManager pm = (android.os.PowerManager) context.getSystemService(Context.POWER_SERVICE);
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                intent.setAction(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                intent.setData(Uri.parse("package:" + packageName));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(intent);
            }
        }
    }
}
