package com.adamOmar.fixora;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.adamOmar.fixora.adapters.ReportAdapter;
import com.adamOmar.fixora.utils.ReportUi;
import com.adamOmar.fixora.utils.UserUi;

import java.util.Collections;

public class ProfileActivity extends DataActivity {
    private TextView txtName;
    private TextView txtEmail;
    private TextView txtRole;
    private TextView txtVerification;
    private TextView txtMyReportsEmpty;
    private ReportAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        txtName = findViewById(R.id.txtProfileName);
        txtEmail = findViewById(R.id.txtProfileEmail);
        txtRole = findViewById(R.id.txtProfileRole);
        txtVerification = findViewById(R.id.txtProfileVerification);
        txtMyReportsEmpty = findViewById(R.id.txtMyReportsEmpty);
        RecyclerView recyclerMyReports = findViewById(R.id.recyclerMyReports);
        Button btnLogout = findViewById(R.id.btnLogoutFromProfile);
        ImageButton btnSettings = findViewById(R.id.btnProfileSettings);

        adapter = new ReportAdapter(Collections.emptyList(), report -> openReport(report.id));
        recyclerMyReports.setLayoutManager(new LinearLayoutManager(this));
        recyclerMyReports.setAdapter(adapter);
        btnLogout.setOnClickListener(view -> signOut());
        btnSettings.setOnClickListener(view -> startActivity(new Intent(this, SettingsActivity.class)));
    }

    @Override
    protected void onStart() {
        super.onStart();
        runData(auth()::getCurrentUser, user -> {
            if (user == null) {
                openLogin();
                return;
            }
            txtName.setText(user.fullName);
            txtEmail.setText(getString(R.string.ui_profile_email, user.email));
            txtRole.setText(getString(R.string.ui_profile_role, getString(ReportUi.roleLabel(user.role))));
            UserUi.bindVerification(txtVerification, user);
            loadMyReports(user.id);
        });
    }

    private void loadMyReports(String userId) {
        runData(() -> reports().getReportsByAuthor(userId), list -> {
            adapter.setReports(list);
            txtMyReportsEmpty.setText(R.string.fixora_my_reports_empty);
            txtMyReportsEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        }, error -> {
            if (adapter.getItemCount() == 0) {
                txtMyReportsEmpty.setText(R.string.ui_reports_load_error);
                txtMyReportsEmpty.setVisibility(View.VISIBLE);
            }
            showError(error);
        });
    }
}
