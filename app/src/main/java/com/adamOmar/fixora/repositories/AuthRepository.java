package com.adamOmar.fixora.repositories;

import android.content.Context;

import com.adamOmar.fixora.database.DatabaseHelper;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.Constants;
import com.adamOmar.fixora.utils.SessionManager;

import java.util.List;
import java.util.Locale;

/**
 * Implémentation SQLite de AuthData.
 */
public class AuthRepository implements AuthData {

    private static final String INSTITUTIONAL_DOMAIN = "@fsm.u-monastir.tn";

    private final DatabaseHelper databaseHelper;
    private final SessionManager sessionManager;

    public AuthRepository(Context context, DatabaseHelper databaseHelper) {
        this.databaseHelper = databaseHelper;
        this.sessionManager = new SessionManager(context);
    }

    @Override
    public User login(String email, String password) {
        if (email == null || password == null || password.isEmpty()) {
            return null;
        }
        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
        if (!isValidInstitutionalEmail(cleanEmail)) {
            return null;
        }
        User user = databaseHelper.authenticateUser(cleanEmail, password);
        if (user == null) {
            return null;
        }
        sessionManager.saveSessionUserId(user.id);
        return user;
    }

    @Override
    public void register(String name, String email, String password, String institutionalId, String role) {
        String cleanName = name == null ? "" : name.trim();
        if (cleanName.isEmpty() || !cleanName.contains(" ") || cleanName.length() < 10) {
            throw new IllegalArgumentException("Le nom complet doit contenir un espace et au moins 10 caractères.");
        }

        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!isValidInstitutionalEmail(cleanEmail)) {
            throw new IllegalArgumentException("L'adresse e-mail doit se terminer par @fsm.u-monastir.tn.");
        }

        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Le mot de passe doit contenir au moins 6 caractères.");
        }

        String cleanInstId = institutionalId == null ? "" : institutionalId.trim();
        if (!cleanInstId.matches("\\d{8}")) {
            throw new IllegalArgumentException("Le numéro d'inscription doit contenir exactement 8 chiffres.");
        }

        if (!Constants.ROLE_STUDENT.equals(role) && !Constants.ROLE_TEACHER.equals(role)) {
            throw new IllegalArgumentException("Rôle invalide.");
        }

        databaseHelper.insertUser(cleanName, cleanEmail, password, cleanInstId, role, false);
    }

    @Override
    public User getCurrentUser() {
        String userId = sessionManager.getSessionUserId();
        if (userId == null) {
            return null;
        }
        User user = databaseHelper.getUserById(userId);
        if (user == null) {
            sessionManager.clearSession();
            return null;
        }
        return user;
    }

    @Override
    public void logout() {
        sessionManager.clearSession();
    }

    @Override
    public List<User> getUnverifiedUsers() {
        requireAdmin();
        return databaseHelper.getUnverifiedUsers();
    }

    @Override
    public void verifyUser(String userId) {
        requireAdmin();
        databaseHelper.verifyUser(userId);
    }

    public List<User> getTechnicians() {
        requireAdmin();
        return databaseHelper.getUsersByRole(Constants.ROLE_TECHNICIAN);
    }

    private void requireAdmin() {
        User currentUser = getCurrentUser();
        if (currentUser == null || !Constants.ROLE_ADMIN.equals(currentUser.role)) {
            throw new SecurityException("Accès réservé à l'administrateur.");
        }
    }

    private static boolean isValidInstitutionalEmail(String cleanEmail) {
        return cleanEmail.length() > INSTITUTIONAL_DOMAIN.length()
                && cleanEmail.endsWith(INSTITUTIONAL_DOMAIN)
                && !cleanEmail.contains(" ");
    }
}
