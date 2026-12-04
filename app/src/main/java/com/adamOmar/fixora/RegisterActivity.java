package com.adamOmar.fixora;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;

import com.adamOmar.fixora.utils.Constants;

import java.util.Locale;

public class RegisterActivity extends DataActivity {
    private EditText editName;
    private EditText editEmail;
    private EditText editPassword;
    private EditText editInstitutionalId;
    private Spinner spinnerRole;
    private Button btnRegister;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        editName = findViewById(R.id.editName);
        editEmail = findViewById(R.id.editEmail);
        editPassword = findViewById(R.id.editPassword);
        editInstitutionalId = findViewById(R.id.editInstitutionalId);
        spinnerRole = findViewById(R.id.spinnerRole);
        btnRegister = findViewById(R.id.btnRegister);

        String[] roles = {getString(R.string.ui_role_student), getString(R.string.ui_role_teacher)};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, roles);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerRole.setAdapter(adapter);
        btnRegister.setOnClickListener(view -> register());
    }

    private void register() {
        String name = editName.getText().toString().trim();
        String email = editEmail.getText().toString().trim().toLowerCase(Locale.ROOT);
        String password = editPassword.getText().toString();
        String institutionalId = editInstitutionalId.getText().toString().trim();
        String role = spinnerRole.getSelectedItemPosition() == 0 ? Constants.ROLE_STUDENT : Constants.ROLE_TEACHER;

        if (name.length() < 10 || !name.contains(" ")) {
            showFieldError(editName, R.string.ui_register_name_error);
            return;
        }
        if (!LoginActivity.isInstitutionalEmail(email)) {
            showFieldError(editEmail, R.string.ui_email_domain_error);
            return;
        }
        if (password.length() < 6) {
            showFieldError(editPassword, R.string.ui_register_password_error);
            return;
        }
        if (!institutionalId.matches("[0-9]{8}")) {
            showFieldError(editInstitutionalId, R.string.ui_register_id_error);
            return;
        }

        btnRegister.setEnabled(false);
        runData(() -> {
            auth().register(name, email, password, institutionalId, role);
            return null;
        }, unused -> {
            message(R.string.ui_register_success);
            openLogin();
        }, error -> {
            btnRegister.setEnabled(true);
            showError(error);
        });
    }

    private void showFieldError(EditText field, int errorId) {
        field.setError(getString(errorId));
        field.requestFocus();
    }
}
