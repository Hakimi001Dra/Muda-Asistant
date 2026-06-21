package com.muda.assistant;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    
    private enum State { IDLE, LISTENING, THINKING, SPEAKING }
    private State currentState = State.IDLE;

    private RecyclerView recyclerView;
    private MessageAdapter adapter;
    private List<Message> messageList;
    private EditText inputEditText;
    private View micButton;
    private VoskHelper voskHelper;
    private SystemManager systemManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        recyclerView = findViewById(R.id.recyclerView);
        inputEditText = findViewById(R.id.inputEditText);
        micButton = findViewById(R.id.micButton);
        findViewById(R.id.sendButton).setOnClickListener(v -> handleTextSend());

        messageList = new ArrayList<>();
        adapter = new MessageAdapter(messageList);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        systemManager = new SystemManager(this);
        systemManager.setOnSpeechFinishedListener(() -> {
            setState(State.IDLE);
            // Optionally restart listening here for continuous conversation
        });
        
        voskHelper = new VoskHelper(this);
        
        checkPermissions();
        initVosk();
        startMudaService();

        micButton.setOnClickListener(v -> {
            if (currentState == State.IDLE) startListening();
            else stopListening();
        });

        if (getIntent().getBooleanExtra("trigger_mic", false)) {
            startListening();
        }
    }

    private void setState(State newState) {
        this.currentState = newState;
        runOnUiThread(() -> {
            switch (newState) {
                case IDLE:
                    micButton.setBackgroundTintList(null);
                    break;
                case LISTENING:
                    micButton.setBackgroundTintList(ContextCompat.getColorStateList(this, android.R.color.holo_red_light));
                    addMessage("Listening...", false);
                    break;
                case THINKING:
                    addMessage("Thinking...", false);
                    break;
                case SPEAKING:
                    break;
            }
        });
    }

    private void startListening() {
        if (!voskHelper.isModelReady()) return;
        stopMudaService(); // Release background mic
        setState(State.LISTENING);

        voskHelper.startListening(new VoskHelper.VoskListener() {
            @Override
            public void onResult(String text) {
                if (text.length() < 3) {
                    setState(State.IDLE);
                    return;
                }
                
                voskHelper.stop(); // Kill mic immediately
                setState(State.THINKING);
                
                runOnUiThread(() -> {
                    addMessage(text, true);
                    processIntent(text);
                });
            }

            @Override
            public void onPartialResult(String text) {}

            @Override
            public void onError(Exception e) {
                setState(State.IDLE);
                startMudaService();
            }
        });
    }

    private void stopListening() {
        voskHelper.stop();
        setState(State.IDLE);
        startMudaService();
    }

    private void processIntent(String input) {
        CommandMatcher.RecognitionResult result = CommandMatcher.match(input);
        
        if (result.intent == CommandMatcher.Intent.NONE) {
            // Siri/Alexa behavior: Stay silent on very low confidence or noise
            setState(State.IDLE);
            return;
        }

        setState(State.SPEAKING);
        String response = "Okay";

        switch (result.intent) {
            case FLASHLIGHT_ON:
                systemManager.toggleFlashlight(true);
                response = "Flashlight is on.";
                break;
            case FLASHLIGHT_OFF:
                systemManager.toggleFlashlight(false);
                response = "Flashlight is off.";
                break;
            case WIFI_ON:
                systemManager.toggleWifi(true);
                response = "Turning on Wi-Fi.";
                break;
            case OPEN_APP:
                response = "Opening " + result.target;
                systemManager.launchApp(result.target);
                break;
            case MAKE_CALL:
                response = "Calling " + result.target;
                systemManager.makeCall(result.target);
                break;
            case VOLUME_CHANGE:
                systemManager.setVolume(result.value);
                response = "Volume set to " + result.value + " percent.";
                break;
        }

        addMessage(response, false);
    }

    private void handleTextSend() {
        String text = inputEditText.getText().toString().trim();
        if (!text.isEmpty()) {
            addMessage(text, true);
            inputEditText.setText("");
            processIntent(text);
        }
    }

    private void addMessage(String text, boolean isUser) {
        messageList.add(new Message(text, isUser));
        adapter.notifyItemInserted(messageList.size() - 1);
        recyclerView.scrollToPosition(messageList.size() - 1);
        if (!isUser && !text.equals("Listening...") && !text.equals("Thinking...")) {
            systemManager.speak(text);
        }
    }

    private void startMudaService() {
        Intent intent = new Intent(this, MudaService.class);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(intent);
        } else {
            startService(intent);
        }
    }

    private void stopMudaService() {
        stopService(new Intent(this, MudaService.class));
    }

    private void initVosk() {
        voskHelper.initModel(() -> {});
    }

    private void checkPermissions() {
        String[] permissions = {Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE};
        ActivityCompat.requestPermissions(this, permissions, 100);
    }
}
