package com.adamOmar.fixora.repositories;

import com.adamOmar.fixora.database.DatabaseHelper;
import com.adamOmar.fixora.R;
import com.adamOmar.fixora.models.Comment;
import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.Constants;
import com.adamOmar.fixora.utils.UserFacingException;

import java.util.List;

/**
 * Implémentation SQLite de ReportData.
 */
public class ReportRepository implements ReportData {

    private final DatabaseHelper databaseHelper;
    private final AuthData auth;

    public ReportRepository(DatabaseHelper databaseHelper, AuthData auth) {
        this.databaseHelper = databaseHelper;
        this.auth = auth;
    }

    @Override
    public List<Report> getReports() {
        User currentUser = requireAuthenticatedUser();
        List<Report> reports = databaseHelper.getReports();
        databaseHelper.applyUserVoteState(reports, currentUser.id);
        return reports;
    }

    @Override
    public List<Report> getReportsByAuthor(String authorId) {
        User currentUser = requireAuthenticatedUser();
        List<Report> reports = databaseHelper.getReportsByAuthor(authorId);
        databaseHelper.applyUserVoteState(reports, currentUser.id);
        return reports;
    }

    @Override
    public List<Report> getReportsForAdmin() {
        requireRole(Constants.ROLE_ADMIN);
        return databaseHelper.getReportsForAdmin();
    }

    @Override
    public List<Report> getAllReportsForAdmin() {
        requireRole(Constants.ROLE_ADMIN);
        return databaseHelper.getAllReportsForAdmin();
    }

    @Override
    public List<Report> getCompletedReportsForTechnician(String technicianId) {
        requireAuthenticatedUser();
        return databaseHelper.getCompletedReportsForTechnician(technicianId);
    }

    @Override
    public List<Report> getReportsForTechnician(String technicianId) {
        User currentUser = requireRole(Constants.ROLE_TECHNICIAN);
        if (!currentUser.id.equals(technicianId)) {
            throw UserFacingException.security(R.string.ui_technician_assignments_only);
        }
        return databaseHelper.getReportsForTechnician(currentUser.id);
    }

    @Override
    public Report getReport(String reportId) {
        User currentUser = requireAuthenticatedUser();
        Report report = databaseHelper.getReport(reportId);
        if (report != null) {
            databaseHelper.applyUserVoteState(java.util.Collections.singletonList(report), currentUser.id);
        }
        return report;
    }

    @Override
    public List<Comment> getComments(String reportId) {
        requireAuthenticatedUser();
        return databaseHelper.getComments(reportId);
    }

    @Override
    public void createReport(Report report) {
        User currentUser = requireAuthenticatedUser();
        if (!Constants.ROLE_STUDENT.equals(currentUser.role)
                && !Constants.ROLE_TEACHER.equals(currentUser.role)) {
            throw UserFacingException.security(R.string.ui_publish_roles_only);
        }
        if (!currentUser.verified) {
            throw UserFacingException.security(R.string.ui_verification_required);
        }
        if (report == null
                || isBlank(report.title)
                || isBlank(report.description)
                || isBlank(report.location)
                || isBlank(report.observedAt)) {
            throw UserFacingException.argument(R.string.ui_report_fields_required);
        }

        report.authorId = currentUser.id;
        report.authorName = currentUser.fullName;
        report.authorRole = currentUser.role;
        databaseHelper.createReportTransaction(report);
    }

    @Override
    public void addComment(String reportId, String uid, String name, String text) {
        User currentUser = requireAuthenticatedUser();
        if (!Constants.ROLE_STUDENT.equals(currentUser.role)
                && !Constants.ROLE_TEACHER.equals(currentUser.role)
                && !Constants.ROLE_ADMIN.equals(currentUser.role)) {
            throw UserFacingException.security(R.string.ui_comment_roles_only);
        }
        if (isBlank(text)) {
            throw UserFacingException.argument(R.string.ui_comment_required);
        }
        databaseHelper.addComment(reportId, currentUser.id, currentUser.fullName, text);
    }

    @Override
    public void deleteComment(String commentId) {
        requireRole(Constants.ROLE_ADMIN);
        databaseHelper.deleteComment(commentId);
    }

    @Override
    public void deleteReport(String reportId) {
        User currentUser = requireAuthenticatedUser();
        Report report = databaseHelper.getReport(reportId);
        if (report == null) {
            throw UserFacingException.state(R.string.ui_report_not_found);
        }
        boolean canDelete = Constants.ROLE_ADMIN.equals(currentUser.role)
                || currentUser.id.equals(report.authorId);
        if (!canDelete) {
            throw UserFacingException.security(R.string.ui_report_delete_forbidden);
        }
        databaseHelper.deleteReport(reportId);
    }

    @Override
    public void vote(String reportId, String uid, String role, int value) {
        User currentUser = requireAuthenticatedUser();
        if (!Constants.ROLE_STUDENT.equals(currentUser.role)
                && !Constants.ROLE_TEACHER.equals(currentUser.role)) {
            throw UserFacingException.security(R.string.ui_vote_roles_only);
        }
        databaseHelper.voteTransaction(reportId, currentUser.id, currentUser.role, value);
    }

    @Override
    public void assignTechnician(String reportId, String technicianId) {
        requireRole(Constants.ROLE_ADMIN);
        databaseHelper.assignTechnician(reportId, technicianId);
    }

    @Override
    public void rejectReport(String reportId) {
        requireRole(Constants.ROLE_ADMIN);
        databaseHelper.rejectReport(reportId);
    }

    @Override
    public void technicianFinished(String reportId) {
        User technician = requireRole(Constants.ROLE_TECHNICIAN);
        databaseHelper.technicianFinished(reportId, technician.id);
    }

    @Override
    public void confirmResolution(String reportId) {
        requireRole(Constants.ROLE_ADMIN);
        databaseHelper.confirmResolution(reportId);
    }

    @Override
    public void reopenResolution(String reportId) {
        requireRole(Constants.ROLE_ADMIN);
        databaseHelper.reopenResolution(reportId);
    }

    private User requireAuthenticatedUser() {
        User currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            throw UserFacingException.security(R.string.ui_session_expired);
        }
        return currentUser;
    }

    private User requireRole(String expectedRole) {
        User currentUser = requireAuthenticatedUser();
        if (!expectedRole.equals(currentUser.role)) {
            throw UserFacingException.security(R.string.ui_role_required);
        }
        return currentUser;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
