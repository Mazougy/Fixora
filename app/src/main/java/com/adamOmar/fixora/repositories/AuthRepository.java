package com.adamOmar.fixora.repositories;

import android.content.Context;

import com.adamOmar.fixora.R;
import com.adamOmar.fixora.database.DatabaseHelper;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.Constants;
import com.adamOmar.fixora.utils.SessionManager;
import com.adamOmar.fixora.utils.UserFacingException;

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
            throw UserFacingException.argument(R.string.ui_register_name_error);
        }

        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!isValidInstitutionalEmail(cleanEmail)) {
            throw UserFacingException.argument(R.string.ui_email_domain_error);
        }

        if (password == null || password.length() < 6) {
            throw UserFacingException.argument(R.string.ui_register_password_error);
        }

        String cleanInstId = institutionalId == null ? "" : institutionalId.trim();
        if (!cleanInstId.matches("\\d{8}")) {
            throw UserFacingException.argument(R.string.ui_register_id_error);
        }

        if (!Constants.ROLE_STUDENT.equals(role) && !Constants.ROLE_TEACHER.equals(role)) {
            throw UserFacingException.argument(R.string.ui_role_invalid);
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
    public List<User> getUsersForAdmin() {
        requireAdmin();
        return databaseHelper.getUsersForAdmin();
    }

    @Override
    public List<User> getTechniciansForAdmin() {
        requireAdmin();
        return databaseHelper.getUsersByRole(Constants.ROLE_TECHNICIAN);
    }

    @Override
    public User getPublicUser(String userId) {
        requireAuthenticatedUser();
        if (userId == null || userId.trim().isEmpty()) return null;
        User user = databaseHelper.getUserById(userId);
        if (user == null || Constants.ROLE_ADMIN.equals(user.role)) return null;
        return user;
    }

    @Override
    public void updateProfile(String userId, String fullName, String email) {
        User currentUser = requireAuthenticatedUser();
        if (!currentUser.id.equals(userId)) {
            throw UserFacingException.security(R.string.ui_profile_self_only);
        }
        String cleanName = fullName == null ? "" : fullName.trim();
        if (cleanName.isEmpty() || !cleanName.contains(" ") || cleanName.length() < 10) {
            throw UserFacingException.argument(R.string.ui_register_name_error);
        }
        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (!isValidInstitutionalEmail(cleanEmail)) {
            throw UserFacingException.argument(R.string.ui_email_domain_error);
        }
        databaseHelper.updateUserProfile(currentUser.id, cleanName, cleanEmail);
    }

    @Override
    public void verifyUser(String userId) {
        requireAdmin();
        databaseHelper.verifyUser(userId);
    }

    @Override
    public void rejectUser(String userId) {
        requireAdmin();
        databaseHelper.rejectUser(userId);
    }

    @Override
    public void promoteToTechnician(String userId) {
        requireAdmin();
        databaseHelper.promoteToTechnician(userId);
    }

    @Override
    public void updateUserRole(String userId, String role) {
        User admin = requireAdmin();
        if (admin.id.equals(userId)) {
            throw UserFacingException.security(R.string.ui_admin_self_role_forbidden);
        }
        databaseHelper.updateUserRole(userId, role);
    }

    @Override
    public void deleteUser(String userId) {
        User admin = requireAdmin();
        if (admin.id.equals(userId)) {
            throw UserFacingException.security(R.string.ui_admin_self_delete_forbidden);
        }
        databaseHelper.deleteUser(userId);
    }

    private User requireAuthenticatedUser() {
        User currentUser = getCurrentUser();
        if (currentUser == null) {
            throw UserFacingException.security(R.string.ui_session_expired);
        }
        return currentUser;
    }

    private User requireAdmin() {
        User currentUser = getCurrentUser();
        if (currentUser == null || !Constants.ROLE_ADMIN.equals(currentUser.role)) {
            throw UserFacingException.security(R.string.ui_admin_only);
        }
        return currentUser;
    }

    private static boolean isValidInstitutionalEmail(String cleanEmail) {
        return cleanEmail.length() > INSTITUTIONAL_DOMAIN.length()
                && cleanEmail.endsWith(INSTITUTIONAL_DOMAIN)
                && !cleanEmail.contains(" ");
    }
}
