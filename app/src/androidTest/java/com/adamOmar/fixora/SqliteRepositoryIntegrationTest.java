package com.adamOmar.fixora;

import android.content.Context;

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

        authRepository.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
        List<User> unverifiedUsers = authRepository.getUnverifiedUsers();
        assertEquals(1, unverifiedUsers.size());
        assertEquals(unverifiedTeacher.id, unverifiedUsers.get(0).id);
        authRepository.verifyUser(unverifiedTeacher.id);
        authRepository.logout();

        User teacher = authRepository.login("enseignant" + INSTITUTIONAL_DOMAIN, "Teacher123!");
        assertNotNull(teacher);
        assertTrue(teacher.verified);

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
        reportRepository.confirmResolution(report.id);
        assertEquals(Constants.RESOLVED, reportRepository.getReport(report.id).status);

        databaseHelper.close();
        databaseHelper = null;
        openRepositories();

        User restoredAdmin = authRepository.getCurrentUser();
        assertNotNull(restoredAdmin);
        assertEquals(admin.id, restoredAdmin.id);
        assertEquals(Constants.RESOLVED, reportRepository.getReport(report.id).status);
        assertEquals(1, reportRepository.getComments(report.id).size());
    }

    private void openRepositories() {
        databaseHelper = new DatabaseHelper(context, TEST_DATABASE);
        authRepository = new AuthRepository(context, databaseHelper);
        reportRepository = new ReportRepository(databaseHelper, authRepository);
    }
}
