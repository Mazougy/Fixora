package com.adamOmar.fixora;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.adamOmar.fixora.adapters.ReportAdapter;
import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.Constants;
import com.adamOmar.fixora.utils.ReportUi;
import com.adamOmar.fixora.utils.UserUi;

import java.util.Collections;
import java.util.List;

public class UserProfileActivity extends DataActivity {
    public static final String EXTRA_USER_ID = "userId";

    private TextView txtName;
    private TextView txtRole;
    private TextView txtVerification;
    private TextView txtReportsHeader;
    private TextView txtReportsEmpty;
    private ReportAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_profile);
        txtName = findViewById(R.id.txtPublicProfileName);
        txtRole = findViewById(R.id.txtPublicProfileRole);
        txtVerification = findViewById(R.id.txtPublicProfileVerification);
        txtReportsHeader = findViewById(R.id.txtPublicProfileReportsHeader);
        txtReportsEmpty = findViewById(R.id.txtPublicProfileReportsEmpty);
        RecyclerView recycler = findViewById(R.id.recyclerPublicReports);
        adapter = new ReportAdapter(Collections.emptyList(), report -> openReport(report.id));
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);
        loadProfile();
    }

    private void loadProfile() {
        String userId = getIntent().getStringExtra(EXTRA_USER_ID);
        if (userId == null || userId.trim().isEmpty()) {
            message(R.string.ui_profile_not_found);
            finish();
            return;
        }
        runData(() -> auth().getPublicUser(userId), user -> {
            if (user == null) {
                message(R.string.ui_profile_not_found);
                finish();
                return;
            }
            bindUser(user);
            loadReports(user);
        }, error -> {
            showError(error);
            finish();
        });
    }

    private void bindUser(User user) {
        txtName.setText(user.fullName);
        txtRole.setText(getString(R.string.ui_profile_role, getString(ReportUi.roleLabel(user.role))));
        UserUi.bindVerification(txtVerification, user);
    }

    private void loadReports(User user) {
        boolean technician = Constants.ROLE_TECHNICIAN.equals(user.role);
        txtReportsHeader.setText(technician
                ? R.string.fixora_public_profile_completed_reports
                : R.string.fixora_public_profile_reports);
        if (technician) {
            runData(() -> reports().getCompletedReportsForTechnician(user.id),
                    list -> showReports(list, R.string.fixora_public_profile_completed_reports_empty),
                    this::showReportsError);
        } else {
            runData(() -> reports().getReportsByAuthor(user.id),
                    list -> showReports(list, R.string.fixora_public_profile_reports_empty),
                    this::showReportsError);
        }
    }

    private void showReports(List<Report> list, int emptyMessage) {
        adapter.setReports(list);
        txtReportsEmpty.setText(emptyMessage);
        txtReportsEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showReportsError(Exception error) {
        txtReportsEmpty.setText(R.string.ui_reports_load_error);
        txtReportsEmpty.setVisibility(View.VISIBLE);
        showError(error);
    }
}
