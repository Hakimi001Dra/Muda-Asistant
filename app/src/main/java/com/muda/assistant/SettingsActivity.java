package com.muda.assistant;

import android.os.Bundle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import com.google.android.material.button.MaterialButton;

public class SettingsActivity extends AppCompatActivity {
    private SystemManager systemManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        systemManager = new SystemManager(this);

        Toolbar toolbar = findViewById(R.id.settings_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        MaterialButton btnDownload = findViewById(R.id.btn_download_offline);
        MaterialButton btnEngine = findViewById(R.id.btn_speech_engine);

        btnDownload.setOnClickListener(v -> {
            systemManager.openSpeechSettings();
        });

        btnEngine.setOnClickListener(v -> {
            try {
                android.content.Intent intent = new android.content.Intent("com.android.settings.TTS_SETTINGS");
                startActivity(intent);
            } catch (Exception e) {
                systemManager.openSpeechSettings();
            }
        });
    }
}