package com.adamOmar.fixora;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.StringRes;

import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.utils.Constants;
import com.adamOmar.fixora.utils.ReportUi;

import java.util.HashSet;
import java.util.Set;

public class TechnicianActivity extends DataActivity {
    private final Set<String> finishingReportIds = new HashSet<>();
    private LinearLayout tasksContainer;
    private String technicianId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_technician);
        tasksContainer = findViewById(R.id.technicianTasksContainer);
    }

    @Override
    protected void onStart() {
        super.onStart();
        technicianId = null;
        TextView loading = showState(R.string.admin_technician_message_loading);

        runData(() -> auth().getCurrentUser(), user -> {
            if (loading.getParent() != tasksContainer) return;
            if (user == null) {
                openLogin();
                return;
            }
            if (!Constants.ROLE_TECHNICIAN.equals(user.role)) {
                message(R.string.technician_message_access_denied);
                finish();
                return;
            }
            technicianId = user.id;
            loadTasks();
        }, error -> {
            if (loading.getParent() == tasksContainer) {
                loading.setText(R.string.admin_technician_message_session_error);
            }
        });
    }

    private void loadTasks() {
        String currentTechnicianId = technicianId;
        TextView loading = showState(R.string.admin_technician_message_loading);
        runData(() -> reports().getReportsForTechnician(currentTechnicianId), reports -> {
            if (loading.getParent() != tasksContainer) return;
            if (reports.isEmpty()) {
                loading.setText(R.string.technician_message_empty_tasks);
                return;
            }
            tasksContainer.removeAllViews();
            for (Report report : reports) addTaskRow(report);
        }, error -> {
            if (loading.getParent() == tasksContainer) {
                loading.setText(R.string.technician_message_tasks_error);
            }
        });
    }

    private void addTaskRow(Report report) {
        View row = getLayoutInflater().inflate(R.layout.item_technician_task, tasksContainer, false);
        TextView title = row.findViewById(R.id.txtTechnicianTitle);
        TextView location = row.findViewById(R.id.txtTechnicianLocation);
        TextView description = row.findViewById(R.id.txtTechnicianDescription);
        View finishButton = row.findViewById(R.id.btnFinishIntervention);

        title.setText(TextUtils.isEmpty(report.title)
                ? getString(R.string.admin_technician_message_untitled_report) : report.title);
        String place = TextUtils.isEmpty(report.location)
                ? getString(R.string.admin_technician_message_missing_location) : report.location;
        location.setText(getString(R.string.admin_technician_message_report_location, place));
        description.setText(report.description);
        description.setVisibility(TextUtils.isEmpty(report.description) ? View.GONE : View.VISIBLE);
        ReportUi.bindStatus(row.findViewById(R.id.txtTechnicianStatus), report.status);
        ReportUi.displayPhoto(row.findViewById(R.id.imgTechnicianPhoto), report.photoUrl);
        row.findViewById(R.id.btnTechnicianDetails).setOnClickListener(view -> openReport(report.id));

        boolean inProgress = Constants.IN_PROGRESS.equals(report.status);
        finishButton.setVisibility(inProgress ? View.VISIBLE : View.GONE);
        if (inProgress) {
            finishButton.setEnabled(!finishingReportIds.contains(report.id));
            finishButton.setOnClickListener(view -> finishIntervention(report.id, row, finishButton));
        }
        tasksContainer.addView(row);
    }

    private void finishIntervention(String reportId, View row, View finishButton) {
        if (technicianId == null || row.getParent() != tasksContainer || !finishingReportIds.add(reportId)) {
            return;
        }
        finishButton.setEnabled(false);
        runData(() -> {
            reports().technicianFinished(reportId);
            return null;
        }, unused -> {
            finishingReportIds.remove(reportId);
            if (technicianId == null) return;
            message(R.string.technician_message_intervention_finished);
            loadTasks();
        }, error -> {
            finishingReportIds.remove(reportId);
            if (technicianId == null) return;
            if (row.getParent() == tasksContainer) {
                finishButton.setEnabled(true);
            } else {
                loadTasks();
            }
            showError(error);
        });
    }

    private TextView showState(@StringRes int text) {
        tasksContainer.removeAllViews();
        TextView state = new TextView(this);
        state.setText(text);
        state.setTextSize(16);
        int padding = Math.round(12 * getResources().getDisplayMetrics().density);
        state.setPadding(0, padding, 0, padding);
        tasksContainer.addView(state);
        return state;
    }
}
