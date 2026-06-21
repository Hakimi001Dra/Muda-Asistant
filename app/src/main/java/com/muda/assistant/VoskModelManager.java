package com.muda.assistant;

import android.content.Context;
import android.util.Log;
import org.vosk.Model;
import org.vosk.android.StorageService;
import java.util.ArrayList;
import java.util.List;

public class VoskModelManager {
    private static final String TAG = "VoskModelManager";
    private static VoskModelManager instance;
    private Model model;
    private boolean isInitializing = false;
    private final List<OnModelReadyListener> listeners = new ArrayList<>();

    public interface OnModelReadyListener {
        void onReady(Model model);
        void onError(Exception e);
    }

    private VoskModelManager() {}

    public static synchronized VoskModelManager getInstance() {
        if (instance == null) {
            instance = new VoskModelManager();
        }
        return instance;
    }

    public synchronized void initModel(Context context, OnModelReadyListener listener) {
        if (model != null) {
            if (listener != null) listener.onReady(model);
            return;
        }

        if (listener != null) {
            listeners.add(listener);
        }

        if (isInitializing) {
            Log.d(TAG, "Model initialization already in progress, adding listener to queue.");
            return;
        }

        isInitializing = true;
        Log.d(TAG, "Starting model unpack from assets...");
        
        // Ensure we use application context to avoid leaks
        Context appContext = context.getApplicationContext();
        
        StorageService.unpack(appContext, "vosk-model", "model",
            (m) -> {
                synchronized (VoskModelManager.this) {
                    model = m;
                    isInitializing = false;
                    Log.d(TAG, "Model unpacked and loaded successfully");
                    for (OnModelReadyListener l : listeners) {
                        l.onReady(model);
                    }
                    listeners.clear();
                }
            },
            (exception) -> {
                synchronized (VoskModelManager.this) {
                    isInitializing = false;
                    Log.e(TAG, "Failed to unpack model", exception);
                    for (OnModelReadyListener l : listeners) {
                        l.onError(exception);
                    }
                    listeners.clear();
                }
            });
    }

    public synchronized Model getModel() {
        return model;
    }

    public synchronized boolean isModelReady() {
        return model != null;
    }
}
