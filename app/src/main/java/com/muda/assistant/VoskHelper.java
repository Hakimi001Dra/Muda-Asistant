package com.muda.assistant;

import android.content.Context;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.SpeechService;
import org.vosk.android.SpeechStreamService;
import org.vosk.android.StorageService;
import org.json.JSONObject;
import org.json.JSONException;
import java.io.IOException;

public class VoskHelper {
    public interface VoskListener {
        void onResult(String text);
        void onPartialResult(String text);
        void onError(Exception e);
    }

    private Model model;
    private SpeechService speechService;
    private Context context;

    public VoskHelper(Context context) {
        this.context = context;
    }

    public boolean isModelReady() {
        if (model == null) {
            model = VoskModelManager.getInstance().getModel();
        }
        return model != null;
    }

    public void initModel(Runnable onReady) {
        VoskModelManager.getInstance().initModel(context, new VoskModelManager.OnModelReadyListener() {
            @Override
            public void onReady(Model model) {
                VoskHelper.this.model = model;
                if (onReady != null) onReady.run();
            }

            @Override
            public void onError(Exception e) {
                android.util.Log.e("VoskHelper", "Error loading model via manager", e);
            }
        });
    }

    public void startListening(VoskListener listener) {
        startListening(null, listener);
    }

    public void startListening(String grammar, VoskListener listener) {
        stop(); // Stop any existing session before starting a new one
        if (model == null) {
            model = VoskModelManager.getInstance().getModel();
        }
        if (model == null) return;
        try {
            Recognizer recognizer;
            if (grammar != null && !grammar.isEmpty()) {
                recognizer = new Recognizer(model, 16000.0f, grammar);
            } else {
                recognizer = new Recognizer(model, 16000.0f);
            }

            speechService = new SpeechService(recognizer, 16000.0f);
            speechService.startListening(new org.vosk.android.RecognitionListener() {
                @Override
                public void onResult(String hypothesis) {
                    String text = extractText(hypothesis);
                    if (!text.isEmpty()) {
                        listener.onResult(text);
                    }
                }

                @Override
                public void onFinalResult(String hypothesis) {
                    String text = extractText(hypothesis);
                    if (!text.isEmpty()) {
                        listener.onResult(text);
                    }
                }

                @Override
                public void onPartialResult(String hypothesis) {
                    String partial = extractText(hypothesis);
                    listener.onPartialResult(partial);
                }

                @Override
                public void onError(Exception e) {
                    listener.onError(e);
                }

                @Override
                public void onTimeout() {
                    // Handled by speech service internally
                }
            });
        } catch (IOException e) {
            listener.onError(e);
        }
    }

    public void stop() {
        if (speechService != null) {
            speechService.stop();
            speechService = null;
        }
    }

    private String extractText(String json) {
        try {
            JSONObject obj = new JSONObject(json);
            if (obj.has("text")) {
                return obj.getString("text");
            } else if (obj.has("partial")) {
                return obj.getString("partial");
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        return "";
    }
}
