package com.adamOmar.fixora;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.Constants;

import java.util.Locale;

public class LoginActivity extends DataActivity {
    private EditText editEmail;
    private EditText editPassword;
    private Button btnLogin;
    private TextView linkRegister;
    private ImageButton btnLoginSettings;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        editEmail = findViewById(R.id.editEmail);
        editPassword = findViewById(R.id.editPassword);
        btnLogin = findViewById(R.id.btnLogin);
        linkRegister = findViewById(R.id.linkRegister);
        btnLoginSettings = findViewById(R.id.btnLoginSettings);

        btnLogin.setOnClickListener(view -> login());
        btnLoginSettings.setOnClickListener(view ->
                startActivity(new Intent(this, SettingsActivity.class)));
        linkRegister.setOnClickListener(view -> startActivity(new Intent(this, RegisterActivity.class)));

        setFormEnabled(false);
        runData(auth()::getCurrentUser, user -> {
            if (user == null) {
                setFormEnabled(true);
            } else {
                openHome(user);
            }
        }, this::showLoginError);
    }

    private void login() {
        String email = editEmail.getText().toString().trim().toLowerCase(Locale.ROOT);
        String password = editPassword.getText().toString();

        if (!isInstitutionalEmail(email)) {
            editEmail.setError(getString(R.string.ui_email_domain_error));
            editEmail.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            editPassword.setError(getString(R.string.ui_enter_password));
            editPassword.requestFocus();
            return;
        }

        setFormEnabled(false);
        runData(() -> auth().login(email, password), user -> {
            if (user == null) {
                setFormEnabled(true);
                editPassword.setError(getString(R.string.ui_invalid_credentials));
                editPassword.requestFocus();
            } else {
                openHome(user);
            }
        }, this::showLoginError);
    }

    static boolean isInstitutionalEmail(String email) {
        return Patterns.EMAIL_ADDRESS.matcher(email).matches() && email.endsWith("@fsm.u-monastir.tn");
    }

    private void showLoginError(Exception error) {
        setFormEnabled(true);
        showError(error);
    }

    private void setFormEnabled(boolean enabled) {
        btnLogin.setText(enabled ? R.string.fixora_sign_in : R.string.ui_signing_in);
        btnLogin.setEnabled(enabled);
        linkRegister.setEnabled(enabled);
        btnLoginSettings.setEnabled(enabled);
    }

    private void openHome(User user) {
        Class<?> destination = MainActivity.class;
        if (Constants.ROLE_ADMIN.equals(user.role)) {
            destination = AdminActivity.class;
        } else if (Constants.ROLE_TECHNICIAN.equals(user.role)) {
            destination = TechnicianActivity.class;
        }
        Intent intent = new Intent(this, destination);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
