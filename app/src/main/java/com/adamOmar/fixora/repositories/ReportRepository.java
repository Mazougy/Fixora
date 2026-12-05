package com.adamOmar.fixora.repositories;

import com.adamOmar.fixora.database.DatabaseHelper;
import com.adamOmar.fixora.models.Comment;
import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.Constants;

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
        requireAuthenticatedUser();
        return databaseHelper.getReports();
    }

    @Override
    public List<Report> getReportsByAuthor(String authorId) {
        requireAuthenticatedUser();
        return databaseHelper.getReportsByAuthor(authorId);
    }

    @Override
    public List<Report> getReportsForAdmin() {
        requireRole(Constants.ROLE_ADMIN);
        return databaseHelper.getReportsForAdmin();
    }

    @Override
    public List<Report> getReportsForTechnician(String technicianId) {
        User currentUser = requireRole(Constants.ROLE_TECHNICIAN);
        if (!currentUser.id.equals(technicianId)) {
            throw new SecurityException("Accès refusé aux interventions d'un autre technicien.");
        }
        return databaseHelper.getReportsForTechnician(currentUser.id);
    }

    @Override
    public Report getReport(String reportId) {
        requireAuthenticatedUser();
        return databaseHelper.getReport(reportId);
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
            throw new SecurityException("Ce profil ne peut pas publier de signalement.");
        }
        if (!currentUser.verified) {
            throw new SecurityException("Votre profil doit être vérifié par l'administration avant de publier.");
        }
        if (report == null
                || isBlank(report.title)
                || isBlank(report.description)
                || isBlank(report.location)
                || isBlank(report.observedAt)) {
            throw new IllegalArgumentException("Tous les champs du signalement sont obligatoires.");
        }

        report.authorId = currentUser.id;
        report.authorName = currentUser.fullName;
        report.authorRole = currentUser.role;
        databaseHelper.createReportTransaction(report);
    }

    @Override
    public void addComment(String reportId, String uid, String name, String text) {
        User currentUser = requireAuthenticatedUser();
        if (isBlank(text)) {
            throw new IllegalArgumentException("Le commentaire ne peut pas être vide.");
        }
        databaseHelper.addComment(reportId, currentUser.id, currentUser.fullName, text);
    }

    @Override
    public void vote(String reportId, String uid, String role, int value) {
        User currentUser = requireAuthenticatedUser();
        if (!Constants.ROLE_STUDENT.equals(currentUser.role)
                && !Constants.ROLE_TEACHER.equals(currentUser.role)) {
            throw new SecurityException("Seuls les étudiants et enseignants peuvent voter.");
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

    private User requireAuthenticatedUser() {
        User currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            throw new SecurityException("Session expirée, veuillez vous reconnecter.");
        }
        return currentUser;
    }

    private User requireRole(String expectedRole) {
        User currentUser = requireAuthenticatedUser();
        if (!expectedRole.equals(currentUser.role)) {
            throw new SecurityException("Accès refusé : rôle " + expectedRole + " requis.");
        }
        return currentUser;
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
