package com.adamOmar.fixora.legacy;

import com.adamOmar.fixora.models.Comment;
import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.repositories.AuthData;
import com.adamOmar.fixora.repositories.AuthRepository;
import com.adamOmar.fixora.repositories.ReportData;
import com.adamOmar.fixora.repositories.ReportRepository;
import com.adamOmar.fixora.utils.Constants;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutionException;

/** Relais temporaire pour les données existantes, jusqu'à l'intégration des repositories SQLite. */
public final class FirebaseData implements AuthData, ReportData {
    private final AuthRepository authRepository = new AuthRepository();
    private final ReportRepository reportRepository = new ReportRepository();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    @Override
    public User login(String email, String password) throws Exception {
        try {
            await(authRepository.login(email, password));
        } catch (FirebaseAuthInvalidCredentialsException | FirebaseAuthInvalidUserException e) {
            return null;
        }

        try {
            return getCurrentUser();
        } catch (Exception e) {
            logout();
            throw e;
        }
    }

    @Override
    public void register(String name, String email, String password, String institutionalId,
                         String role) throws Exception {
        try {
            await(authRepository.register(name, email, password, institutionalId, role));
        } finally {
            // Firebase ouvre automatiquement une session à la création du compte.
            logout();
        }
    }

    @Override
    public User getCurrentUser() throws Exception {
        FirebaseUser account = FirebaseAuth.getInstance().getCurrentUser();
        if (account == null) return null;

        DocumentSnapshot document = await(db.collection(Constants.USERS).document(account.getUid()).get());
        if (!document.exists()) {
            logout();
            throw new IllegalStateException("Profil introuvable.");
        }
        User user = toUser(document);
        if (user.email == null) user.email = account.getEmail();
        return user;
    }

    @Override
    public void logout() {
        authRepository.logout();
    }

    @Override
    public List<User> getUnverifiedUsers() throws Exception {
        List<User> users = new ArrayList<>();
        for (DocumentSnapshot document : await(db.collection(Constants.USERS).get())) {
            User user = toUser(document);
            if (Boolean.FALSE.equals(document.getBoolean("verified"))
                    && (Constants.ROLE_STUDENT.equals(user.role) || Constants.ROLE_TEACHER.equals(user.role))) {
                users.add(user);
            }
        }
        users.sort(Comparator.comparing(user -> user.fullName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return users;
    }

    @Override
    public void verifyUser(String userId) throws Exception {
        await(reportRepository.verifyUser(userId));
    }

    @Override
    public List<Report> getReports() throws Exception {
        return readReports(db.collection(Constants.REPORTS).orderBy("createdAt", Query.Direction.DESCENDING));
    }

    @Override
    public List<Report> getReportsByAuthor(String authorId) throws Exception {
        return readReports(db.collection(Constants.REPORTS).whereEqualTo("authorId", authorId));
    }

    @Override
    public List<Report> getReportsForAdmin() throws Exception {
        return readReports(db.collection(Constants.REPORTS).whereIn("status",
                Arrays.asList(Constants.SUBMITTED_TO_ADMIN, Constants.TO_CONFIRM)));
    }

    @Override
    public List<Report> getReportsForTechnician(String technicianId) throws Exception {
        return readReports(db.collection(Constants.REPORTS).whereEqualTo("technicianId", technicianId));
    }

    @Override
    public Report getReport(String reportId) throws Exception {
        return toReport(await(db.collection(Constants.REPORTS).document(reportId).get()));
    }

    @Override
    public List<Comment> getComments(String reportId) throws Exception {
        List<Comment> comments = new ArrayList<>();
        Query query = db.collection(Constants.REPORTS).document(reportId)
                .collection(Constants.COMMENTS).orderBy("createdAt");
        for (DocumentSnapshot document : await(query.get())) {
            Comment comment = document.toObject(Comment.class);
            if (comment != null) comments.add(comment);
        }
        return comments;
    }

    @Override
    public void createReport(Report report) throws Exception {
        await(reportRepository.createReport(report));
    }

    @Override
    public void addComment(String reportId, String uid, String name, String text) throws Exception {
        await(reportRepository.addComment(reportId, uid, name, text));
    }

    @Override
    public void vote(String reportId, String uid, String role, int value) throws Exception {
        await(reportRepository.vote(reportId, uid, role, value));
    }

    @Override
    public void assignTechnician(String reportId, String technicianId) throws Exception {
        await(reportRepository.assignTechnician(reportId, technicianId));
    }

    @Override
    public void rejectReport(String reportId) throws Exception {
        await(reportRepository.rejectReport(reportId));
    }

    @Override
    public void technicianFinished(String reportId) throws Exception {
        await(reportRepository.technicianFinished(reportId));
    }

    @Override
    public void confirmResolution(String reportId) throws Exception {
        await(reportRepository.confirmResolution(reportId));
    }

    private List<Report> readReports(Query query) throws Exception {
        List<Report> reports = new ArrayList<>();
        for (DocumentSnapshot document : await(query.get())) {
            Report report = toReport(document);
            if (report != null) reports.add(report);
        }
        reports.sort(Comparator.comparing((Report report) -> report.createdAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return reports;
    }

    private static Report toReport(DocumentSnapshot document) {
        Report report = document.toObject(Report.class);
        if (report != null) report.id = document.getId();
        return report;
    }

    private static User toUser(DocumentSnapshot document) {
        User user = new User(document.getString("fullName"), document.getString("email"),
                document.getString("role"), document.getString("institutionalId"),
                Boolean.TRUE.equals(document.getBoolean("verified")));
        user.id = document.getId();
        return user;
    }

    private static <T> T await(Task<T> task) throws Exception {
        try {
            return Tasks.await(task);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof Exception) throw (Exception) e.getCause();
            throw e;
        }
    }
}
