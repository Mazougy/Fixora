package com.adamOmar.fixora;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.adamOmar.fixora.database.DatabaseHelper;
import com.adamOmar.fixora.models.Comment;
import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.repositories.AuthRepository;
import com.adamOmar.fixora.repositories.ReportRepository;
import com.adamOmar.fixora.utils.Constants;
import com.adamOmar.fixora.utils.SessionManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class SqliteRepositoryIntegrationTest {
    private static final String TEST_DATABASE = "fixora-integration-test.db";
    private static final String INSTITUTIONAL_DOMAIN = "@fsm.u-monastir.tn";

    private Context context;
    private DatabaseHelper databaseHelper;
    private AuthRepository authRepository;
    private ReportRepository reportRepository;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        new SessionManager(context).clearSession();
        context.deleteDatabase(TEST_DATABASE);
        openRepositories();
    }

    @After
    public void tearDown() {
        if (authRepository != null) authRepository.logout();
        if (databaseHelper != null) databaseHelper.close();
        context.deleteDatabase(TEST_DATABASE);
    }

    @Test
    public void publishingRequiresAdministratorVerification() {
        String email = "pending.teacher" + INSTITUTIONAL_DOMAIN;
        authRepository.register("Pending Teacher", email, "Teacher123!", "22334455", Constants.ROLE_TEACHER);
        User teacher = authRepository.login(email, "Teacher123!");
        assertNotNull(teacher);

        Report report = new Report();
        report.title = "Projector flickers";
        report.description = "The image cuts out.";
        report.location = "B12";
        report.observedAt = "2026-12-08T10:00:00";
        assertThrows(SecurityException.class, () -> reportRepository.createReport(report));

        authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        authRepository.rejectUser(teacher.id);
        authRepository.login(email, "Teacher123!");
        assertThrows(SecurityException.class, () -> reportRepository.createReport(report));
        assertTrue(reportRepository.getReports().isEmpty());

        authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        authRepository.verifyUser(teacher.id);
        authRepository.login(email, "Teacher123!");
        reportRepository.createReport(report);
        assertEquals(teacher.id, reportRepository.getReport(report.id).authorId);
    }

    @Test
    public void completeWorkflowPersistsAcrossDatabaseReopen() {
        assertNull(authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "incorrect"));

        User admin = authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        assertNotNull(admin);
        assertEquals(Constants.ROLE_ADMIN, admin.role);
        authRepository.logout();

        authRepository.register("Nouveau Enseignant", "nouveau.enseignant" + INSTITUTIONAL_DOMAIN,
                "Teacher123!", "11223344", Constants.ROLE_TEACHER);
        User unverifiedTeacher = authRepository.login(
                "nouveau.enseignant" + INSTITUTIONAL_DOMAIN, "Teacher123!");
        assertNotNull(unverifiedTeacher);
        assertFalse(unverifiedTeacher.verified);
        authRepository.logout();

        authRepository.register("Compte Non Reel", "non.reel" + INSTITUTIONAL_DOMAIN,
                "Student123!", "55667788", Constants.ROLE_STUDENT);
        User rejectedStudent = authRepository.login(
                "non.reel" + INSTITUTIONAL_DOMAIN, "Student123!");
        assertNotNull(rejectedStudent);
        authRepository.logout();

        authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        List<User> unverifiedUsers = authRepository.getUnverifiedUsers();
        assertEquals(2, unverifiedUsers.size());
        authRepository.verifyUser(unverifiedTeacher.id);
        authRepository.rejectUser(rejectedStudent.id);
        authRepository.promoteToTechnician(unverifiedTeacher.id);
        assertEquals(Constants.VERIFICATION_REJECTED,
                databaseHelper.getUserById(rejectedStudent.id).verificationStatus);
        authRepository.logout();

        User promotedTechnician = authRepository.login(
                "nouveau.enseignant" + INSTITUTIONAL_DOMAIN, "Teacher123!");
        assertNotNull(promotedTechnician);
        assertEquals(Constants.ROLE_TECHNICIAN, promotedTechnician.role);
        assertTrue(reportRepository.getReportsForTechnician(promotedTechnician.id).isEmpty());
        authRepository.logout();

        User teacher = authRepository.login("enseignant" + INSTITUTIONAL_DOMAIN, "Teacher123!");
        assertNotNull(teacher);
        assertTrue(teacher.verified);
        authRepository.updateProfile(teacher.id, "Omar Enseignant Modifie",
                "omar.modifie" + INSTITUTIONAL_DOMAIN);
        authRepository.logout();
        teacher = authRepository.login("omar.modifie" + INSTITUTIONAL_DOMAIN, "Teacher123!");
        assertNotNull(teacher);
        assertEquals("Omar Enseignant Modifie", teacher.fullName);

        Report report = new Report();
        report.title = "Lumière défectueuse";
        report.description = "Le couloir du premier étage reste sombre.";
        report.location = "Bloc B";
        report.observedAt = "Aujourd'hui";
        report.photoUrl = "";
        reportRepository.createReport(report);

        assertNotNull(report.id);
        assertEquals(Constants.SUBMITTED_TO_ADMIN, report.status);
        assertEquals(1, reportRepository.getReportsByAuthor(teacher.id).size());

        reportRepository.addComment(report.id, teacher.id, teacher.fullName, "Prise en charge demandée.");
        List<Comment> comments = reportRepository.getComments(report.id);
        assertEquals(1, comments.size());
        assertEquals("Prise en charge demandée.", comments.get(0).text);
        authRepository.logout();

        User student = authRepository.login("etudiant" + INSTITUTIONAL_DOMAIN, "Student123!");
        assertNotNull(student);
        reportRepository.vote(report.id, student.id, student.role, 1);
        assertThrows(IllegalStateException.class,
                () -> reportRepository.vote(report.id, student.id, student.role, 1));
        authRepository.logout();

        authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        assertEquals(1, reportRepository.getReportsForAdmin().size());
        reportRepository.assignTechnician(report.id, "tech_1");
        authRepository.logout();

        User technician = authRepository.login(
                "technicien1" + INSTITUTIONAL_DOMAIN, "Tech123!");
        assertNotNull(technician);
        List<Report> technicianReports = reportRepository.getReportsForTechnician(technician.id);
        assertEquals(1, technicianReports.size());
        assertEquals(report.id, technicianReports.get(0).id);
        reportRepository.technicianFinished(report.id);
        authRepository.logout();

        authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        assertEquals(Constants.TO_CONFIRM, reportRepository.getReport(report.id).status);
        reportRepository.reopenResolution(report.id);
        assertEquals(Constants.IN_PROGRESS, reportRepository.getReport(report.id).status);
        authRepository.logout();

        authRepository.login("technicien1" + INSTITUTIONAL_DOMAIN, "Tech123!");
        reportRepository.technicianFinished(report.id);
        authRepository.logout();

        authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        reportRepository.confirmResolution(report.id);
        assertEquals(Constants.RESOLVED, reportRepository.getReport(report.id).status);
        assertEquals("Omar Enseignant Modifie", reportRepository.getReport(report.id).authorName);

        databaseHelper.close();
        databaseHelper = null;
        openRepositories();

        User restoredAdmin = authRepository.getCurrentUser();
        assertNotNull(restoredAdmin);
        assertEquals(admin.id, restoredAdmin.id);
        assertEquals(Constants.RESOLVED, reportRepository.getReport(report.id).status);
        assertEquals(1, reportRepository.getComments(report.id).size());
        assertEquals("Omar Enseignant Modifie", reportRepository.getComments(report.id).get(0).authorName);
        verifyVersionOneMigrationPreservesUsers();
    }

    @Test
    public void adminCanVerifyChangeRoleAndDeleteAccountWithoutHistory() {
        authRepository.register("Compte Test Temporaire", "temporaire" + INSTITUTIONAL_DOMAIN,
                "Student123!", "10203040", Constants.ROLE_STUDENT);
        User temporary = authRepository.login(
                "temporaire" + INSTITUTIONAL_DOMAIN, "Student123!");
        assertNotNull(temporary);
        authRepository.logout();

        User admin = authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        assertNotNull(admin);
        authRepository.verifyUser(temporary.id);
        authRepository.updateUserRole(temporary.id, Constants.ROLE_TEACHER);

        User updated = databaseHelper.getUserById(temporary.id);
        assertNotNull(updated);
        assertTrue(updated.verified);
        assertEquals(Constants.ROLE_TEACHER, updated.role);
        assertEquals(Constants.VERIFICATION_VERIFIED, updated.verificationStatus);

        assertThrows(IllegalArgumentException.class,
                () -> authRepository.updateUserRole(temporary.id, "unknown"));
        assertThrows(SecurityException.class,
                () -> authRepository.updateUserRole(admin.id, Constants.ROLE_TECHNICIAN));
        assertThrows(SecurityException.class, () -> authRepository.deleteUser(admin.id));
        assertThrows(IllegalStateException.class,
                () -> databaseHelper.updateUserRole(admin.id, Constants.ROLE_TECHNICIAN));

        authRepository.deleteUser(temporary.id);
        assertNull(databaseHelper.getUserById(temporary.id));
    }

    @Test
    public void referencedAccountCannotBeDeletedAndReportsRemainIntact() {
        User teacher = authRepository.login("enseignant" + INSTITUTIONAL_DOMAIN, "Teacher123!");
        assertNotNull(teacher);
        Report report = new Report();
        report.title = "Tableau endommagé";
        report.description = "Le tableau de la salle B12 est fissuré.";
        report.location = "Salle B12";
        report.observedAt = "Aujourd'hui";
        report.photoUrl = "";
        reportRepository.createReport(report);
        authRepository.logout();

        User admin = authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        assertNotNull(admin);
        assertThrows(IllegalStateException.class,
                () -> authRepository.deleteUser(teacher.id));
        assertNotNull(databaseHelper.getReport(report.id));
        assertEquals(teacher.id, databaseHelper.getReport(report.id).authorId);
    }

    @Test
    public void adminSeesAllReportsAndTechnicianProfileOnlyShowsCompletedAssignments() {
        User teacher = authRepository.login("enseignant" + INSTITUTIONAL_DOMAIN, "Teacher123!");
        assertNotNull(teacher);
        Report report = new Report();
        report.title = "Projecteur hors service";
        report.description = "Le projecteur de la salle C04 ne s'allume plus.";
        report.location = "Salle C04";
        report.observedAt = "Aujourd'hui";
        report.photoUrl = "";
        reportRepository.createReport(report);
        authRepository.logout();

        User admin = authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        assertNotNull(admin);
        List<User> technicianDirectory = authRepository.getTechniciansForAdmin();
        assertTrue(technicianDirectory.stream().anyMatch(user -> "tech_1".equals(user.id)));
        assertEquals(1, reportRepository.getAllReportsForAdmin().size());
        reportRepository.assignTechnician(report.id, "tech_1");
        authRepository.logout();

        User technician = authRepository.login("technicien1" + INSTITUTIONAL_DOMAIN, "Tech123!");
        assertNotNull(technician);
        assertTrue(reportRepository
                .getCompletedReportsForTechnician(technician.id).isEmpty());
        reportRepository.technicianFinished(report.id);
        authRepository.logout();

        admin = authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        assertNotNull(admin);
        reportRepository.confirmResolution(report.id);
        authRepository.logout();

        User student = authRepository.login("etudiant" + INSTITUTIONAL_DOMAIN, "Student123!");
        assertNotNull(student);
        assertNotNull(authRepository.getPublicUser(technician.id));
        assertNull(authRepository.getPublicUser(admin.id));
        List<Report> completed = reportRepository
                .getCompletedReportsForTechnician(technician.id);
        assertEquals(1, completed.size());
        assertEquals(report.id, completed.get(0).id);
        assertEquals(Constants.RESOLVED, completed.get(0).status);
    }

    @Test
    public void adminModeratesCommentsDeletesReportsAndAssignsPendingReports() {
        User student = authRepository.login("etudiant" + INSTITUTIONAL_DOMAIN, "Student123!");
        assertNotNull(student);
        Report pendingReport = new Report();
        pendingReport.title = "Fuite au laboratoire";
        pendingReport.description = "Une fuite lente est visible près de l'évier.";
        pendingReport.location = "Laboratoire L12";
        pendingReport.observedAt = "Aujourd'hui";
        pendingReport.photoUrl = "";
        reportRepository.createReport(pendingReport);
        assertEquals(Constants.PENDING_VALIDATION, pendingReport.status);
        authRepository.logout();

        User admin = authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        assertNotNull(admin);
        reportRepository.assignTechnician(pendingReport.id, "tech_1");
        Report assignedPendingReport = reportRepository.getReport(pendingReport.id);
        assertEquals(Constants.IN_PROGRESS, assignedPendingReport.status);
        assertEquals("tech_1", assignedPendingReport.technicianId);
        authRepository.logout();

        User teacher = authRepository.login("enseignant" + INSTITUTIONAL_DOMAIN, "Teacher123!");
        assertNotNull(teacher);
        Report moderatedReport = new Report();
        moderatedReport.title = "Affichage détérioré";
        moderatedReport.description = "L'affichage du couloir ne fonctionne plus.";
        moderatedReport.location = "Hall principal";
        moderatedReport.observedAt = "Aujourd'hui";
        moderatedReport.photoUrl = "";
        reportRepository.createReport(moderatedReport);
        reportRepository.addComment(moderatedReport.id, teacher.id, teacher.fullName,
                "Commentaire à modérer");
        Comment comment = reportRepository.getComments(moderatedReport.id).get(0);
        assertThrows(SecurityException.class,
                () -> reportRepository.deleteComment(comment.id));
        assertThrows(SecurityException.class,
                () -> reportRepository.deleteReport(moderatedReport.id));
        authRepository.logout();

        User technician = authRepository.login(
                "technicien1" + INSTITUTIONAL_DOMAIN, "Tech123!");
        assertNotNull(technician);
        assertThrows(SecurityException.class,
                () -> reportRepository.addComment(moderatedReport.id,
                        technician.id, technician.fullName, "Réponse du technicien"));
        authRepository.logout();

        admin = authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        assertNotNull(admin);
        reportRepository.deleteComment(comment.id);
        assertTrue(reportRepository.getComments(moderatedReport.id).isEmpty());
        reportRepository.addComment(moderatedReport.id, admin.id, admin.fullName,
                "Contenu laissé avant suppression du signalement");
        reportRepository.deleteReport(moderatedReport.id);
        assertNull(reportRepository.getReport(moderatedReport.id));
        assertTrue(reportRepository.getComments(moderatedReport.id).isEmpty());
    }

    private void verifyVersionOneMigrationPreservesUsers() {
        String migrationDatabase = "fixora-migration-test.db";
        context.deleteDatabase(migrationDatabase);
        SQLiteDatabase legacy = context.openOrCreateDatabase(migrationDatabase, Context.MODE_PRIVATE, null);
        legacy.execSQL("CREATE TABLE users ("
                + "id TEXT NOT NULL PRIMARY KEY, fullName TEXT NOT NULL, email TEXT NOT NULL UNIQUE, "
                + "passwordHash TEXT NOT NULL, passwordSalt TEXT NOT NULL, role TEXT NOT NULL, "
                + "institutionalId TEXT, verified INTEGER NOT NULL DEFAULT 0)");
        ContentValues values = new ContentValues();
        values.put("id", "legacy_user");
        values.put("fullName", "Ancien Utilisateur");
        values.put("email", "ancien" + INSTITUTIONAL_DOMAIN);
        values.put("passwordHash", "hash");
        values.put("passwordSalt", "salt");
        values.put("role", Constants.ROLE_STUDENT);
        values.put("institutionalId", "12344321");
        values.put("verified", 1);
        legacy.insertOrThrow("users", null, values);
        legacy.setVersion(1);
        legacy.close();

        DatabaseHelper migrated = new DatabaseHelper(context, migrationDatabase);
        try {
            User legacyUser = migrated.getUserById("legacy_user");
            assertNotNull(legacyUser);
            assertTrue(legacyUser.verified);
            assertEquals(Constants.VERIFICATION_VERIFIED, legacyUser.verificationStatus);
        } finally {
            migrated.close();
            context.deleteDatabase(migrationDatabase);
        }
    }

    private void openRepositories() {
        databaseHelper = new DatabaseHelper(context, TEST_DATABASE);
        authRepository = new AuthRepository(context, databaseHelper);
        reportRepository = new ReportRepository(databaseHelper, authRepository);
    }
}
