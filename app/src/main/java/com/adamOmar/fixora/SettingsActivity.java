package com.adamOmar.fixora;

import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.AppSettings;
import com.adamOmar.fixora.utils.UserUi;

import java.util.Locale;

public class SettingsActivity extends DataActivity {
    private AppSettings appSettings;
    private Spinner spinnerLanguage;
    private com.google.android.material.materialswitch.MaterialSwitch switchDarkMode;
    private View accountSection;
    private EditText editName;
    private EditText editEmail;
    private Button btnSaveProfile;
    private TextView txtSettingsVerification;
    private User currentUser;
    private boolean applyingPreferences;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        appSettings = new AppSettings(this);
        setContentView(R.layout.activity_settings);

        spinnerLanguage = findViewById(R.id.spinnerLanguage);
        switchDarkMode = findViewById(R.id.switchDarkMode);
        accountSection = findViewById(R.id.settingsAccountSection);
        editName = findViewById(R.id.editSettingsName);
        editEmail = findViewById(R.id.editSettingsEmail);
        btnSaveProfile = findViewById(R.id.btnSaveProfile);
        txtSettingsVerification = findViewById(R.id.txtSettingsVerification);

        bindPreferenceControls();
        btnSaveProfile.setOnClickListener(view -> saveProfile());
        loadAccount();
    }

    private void bindPreferenceControls() {
        applyingPreferences = true;
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this, R.array.language_names, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerLanguage.setAdapter(adapter);
        spinnerLanguage.setSelection(AppSettings.languageIndex(appSettings.getLanguageCode()), false);
        switchDarkMode.setChecked(appSettings.isDarkThemeEnabled());

        switchDarkMode.setOnCheckedChangeListener((button, checked) -> {
            if (applyingPreferences) return;
            appSettings.setDarkThemeEnabled(checked);
        });
        spinnerLanguage.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (applyingPreferences) return;
                String selectedLanguage = AppSettings.languageCodeAt(position);
                if (!selectedLanguage.equals(appSettings.getLanguageCode())) {
                    appSettings.setLanguageCode(selectedLanguage);
                    recreate();
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) { }
        });
        applyingPreferences = false;
    }

    private void loadAccount() {
        setAccountFormEnabled(false);
        runData(auth()::getCurrentUser, user -> {
            currentUser = user;
            if (user == null) {
                setAccountFormEnabled(true);
                return;
            }
            accountSection.setVisibility(View.VISIBLE);
            editName.setText(user.fullName);
            editEmail.setText(user.email);
            UserUi.bindVerification(txtSettingsVerification, user);
            setAccountFormEnabled(true);
        }, error -> {
            setAccountFormEnabled(true);
            showError(error);
        });
    }

    private void saveProfile() {
        if (currentUser == null) {
            openLogin();
            return;
        }
        String name = editName.getText().toString().trim();
        String email = editEmail.getText().toString().trim().toLowerCase(Locale.ROOT);
        if (name.length() < 10 || !name.contains(" ")) {
            editName.setError(getString(R.string.ui_register_name_error));
            editName.requestFocus();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()
                || !email.endsWith("@fsm.u-monastir.tn")) {
            editEmail.setError(getString(R.string.ui_email_domain_error));
            editEmail.requestFocus();
            return;
        }

        setAccountFormEnabled(false);
        runData(() -> {
            auth().updateProfile(currentUser.id, name, email);
            return auth().getCurrentUser();
        }, updated -> {
            currentUser = updated;
            if (updated != null) {
                UserUi.bindVerification(txtSettingsVerification, updated);
            }
            setAccountFormEnabled(true);
            message(R.string.ui_profile_updated);
        }, error -> {
            setAccountFormEnabled(true);
            showError(error);
        });
    }

    private void setAccountFormEnabled(boolean enabled) {
        editName.setEnabled(enabled);
        editEmail.setEnabled(enabled);
        btnSaveProfile.setEnabled(enabled);
    }
}
