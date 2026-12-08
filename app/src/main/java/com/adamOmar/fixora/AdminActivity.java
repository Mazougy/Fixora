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
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;

public class AdminActivity extends DataActivity {
    private static final String[] USER_ROLES = {
            Constants.ROLE_STUDENT,
            Constants.ROLE_TEACHER,
            Constants.ROLE_TECHNICIAN,
            Constants.ROLE_ADMIN
    };
    private static final int[] USER_ROLE_LABELS = {
            R.string.ui_role_student,
            R.string.ui_role_teacher,
            R.string.ui_role_technician,
            R.string.ui_role_admin
    };

    private final Set<String> managingUserIds = new HashSet<>();
    private final Set<String> updatingReportIds = new HashSet<>();
    private LinearLayout usersContainer;
    private LinearLayout techniciansContainer;
    private LinearLayout reportsContainer;
    private List<User> technicians = new ArrayList<>();
    private String currentAdminId;
    private boolean adminAuthorized;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin);
        usersContainer = findViewById(R.id.adminUsersContainer);
        techniciansContainer = findViewById(R.id.adminTechniciansContainer);
        reportsContainer = findViewById(R.id.adminReportsContainer);
    }

    @Override
    protected void onStart() {
        super.onStart();
        adminAuthorized = false;
        currentAdminId = null;
        TextView usersLoading = showState(usersContainer, R.string.admin_technician_message_loading);
        TextView techniciansLoading = showState(
                techniciansContainer, R.string.admin_technician_message_loading);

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
            currentAdminId = user.id;
            loadUsers();
            loadTechniciansAndReports(techniciansLoading);
        }, error -> {
            if (usersLoading.getParent() == usersContainer) {
                usersLoading.setText(R.string.admin_technician_message_session_error);
                techniciansLoading.setText(R.string.admin_technician_message_session_error);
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
        TextView selfLabel = row.findViewById(R.id.txtAdminUserSelf);
        Spinner roleSpinner = row.findViewById(R.id.spinnerUserRole);
        View applyRole = row.findViewById(R.id.btnApplyUserRole);
        View verify = row.findViewById(R.id.btnVerifyUser);
        View reject = row.findViewById(R.id.btnRejectUser);
        View delete = row.findViewById(R.id.btnDeleteUser);

        name.setText(TextUtils.isEmpty(user.fullName)
                ? getString(R.string.admin_message_unnamed_user) : user.fullName);
        String role = getString(ReportUi.roleLabel(user.role));
        info.setText(getString(R.string.admin_message_user_info, role,
                TextUtils.isEmpty(user.email) ? "-" : user.email,
                TextUtils.isEmpty(user.institutionalId) ? "-" : user.institutionalId));
        UserUi.bindVerification(verification, user);

        ArrayAdapter<String> roleAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, roleLabels());
        roleAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        roleSpinner.setAdapter(roleAdapter);
        roleSpinner.setSelection(rolePosition(user.role));

        boolean self = user.id.equals(currentAdminId);
        selfLabel.setVisibility(self ? View.VISIBLE : View.GONE);
        boolean pending = Constants.VERIFICATION_PENDING.equals(user.verificationStatus);
        boolean rejected = Constants.VERIFICATION_REJECTED.equals(user.verificationStatus);
        boolean studentOrTeacher = Constants.ROLE_STUDENT.equals(user.role)
                || Constants.ROLE_TEACHER.equals(user.role);
        verify.setVisibility((pending || rejected) ? View.VISIBLE : View.GONE);
        reject.setVisibility(pending ? View.VISIBLE : View.GONE);
        roleSpinner.setEnabled(!self);
        applyRole.setEnabled(!self);
        delete.setEnabled(!self);

        View[] actions = {roleSpinner, applyRole, verify, reject, delete};
        setActionsEnabled(actions, !managingUserIds.contains(user.id));
        if (self) {
            roleSpinner.setEnabled(false);
            applyRole.setEnabled(false);
            delete.setEnabled(false);
        }

        verify.setOnClickListener(view -> manageUser(user.id, row, actions, () -> {
            auth().verifyUser(user.id);
            return null;
        }, R.string.admin_message_user_verified));
        reject.setOnClickListener(view -> manageUser(user.id, row, actions, () -> {
            auth().rejectUser(user.id);
            return null;
        }, R.string.admin_message_user_rejected));
        applyRole.setOnClickListener(view -> confirmRoleChange(user, roleSpinner, row, actions));
        delete.setOnClickListener(view -> confirmDeleteUser(user, row, actions));

        usersContainer.addView(row);
    }

    private String[] roleLabels() {
        String[] labels = new String[USER_ROLE_LABELS.length];
        for (int index = 0; index < USER_ROLE_LABELS.length; index++) {
            labels[index] = getString(USER_ROLE_LABELS[index]);
        }
        return labels;
    }

    private static int rolePosition(String role) {
        for (int index = 0; index < USER_ROLES.length; index++) {
            if (USER_ROLES[index].equals(role)) return index;
        }
        return 0;
    }

    private void confirmRoleChange(User user, Spinner roleSpinner, View row, View[] actions) {
        int position = roleSpinner.getSelectedItemPosition();
        if (position < 0 || position >= USER_ROLES.length) {
            message(R.string.ui_role_invalid);
            return;
        }
        String newRole = USER_ROLES[position];
        if (newRole.equals(user.role)) {
            message(R.string.admin_message_role_unchanged);
            return;
        }
        String currentRoleLabel = getString(ReportUi.roleLabel(user.role));
        String newRoleLabel = getString(USER_ROLE_LABELS[position]);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.admin_message_role_dialog_title)
                .setMessage(getString(R.string.admin_message_role_dialog_body,
                        currentRoleLabel, newRoleLabel))
                .setNegativeButton(R.string.fixora_cancel, null)
                .setPositiveButton(R.string.fixora_confirm, (dialog, which) ->
                        manageUser(user.id, row, actions, () -> {
                            auth().updateUserRole(user.id, newRole);
                            return null;
                        }, R.string.admin_message_user_role_updated))
                .show();
    }

    private void confirmDeleteUser(User user, View row, View[] actions) {
        String displayName = TextUtils.isEmpty(user.fullName)
                ? getString(R.string.admin_message_unnamed_user) : user.fullName;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.admin_message_delete_dialog_title)
                .setMessage(getString(R.string.admin_message_delete_dialog_body, displayName))
                .setNegativeButton(R.string.fixora_cancel, null)
                .setPositiveButton(R.string.fixora_confirm, (dialog, which) ->
                        manageUser(user.id, row, actions, () -> {
                            auth().deleteUser(user.id);
                            return null;
                        }, R.string.admin_message_user_deleted))
                .show();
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
            loadTechniciansAndReports(showState(
                    techniciansContainer, R.string.admin_technician_message_loading));
        }, error -> {
            managingUserIds.remove(userId);
            if (!adminAuthorized) return;
            if (row.getParent() == usersContainer) {
                setActionsEnabled(actions, true);
                Spinner roleSpinner = row.findViewById(R.id.spinnerUserRole);
                if (userId.equals(currentAdminId)) {
                    roleSpinner.setEnabled(false);
                    row.findViewById(R.id.btnApplyUserRole).setEnabled(false);
                    row.findViewById(R.id.btnDeleteUser).setEnabled(false);
                }
            } else {
                loadUsers();
            }
            showError(error);
        });
    }

    private void loadTechniciansAndReports(TextView techniciansLoading) {
        runData(() -> auth().getTechniciansForAdmin(), list -> {
            if (techniciansLoading.getParent() != techniciansContainer) return;
            technicians = list;
            renderTechnicians();
            TextView reportsLoading = showState(
                    reportsContainer, R.string.admin_technician_message_loading);
            loadReports(reportsLoading);
        }, error -> {
            if (techniciansLoading.getParent() == techniciansContainer) {
                techniciansLoading.setText(R.string.admin_message_technicians_error);
            }
        });
    }

    private void renderTechnicians() {
        techniciansContainer.removeAllViews();
        if (technicians.isEmpty()) {
            showState(techniciansContainer, R.string.admin_message_empty_technicians);
            return;
        }
        for (User technician : technicians) {
            View item = getLayoutInflater().inflate(
                    R.layout.item_admin_technician, techniciansContainer, false);
            TextView name = item.findViewById(R.id.txtAdminTechnicianName);
            TextView id = item.findViewById(R.id.txtAdminTechnicianId);
            name.setText(TextUtils.isEmpty(technician.fullName)
                    ? getString(R.string.admin_message_unnamed_user) : technician.fullName);
            id.setText(getString(R.string.admin_message_technician_id, technician.id));
            techniciansContainer.addView(item);
        }
    }

    private void loadReports(TextView loading) {
        runData(() -> reports().getAllReportsForAdmin(), reports -> {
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
        TextView reportId = row.findViewById(R.id.txtAdminReportId);
        TextView title = row.findViewById(R.id.txtAdminReportTitle);
        TextView status = row.findViewById(R.id.txtAdminReportStatus);
        TextView location = row.findViewById(R.id.txtAdminReportLocation);
        TextView assignedTechnician = row.findViewById(R.id.txtAdminReportTechnician);
        Spinner technicianSpinner = row.findViewById(R.id.spinnerTechnician);
        View assign = row.findViewById(R.id.btnAssignTechnician);
        View reject = row.findViewById(R.id.btnRejectReport);
        View confirm = row.findViewById(R.id.btnConfirmResolution);
        View reopen = row.findViewById(R.id.btnReopenResolution);
        View details = row.findViewById(R.id.btnAdminDetails);
        View deleteReport = row.findViewById(R.id.btnDeleteReport);

        reportId.setText(getString(R.string.admin_message_report_id, report.id));
        title.setText(TextUtils.isEmpty(report.title)
                ? getString(R.string.admin_technician_message_untitled_report) : report.title);
        ReportUi.bindStatus(status, report.status);
        String place = TextUtils.isEmpty(report.location)
                ? getString(R.string.admin_technician_message_missing_location) : report.location;
        location.setText(getString(R.string.admin_technician_message_report_location, place));
        assignedTechnician.setText(TextUtils.isEmpty(report.technicianId)
                ? getString(R.string.admin_message_report_unassigned)
                : getString(R.string.admin_message_report_assigned_to, report.technicianId));
        details.setOnClickListener(view -> openReport(report.id));

        List<String> technicianChoices = new ArrayList<>();
        for (User technician : technicians) {
            technicianChoices.add(getString(R.string.admin_message_technician_choice,
                    technician.fullName, technician.id));
        }
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, technicianChoices);
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        technicianSpinner.setAdapter(spinnerAdapter);

        boolean submitted = Constants.SUBMITTED_TO_ADMIN.equals(report.status);
        boolean canAssign = submitted || Constants.PENDING_VALIDATION.equals(report.status);
        boolean toConfirm = Constants.TO_CONFIRM.equals(report.status);
        int assignmentVisibility = canAssign ? View.VISIBLE : View.GONE;
        technicianSpinner.setVisibility(assignmentVisibility);
        assign.setVisibility(assignmentVisibility);
        reject.setVisibility(submitted ? View.VISIBLE : View.GONE);
        confirm.setVisibility(toConfirm ? View.VISIBLE : View.GONE);
        reopen.setVisibility(toConfirm ? View.VISIBLE : View.GONE);

        View[] actions = {technicianSpinner, assign, reject, confirm, reopen, deleteReport};
        setActionsEnabled(actions, !updatingReportIds.contains(report.id));
        assign.setEnabled(canAssign && !technicians.isEmpty());

        if (canAssign) {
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
        }
        if (submitted) {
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
        deleteReport.setOnClickListener(view -> confirmDeleteReport(report, row, actions));

        reportsContainer.addView(row);
    }

    private void confirmDeleteReport(Report report, View row, View[] actions) {
        String displayTitle = TextUtils.isEmpty(report.title)
                ? getString(R.string.admin_technician_message_untitled_report) : report.title;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.admin_message_delete_report_dialog_title)
                .setMessage(getString(R.string.admin_message_delete_report_dialog_body, displayTitle))
                .setNegativeButton(R.string.fixora_cancel, null)
                .setPositiveButton(R.string.fixora_delete, (dialog, which) ->
                        writeReport(report.id, row, actions, () -> {
                            reports().deleteReport(report.id);
                            return null;
                        }, R.string.admin_message_report_deleted))
                .show();
    }

    private void writeReport(String reportId, View row, View[] actions, Callable<Void> write,
                             @StringRes int successMessage) {
        if (!adminAuthorized || row.getParent() != reportsContainer
                || !updatingReportIds.add(reportId)) {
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
                boolean canAssign = row.findViewById(R.id.spinnerTechnician).getVisibility() == View.VISIBLE;
                row.findViewById(R.id.btnAssignTechnician).setEnabled(canAssign && !technicians.isEmpty());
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
        state.setTextAppearance(R.style.TextAppearance_Fixora_Metadata);
        int padding = Math.round(12 * getResources().getDisplayMetrics().density);
        state.setPadding(0, padding, 0, padding);
        container.addView(state);
        return state;
    }
}
