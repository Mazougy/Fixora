package com.adamOmar.fixora;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.StringRes;

import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.Constants;
import com.adamOmar.fixora.utils.ReportUi;
import com.adamOmar.fixora.utils.UserUi;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;

public class AdminActivity extends DataActivity {
    private final Set<String> managingUserIds = new HashSet<>();
    private final Set<String> updatingReportIds = new HashSet<>();
    private LinearLayout usersContainer;
    private LinearLayout reportsContainer;
    private List<User> technicians = new ArrayList<>();
    private boolean adminAuthorized;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);
        usersContainer = findViewById(R.id.adminUsersContainer);
        reportsContainer = findViewById(R.id.adminReportsContainer);
    }

    @Override
    protected void onStart() {
        super.onStart();
        adminAuthorized = false;
        TextView usersLoading = showState(usersContainer, R.string.admin_technician_message_loading);
        TextView reportsLoading = showState(reportsContainer, R.string.admin_technician_message_loading);

        runData(() -> auth().getCurrentUser(), user -> {
            if (usersLoading.getParent() != usersContainer) return;
            if (user == null) {
                openLogin();
                return;
            }
            if (!Constants.ROLE_ADMIN.equals(user.role)) {
                message(R.string.admin_message_access_denied);
                finish();
                return;
            }
            adminAuthorized = true;
            loadUsers();
            prepareReports(reportsLoading);
        }, error -> {
            if (usersLoading.getParent() == usersContainer) {
                usersLoading.setText(R.string.admin_technician_message_session_error);
                reportsLoading.setText(R.string.admin_technician_message_session_error);
            }
        });
    }

    private void loadUsers() {
        TextView loading = showState(usersContainer, R.string.admin_technician_message_loading);
        runData(() -> auth().getUsersForAdmin(), users -> {
            if (loading.getParent() != usersContainer) return;
            usersContainer.removeAllViews();
            for (User user : users) addUserRow(user);
            if (usersContainer.getChildCount() == 0) {
                showState(usersContainer, R.string.admin_message_empty_users);
            }
        }, error -> {
            if (loading.getParent() == usersContainer) {
                loading.setText(R.string.admin_message_users_error);
            }
        });
    }

    private void addUserRow(User user) {
        View row = getLayoutInflater().inflate(R.layout.item_admin_user, usersContainer, false);
        TextView name = row.findViewById(R.id.txtAdminUserName);
        TextView info = row.findViewById(R.id.txtAdminUserInfo);
        TextView verification = row.findViewById(R.id.txtAdminUserVerification);
        View verify = row.findViewById(R.id.btnVerifyUser);
        View reject = row.findViewById(R.id.btnRejectUser);
        View promote = row.findViewById(R.id.btnPromoteTechnician);

        name.setText(TextUtils.isEmpty(user.fullName)
                ? getString(R.string.admin_message_unnamed_user) : user.fullName);
        String role = getString(ReportUi.roleLabel(user.role));
        info.setText(getString(R.string.admin_message_user_info, role,
                TextUtils.isEmpty(user.email) ? "-" : user.email,
                TextUtils.isEmpty(user.institutionalId) ? "-" : user.institutionalId));
        UserUi.bindVerification(verification, user);

        boolean pending = Constants.VERIFICATION_PENDING.equals(user.verificationStatus);
        boolean rejected = Constants.VERIFICATION_REJECTED.equals(user.verificationStatus);
        boolean studentOrTeacher = Constants.ROLE_STUDENT.equals(user.role)
                || Constants.ROLE_TEACHER.equals(user.role);
        verify.setVisibility((pending || rejected) ? View.VISIBLE : View.GONE);
        reject.setVisibility(pending ? View.VISIBLE : View.GONE);
        promote.setVisibility(user.verified && studentOrTeacher ? View.VISIBLE : View.GONE);

        View[] actions = {verify, reject, promote};
        setActionsEnabled(actions, !managingUserIds.contains(user.id));
        verify.setOnClickListener(view -> manageUser(user.id, row, actions, () -> {
            auth().verifyUser(user.id);
            return null;
        }, R.string.admin_message_user_verified));
        reject.setOnClickListener(view -> manageUser(user.id, row, actions, () -> {
            auth().rejectUser(user.id);
            return null;
        }, R.string.admin_message_user_rejected));
        promote.setOnClickListener(view -> manageUser(user.id, row, actions, () -> {
            auth().promoteToTechnician(user.id);
            return null;
        }, R.string.admin_message_user_promoted));
        usersContainer.addView(row);
    }

    private void manageUser(String userId, View row, View[] actions, Callable<Void> write,
                            @StringRes int successMessage) {
        if (!adminAuthorized || row.getParent() != usersContainer
                || !managingUserIds.add(userId)) {
            return;
        }
        setActionsEnabled(actions, false);
        runData(write, unused -> {
            managingUserIds.remove(userId);
            if (!adminAuthorized) return;
            message(successMessage);
            loadUsers();
        }, error -> {
            managingUserIds.remove(userId);
            if (!adminAuthorized) return;
            if (row.getParent() == usersContainer) {
                setActionsEnabled(actions, true);
            } else {
                loadUsers();
            }
            showError(error);
        });
    }

    private void prepareReports(TextView loading) {
        runData(() -> auth().getTechniciansForAdmin(), list -> {
            technicians = list;
            loadReports(loading);
        }, error -> {
            if (loading.getParent() == reportsContainer) {
                loading.setText(R.string.admin_message_technicians_error);
            }
        });
    }

    private void loadReports(TextView loading) {
        runData(() -> reports().getReportsForAdmin(), reports -> {
            if (loading.getParent() != reportsContainer) return;
            if (reports.isEmpty()) {
                loading.setText(R.string.admin_message_empty_reports);
                return;
            }
            reportsContainer.removeAllViews();
            for (Report report : reports) addReportRow(report);
        }, error -> {
            if (loading.getParent() == reportsContainer) {
                loading.setText(R.string.admin_message_reports_error);
            }
        });
    }

    private void addReportRow(Report report) {
        View row = getLayoutInflater().inflate(R.layout.item_admin_report, reportsContainer, false);
        TextView title = row.findViewById(R.id.txtAdminReportTitle);
        TextView location = row.findViewById(R.id.txtAdminReportLocation);
        Spinner technicianSpinner = row.findViewById(R.id.spinnerTechnician);
        View assign = row.findViewById(R.id.btnAssignTechnician);
        View reject = row.findViewById(R.id.btnRejectReport);
        View confirm = row.findViewById(R.id.btnConfirmResolution);
        View reopen = row.findViewById(R.id.btnReopenResolution);

        title.setText(TextUtils.isEmpty(report.title)
                ? getString(R.string.admin_technician_message_untitled_report) : report.title);
        String place = TextUtils.isEmpty(report.location)
                ? getString(R.string.admin_technician_message_missing_location) : report.location;
        location.setText(getString(R.string.admin_technician_message_report_location, place));
        ReportUi.bindStatus(row.findViewById(R.id.txtAdminReportStatus), report.status);
        row.findViewById(R.id.btnAdminDetails).setOnClickListener(view -> openReport(report.id));

        List<String> technicianNames = new ArrayList<>();
        for (User technician : technicians) {
            technicianNames.add(technician.fullName + " · " + technician.email);
        }
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, technicianNames);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        technicianSpinner.setAdapter(spinnerAdapter);

        boolean submitted = Constants.SUBMITTED_TO_ADMIN.equals(report.status);
        boolean toConfirm = Constants.TO_CONFIRM.equals(report.status);
        int assignmentVisibility = submitted ? View.VISIBLE : View.GONE;
        technicianSpinner.setVisibility(assignmentVisibility);
        assign.setVisibility(assignmentVisibility);
        reject.setVisibility(assignmentVisibility);
        confirm.setVisibility(toConfirm ? View.VISIBLE : View.GONE);
        reopen.setVisibility(toConfirm ? View.VISIBLE : View.GONE);
        assign.setEnabled(submitted && !technicians.isEmpty());
        View[] actions = {technicianSpinner, assign, reject, confirm, reopen};
        setActionsEnabled(actions, !updatingReportIds.contains(report.id));
        if (submitted && technicians.isEmpty()) assign.setEnabled(false);

        if (submitted) {
            assign.setOnClickListener(view -> {
                int position = technicianSpinner.getSelectedItemPosition();
                if (position < 0 || position >= technicians.size()) {
                    message(R.string.admin_message_technician_required);
                    return;
                }
                String technicianId = technicians.get(position).id;
                writeReport(report.id, row, actions, () -> {
                    reports().assignTechnician(report.id, technicianId);
                    return null;
                }, R.string.admin_message_report_assigned);
            });
            reject.setOnClickListener(view -> writeReport(report.id, row, actions, () -> {
                reports().rejectReport(report.id);
                return null;
            }, R.string.admin_message_report_rejected));
        } else if (toConfirm) {
            confirm.setOnClickListener(view -> writeReport(report.id, row, actions, () -> {
                reports().confirmResolution(report.id);
                return null;
            }, R.string.admin_message_resolution_confirmed));
            reopen.setOnClickListener(view -> writeReport(report.id, row, actions, () -> {
                reports().reopenResolution(report.id);
                return null;
            }, R.string.admin_message_resolution_reopened));
        }

        reportsContainer.addView(row);
    }

    private void writeReport(String reportId, View row, View[] actions, Callable<Void> write,
                             @StringRes int successMessage) {
        if (!adminAuthorized || row.getParent() != reportsContainer || !updatingReportIds.add(reportId)) {
            return;
        }
        setActionsEnabled(actions, false);
        runData(write, unused -> {
            updatingReportIds.remove(reportId);
            if (!adminAuthorized) return;
            message(successMessage);
            TextView loading = showState(reportsContainer, R.string.admin_technician_message_loading);
            loadReports(loading);
        }, error -> {
            updatingReportIds.remove(reportId);
            if (!adminAuthorized) return;
            if (row.getParent() == reportsContainer) {
                setActionsEnabled(actions, true);
            } else {
                TextView loading = showState(reportsContainer, R.string.admin_technician_message_loading);
                loadReports(loading);
            }
            showError(error);
        });
    }

    private static void setActionsEnabled(View[] actions, boolean enabled) {
        for (View action : actions) action.setEnabled(enabled);
    }

    private TextView showState(LinearLayout container, @StringRes int text) {
        container.removeAllViews();
        TextView state = new TextView(this);
        state.setText(text);
        state.setTextSize(16);
        int padding = Math.round(12 * getResources().getDisplayMetrics().density);
        state.setPadding(0, padding, 0, padding);
        container.addView(state);
        return state;
    }
}
