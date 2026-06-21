package com.muda.assistant;

import java.util.HashMap;
import java.util.Map;

public class CommandMatcher {
    
    public enum Intent {
        FLASHLIGHT_ON, FLASHLIGHT_OFF, 
        WIFI_ON, WIFI_OFF, 
        BLUETOOTH_ON, BLUETOOTH_OFF,
        OPEN_APP, MAKE_CALL, SET_ALARM,
        VOLUME_CHANGE, BRIGHTNESS_CHANGE,
        NONE
    }

    public static class RecognitionResult {
        public Intent intent;
        public String target; // e.g., "WhatsApp" or "John"
        public int value;     // e.g., 80 for volume
        public float confidence;

        public RecognitionResult(Intent intent, float confidence) {
            this.intent = intent;
            this.confidence = confidence;
        }
    }

    public static RecognitionResult match(String input) {
        if (input == null || input.length() < 3) return new RecognitionResult(Intent.NONE, 0);
        
        String clean = input.toLowerCase().trim()
                .replaceAll("\\b(the|a|an|please|hey|muda|assistant)\\b", "")
                .replaceAll("\\s+", " ").trim();

        // 1. SYSTEM CONTROLS (High Confidence)
        if (containsAny(clean, "flashlight", "torch", "light")) {
            if (containsAny(clean, "on", "enable", "start", "activate")) return new RecognitionResult(Intent.FLASHLIGHT_ON, 1.0f);
            if (containsAny(clean, "off", "disable", "stop", "deactivate")) return new RecognitionResult(Intent.FLASHLIGHT_OFF, 1.0f);
        }

        if (containsAny(clean, "wifi", "wi-fi", "internet")) {
            if (containsAny(clean, "on", "connect")) return new RecognitionResult(Intent.WIFI_ON, 1.0f);
            if (containsAny(clean, "off", "disconnect")) return new RecognitionResult(Intent.WIFI_OFF, 1.0f);
        }

        // 2. APP LAUNCHING (Intent-driven)
        if (clean.startsWith("open ") || clean.startsWith("launch ") || clean.startsWith("go to ")) {
            RecognitionResult res = new RecognitionResult(Intent.OPEN_APP, 0.9f);
            res.target = clean.replaceFirst("^(open|launch|go to)\\s+", "").replace(" app", "").trim();
            return res;
        }

        // 3. CALLING
        if (clean.startsWith("call ") || clean.startsWith("dial ")) {
            RecognitionResult res = new RecognitionResult(Intent.MAKE_CALL, 0.9f);
            res.target = clean.replaceFirst("^(call|dial)\\s+", "").trim();
            return res;
        }

        // 4. VOLUME
        if (clean.contains("volume") || clean.contains("sound")) {
            RecognitionResult res = new RecognitionResult(Intent.VOLUME_CHANGE, 0.8f);
            res.value = extractNumber(clean);
            if (res.value == -1) {
                if (clean.contains("up") || clean.contains("louder")) res.value = 80;
                else if (clean.contains("down") || clean.contains("quiet")) res.value = 20;
            }
            return res;
        }

        // 5. NO CONFIDENT MATCH (Siri/Alexa stay quiet or ask for clarification)
        return new RecognitionResult(Intent.NONE, 0.0f);
    }

    private static boolean containsAny(String input, String... keywords) {
        for (String k : keywords) {
            if (input.contains(k)) return true;
        }
        return false;
    }

    private static int extractNumber(String s) {
        String n = s.replaceAll("[^0-9]", "");
        try {
            return n.isEmpty() ? -1 : Integer.parseInt(n);
        } catch (Exception e) { return -1; }
    }
}
