package com.adamOmar.fixora;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.adamOmar.fixora.adapters.ReportAdapter;
import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.Constants;

import java.util.Collections;

public class MainActivity extends DataActivity {
    static final String EXTRA_OPEN_ROLE_SPACE = "openRoleSpace";

    private TextView txtWelcome;
    private TextView txtReportsEmpty;
    private Button btnCreateReport;
    private Button btnAdmin;
    private Button btnTechnician;
    private ReportAdapter adapter;
    private User currentUser;
    private boolean openRoleSpace;
    private boolean voting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        openRoleSpace = savedInstanceState == null
                ? getIntent().getBooleanExtra(EXTRA_OPEN_ROLE_SPACE, false)
                : savedInstanceState.getBoolean(EXTRA_OPEN_ROLE_SPACE);

        txtWelcome = findViewById(R.id.txtWelcome);
        txtReportsEmpty = findViewById(R.id.txtReportsEmpty);
        btnCreateReport = findViewById(R.id.btnCreateReport);
        btnAdmin = findViewById(R.id.btnAdmin);
        btnTechnician = findViewById(R.id.btnTechnician);
        ImageButton btnProfileMenu = findViewById(R.id.btnProfileMenu);
        RecyclerView recyclerReports = findViewById(R.id.recyclerReports);

        adapter = new ReportAdapter(Collections.emptyList(), report -> openReport(report.id),
                report -> openReport(report.id, true),
                this::castVote);
        adapter.setAuthorClickListener(this::openUserProfile);
        recyclerReports.setLayoutManager(new LinearLayoutManager(this));
        recyclerReports.setAdapter(adapter);

        btnCreateReport.setVisibility(View.GONE);
        btnCreateReport.setOnClickListener(view -> openCreateReport());
        btnAdmin.setOnClickListener(view -> startActivity(new Intent(this, AdminActivity.class)));
        btnTechnician.setOnClickListener(view -> startActivity(new Intent(this, TechnicianActivity.class)));
        btnProfileMenu.setOnClickListener(view -> showProfileMenu(btnProfileMenu));
    }

    @Override
    protected void onStart() {
        super.onStart();
        runData(auth()::getCurrentUser, this::showHome);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(EXTRA_OPEN_ROLE_SPACE, openRoleSpace);
    }

    private void showHome(User user) {
        if (user == null) {
            openLogin();
            return;
        }
        currentUser = user;
        txtWelcome.setText(getString(R.string.ui_welcome, user.fullName));
        boolean isAdmin = Constants.ROLE_ADMIN.equals(user.role);
        boolean isTechnician = Constants.ROLE_TECHNICIAN.equals(user.role);
        boolean studentOrTeacher = isStudentOrTeacher(user);

        btnAdmin.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
        btnTechnician.setVisibility(isTechnician ? View.VISIBLE : View.GONE);
        btnCreateReport.setVisibility(studentOrTeacher ? View.VISIBLE : View.GONE);
        adapter.setCurrentUserId(user.id);
        adapter.setVotingEnabled(studentOrTeacher);

        if (openRoleSpace) {
            openRoleSpace = false;
            if (isAdmin || isTechnician) {
                startActivity(new Intent(this, isAdmin ? AdminActivity.class : TechnicianActivity.class));
                return;
            }
        }
        loadReports();
    }

    private static boolean isStudentOrTeacher(User user) {
        return Constants.ROLE_STUDENT.equals(user.role) || Constants.ROLE_TEACHER.equals(user.role);
    }

    private void openCreateReport() {
        btnCreateReport.setEnabled(false);
        runData(auth()::getCurrentUser, user -> {
            btnCreateReport.setEnabled(true);
            if (user == null || !isStudentOrTeacher(user)) {
                showHome(user);
            } else if (!user.verified) {
                message(R.string.ui_profile_not_verified);
            } else {
                startActivity(new Intent(this, CreateReportActivity.class));
            }
        }, error -> {
            btnCreateReport.setEnabled(true);
            showError(error);
        });
    }

    private void showProfileMenu(ImageButton anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        if (currentUser != null && !Constants.ROLE_ADMIN.equals(currentUser.role)) {
            popup.getMenu().add(0, 1, 0, R.string.fixora_profile_title);
        }
        popup.getMenu().add(0, 2, 1, R.string.ui_settings_menu);
        popup.getMenu().add(0, 3, 2, R.string.ui_logout_menu);
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    startActivity(new Intent(this, ProfileActivity.class));
                    return true;
                case 2:
                    startActivity(new Intent(this, SettingsActivity.class));
                    return true;
                case 3:
                    signOut();
                    return true;
                default:
                    return false;
            }
        });
        popup.show();
    }

    private void openUserProfile(Report report) {
        if (report.authorId == null || report.authorId.trim().isEmpty()) return;
        startActivity(new Intent(this, UserProfileActivity.class)
                .putExtra(UserProfileActivity.EXTRA_USER_ID, report.authorId));
    }

    private void loadReports() {
        runData(reports()::getReports, list -> {
            adapter.setReports(list);
            txtReportsEmpty.setText(R.string.fixora_reports_empty);
            txtReportsEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        }, error -> {
            if (adapter.getItemCount() == 0) {
                txtReportsEmpty.setText(R.string.ui_reports_load_error);
                txtReportsEmpty.setVisibility(View.VISIBLE);
            }
            showError(error);
        });
    }

    private void castVote(Report report, int value) {
        User voter = currentUser;
        if (voter == null || voting) return;
        if (value == 1 && report.currentUserVote == 1) {
            message(R.string.ui_vote_duplicate);
            return;
        }

        setVoting(true);
        runData(() -> {
            reports().vote(report.id, voter.id, voter.role, value);
            return null;
        }, unused -> {
            setVoting(false);
            message(R.string.ui_vote_saved);
            loadReports();
        }, error -> {
            setVoting(false);
            showError(error);
        });
    }

    private void setVoting(boolean voting) {
        this.voting = voting;
        adapter.setVoteInProgress(voting);
    }
}
