package com.adamOmar.fixora.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Handler;
import android.os.Looper;

import com.adamOmar.fixora.R;
import com.adamOmar.fixora.models.Comment;
import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.Constants;
import com.adamOmar.fixora.utils.PasswordUtils;
import com.adamOmar.fixora.utils.UserFacingException;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Base SQLite locale fixora.db (v7) conforme au contrat SQLite de Fixora.
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    public static final String DATABASE_NAME = "fixora.db";
    public static final int DATABASE_VERSION = 7;

    public static final String TABLE_USERS = "users";
    public static final String TABLE_REPORTS = "reports";
    public static final String TABLE_COMMENTS = "comments";
    public static final String TABLE_VOTES = "votes";

    private static final String[] USER_COLUMNS = {
            "id", "fullName", "email", "role", "institutionalId", "verified", "verificationStatus"
    };
    private static final String[] AUTHENTICATION_USER_COLUMNS = {
            "id", "fullName", "email", "passwordHash", "passwordSalt", "role",
            "institutionalId", "verified", "verificationStatus"
    };
    private static final String ADMIN_PASSWORD_HASH =
            "pbkdf2-sha256$150000$9qfCko29x/6c15UpinNeaDyZysaDEia7ugjSd5i7/CI=";
    private static final String ADMIN_PASSWORD_SALT = "flM2GnwcEmRaoQTqAjj2vg==";
    private static final String TECHNICIAN_1_PASSWORD_HASH =
            "pbkdf2-sha256$150000$58LmvrCLLk0+4Jnk5Jt4r0gEWU1lBkeezixfIoI9fKE=";
    private static final String TECHNICIAN_1_PASSWORD_SALT = "wMhxwgrIzgPlah146O80pQ==";
    private static final String TECHNICIAN_2_PASSWORD_HASH =
            "pbkdf2-sha256$150000$6f9hUbBQyaHeqZ3DYNgK0oWu88puhpmNeHBb81mVBo0=";
    private static final String TECHNICIAN_2_PASSWORD_SALT = "0tDn4NlxiTN++0Qj/6T1Ow==";
    private static final String STUDENT_PASSWORD_HASH =
            "pbkdf2-sha256$150000$4cBkWIFNCcYn4HIfXV+8Y0GCV/B9qO9BWb43PbwqmdE=";
    private static final String STUDENT_PASSWORD_SALT = "GxdjrtOKJx+SVmS2nJNxUw==";
    private static final String TEACHER_PASSWORD_HASH =
            "pbkdf2-sha256$150000$cT9J6xs/XB3wlWcCqxCBNDbDfzDpTiMzWzSDJqm8iJk=";
    private static final String TEACHER_PASSWORD_SALT = "qjjgm/B5lvulc1V7gZytcA==";

    public interface DataChangeListener {
        void onDataChanged(String entity);
    }

    private final CopyOnWriteArrayList<DataChangeListener> listeners = new CopyOnWriteArrayList<>();
    private final Handler mainHandler = createMainHandler();

    private static Handler createMainHandler() {
        try {
            Looper looper = Looper.getMainLooper();
            return looper != null ? new Handler(looper) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public DatabaseHelper(Context context) {
        this(context.getApplicationContext(), DATABASE_NAME);
    }

    public DatabaseHelper(Context context, String databaseName) {
        super(context, databaseName, null, DATABASE_VERSION);
    }

    public void registerDataChangeListener(DataChangeListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public void unregisterDataChangeListener(DataChangeListener listener) {
        if (listener != null) {
            listeners.remove(listener);
        }
    }

    public void notifyDataChanged(String entity) {
        if (listeners.isEmpty()) return;
        Runnable dispatch = () -> {
            for (DataChangeListener listener : listeners) {
                listener.onDataChanged(entity);
            }
        };
        if (mainHandler != null && Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post(dispatch);
        } else {
            dispatch.run();
        }
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE users ("
                + "id TEXT NOT NULL PRIMARY KEY CHECK (length(trim(id)) > 0), "
                + "fullName TEXT NOT NULL CHECK (length(trim(fullName)) > 0), "
                + "email TEXT NOT NULL COLLATE NOCASE UNIQUE "
                + "CHECK (length(email) > length('@fsm.u-monastir.tn') AND email LIKE '%@fsm.u-monastir.tn'), "
                + "passwordHash TEXT NOT NULL CHECK (length(passwordHash) > 0), "
                + "passwordSalt TEXT NOT NULL CHECK (length(passwordSalt) > 0), "
                + "role TEXT NOT NULL CHECK (role IN ('student', 'teacher', 'admin', 'technician')), "
                + "institutionalId TEXT CHECK ("
                + "institutionalId IS NULL OR ("
                + "length(institutionalId) = 8 AND institutionalId NOT GLOB '*[^0-9]*'"
                + ")), "
                + "verified INTEGER NOT NULL DEFAULT 0 CHECK (verified IN (0, 1)), "
                + "verificationStatus TEXT NOT NULL DEFAULT 'PENDING' "
                + "CHECK (verificationStatus IN ('PENDING', 'VERIFIED', 'REJECTED')), "
                + "CHECK (role NOT IN ('student', 'teacher') OR institutionalId IS NOT NULL)"
                + ")");

        db.execSQL("CREATE TABLE reports ("
                + "id TEXT NOT NULL PRIMARY KEY CHECK (length(trim(id)) > 0), "
                + "title TEXT NOT NULL CHECK (length(trim(title)) > 0), "
                + "description TEXT NOT NULL CHECK (length(trim(description)) > 0), "
                + "location TEXT NOT NULL CHECK (length(trim(location)) > 0), "
                + "observedAt TEXT NOT NULL CHECK (length(trim(observedAt)) > 0), "
                + "photoUrl TEXT NOT NULL DEFAULT '', "
                + "authorId TEXT NOT NULL REFERENCES users(id) ON DELETE RESTRICT, "
                + "authorName TEXT NOT NULL, "
                + "authorRole TEXT NOT NULL CHECK (authorRole IN ('student', 'teacher')), "
                + "status TEXT NOT NULL CHECK (status IN ("
                + "'PENDING_VALIDATION', 'SUBMITTED_TO_ADMIN', 'IN_PROGRESS', "
                + "'TO_CONFIRM', 'RESOLVED', 'REJECTED')), "
                + "technicianId TEXT REFERENCES users(id) ON DELETE RESTRICT, "
                + "positiveVotes INTEGER NOT NULL DEFAULT 0 CHECK (positiveVotes >= 0), "
                + "negativeVotes INTEGER NOT NULL DEFAULT 0 CHECK (negativeVotes >= 0), "
                + "createdAt INTEGER NOT NULL CHECK (createdAt > 0), "
                + "CHECK ("
                + "(status IN ('IN_PROGRESS', 'TO_CONFIRM', 'RESOLVED') AND technicianId IS NOT NULL) "
                + "OR "
                + "(status IN ('PENDING_VALIDATION', 'SUBMITTED_TO_ADMIN', 'REJECTED') AND technicianId IS NULL)"
                + ")"
                + ")");

        db.execSQL("CREATE TABLE comments ("
                + "id TEXT NOT NULL PRIMARY KEY CHECK (length(trim(id)) > 0), "
                + "reportId TEXT NOT NULL REFERENCES reports(id) ON DELETE CASCADE, "
                + "authorId TEXT NOT NULL REFERENCES users(id) ON DELETE RESTRICT, "
                + "authorName TEXT NOT NULL, "
                + "text TEXT NOT NULL CHECK (length(trim(text)) > 0), "
                + "createdAt INTEGER NOT NULL CHECK (createdAt > 0)"
                + ")");

        createVotesTable(db);

        db.execSQL("CREATE INDEX reports_by_creation ON reports (createdAt DESC)");
        db.execSQL("CREATE INDEX reports_by_author ON reports (authorId, createdAt DESC)");
        db.execSQL("CREATE INDEX reports_by_technician ON reports (technicianId, createdAt DESC)");
        db.execSQL("CREATE INDEX reports_by_status ON reports (status, createdAt DESC)");
        db.execSQL("CREATE INDEX comments_by_report ON comments (reportId, createdAt)");

        seedDefaultUsers(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE users ADD COLUMN verificationStatus TEXT NOT NULL "
                    + "DEFAULT 'PENDING' CHECK (verificationStatus IN ('PENDING', 'VERIFIED', 'REJECTED'))");
            db.execSQL("UPDATE users SET verificationStatus = CASE "
                    + "WHEN verified = 1 THEN 'VERIFIED' ELSE 'PENDING' END");
        }
        if (oldVersion < 4 && tableExists(db, TABLE_REPORTS) && tableExists(db, TABLE_VOTES)) {
            db.execSQL("DELETE FROM votes WHERE voterId = ("
                    + "SELECT authorId FROM reports WHERE reports.id = votes.reportId"
                    + ")");
            db.execSQL("UPDATE reports SET "
                    + "positiveVotes = (SELECT COUNT(*) FROM votes "
                    + "WHERE votes.reportId = reports.id AND votes.value = 1), "
                    + "negativeVotes = (SELECT COUNT(*) FROM votes "
                    + "WHERE votes.reportId = reports.id AND votes.value = -1)");
            db.execSQL("UPDATE reports SET status = 'PENDING_VALIDATION' "
                    + "WHERE status = 'SUBMITTED_TO_ADMIN' AND authorRole = 'student' "
                    + "AND positiveVotes < 3");
        }
        if (oldVersion < 5 && tableExists(db, TABLE_REPORTS) && tableExists(db, TABLE_VOTES)) {
            db.execSQL("DELETE FROM votes WHERE value = -1");
            db.execSQL("UPDATE reports SET "
                    + "positiveVotes = (SELECT COUNT(*) FROM votes "
                    + "WHERE votes.reportId = reports.id AND votes.value = 1), "
                    + "negativeVotes = 0");
            db.execSQL("UPDATE reports SET status = 'PENDING_VALIDATION' "
                    + "WHERE status = 'SUBMITTED_TO_ADMIN' AND authorRole = 'student' "
                    + "AND positiveVotes < 3");
        }
        if (oldVersion < 6 && tableExists(db, TABLE_REPORTS) && tableExists(db, TABLE_VOTES)) {
            db.execSQL("DELETE FROM votes WHERE voterId = ("
                    + "SELECT authorId FROM reports WHERE reports.id = votes.reportId"
                    + ")");
            db.execSQL("UPDATE reports SET "
                    + "positiveVotes = (SELECT COUNT(*) FROM votes "
                    + "WHERE votes.reportId = reports.id AND votes.value = 1), "
                    + "negativeVotes = 0");
            db.execSQL("UPDATE reports SET status = 'PENDING_VALIDATION' "
                    + "WHERE status = 'SUBMITTED_TO_ADMIN' AND authorRole = 'student' "
                    + "AND positiveVotes < 3");
        }
        if (oldVersion < 6 && tableExists(db, TABLE_USERS)) {
            refreshSeedPassword(db, "admin_1", ADMIN_PASSWORD_HASH, ADMIN_PASSWORD_SALT);
            refreshSeedPassword(db, "tech_1", TECHNICIAN_1_PASSWORD_HASH, TECHNICIAN_1_PASSWORD_SALT);
            refreshSeedPassword(db, "tech_2", TECHNICIAN_2_PASSWORD_HASH, TECHNICIAN_2_PASSWORD_SALT);
            refreshSeedPassword(db, "student_1", STUDENT_PASSWORD_HASH, STUDENT_PASSWORD_SALT);
            refreshSeedPassword(db, "teacher_1", TEACHER_PASSWORD_HASH, TEACHER_PASSWORD_SALT);
        }
        if (oldVersion < 7 && tableExists(db, TABLE_REPORTS) && tableExists(db, TABLE_VOTES)) {
            db.execSQL("INSERT OR REPLACE INTO votes (reportId, voterId, voterRole, value) "
                    + "SELECT id, authorId, authorRole, 1 FROM reports");
            db.execSQL("UPDATE reports SET "
                    + "positiveVotes = (SELECT COUNT(*) FROM votes "
                    + "WHERE votes.reportId = reports.id AND votes.value = 1), "
                    + "negativeVotes = 0");
            db.execSQL("UPDATE reports SET status = 'SUBMITTED_TO_ADMIN' "
                    + "WHERE status = 'PENDING_VALIDATION' AND positiveVotes >= 3");
        }
    }

    private static boolean tableExists(SQLiteDatabase db, String tableName) {
        return DatabaseUtils.longForQuery(db,
                "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = ?",
                new String[]{tableName}) > 0;
    }

    private void createVotesTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE votes ("
                + "reportId TEXT NOT NULL REFERENCES reports(id) ON DELETE CASCADE, "
                + "voterId TEXT NOT NULL REFERENCES users(id) ON DELETE RESTRICT, "
                + "voterRole TEXT NOT NULL CHECK (voterRole IN ('student', 'teacher')), "
                + "value INTEGER NOT NULL CHECK (value IN (-1, 1)), "
                + "PRIMARY KEY (reportId, voterId)"
                + ")");
    }

    private void seedDefaultUsers(SQLiteDatabase db) {
        db.beginTransaction();
        try {
            insertSeedUser(db, "admin_1", "Administrateur FSM", "admin@fsm.u-monastir.tn",
                    ADMIN_PASSWORD_HASH, ADMIN_PASSWORD_SALT,
                    Constants.ROLE_ADMIN, null, true);
            insertSeedUser(db, "tech_1", "Karim Technicien", "technicien1@fsm.u-monastir.tn",
                    TECHNICIAN_1_PASSWORD_HASH, TECHNICIAN_1_PASSWORD_SALT,
                    Constants.ROLE_TECHNICIAN, null, true);
            insertSeedUser(db, "tech_2", "Sami Maintenance", "technicien2@fsm.u-monastir.tn",
                    TECHNICIAN_2_PASSWORD_HASH, TECHNICIAN_2_PASSWORD_SALT,
                    Constants.ROLE_TECHNICIAN, null, true);
            insertSeedUser(db, "student_1", "Adam Etudiant", "etudiant@fsm.u-monastir.tn",
                    STUDENT_PASSWORD_HASH, STUDENT_PASSWORD_SALT,
                    Constants.ROLE_STUDENT, "12345678", true);
            insertSeedUser(db, "teacher_1", "Omar Enseignant", "enseignant@fsm.u-monastir.tn",
                    TEACHER_PASSWORD_HASH, TEACHER_PASSWORD_SALT,
                    Constants.ROLE_TEACHER, "87654321", true);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private void insertSeedUser(SQLiteDatabase db, String id, String fullName, String email,
                                String passwordHash, String passwordSalt, String role,
                                String institutionalId, boolean verified) {
        ContentValues values = new ContentValues();
        values.put("id", id);
        values.put("fullName", fullName);
        values.put("email", email.toLowerCase(Locale.ROOT));
        values.put("passwordHash", passwordHash);
        values.put("passwordSalt", passwordSalt);
        values.put("role", role);
        if (institutionalId == null) {
            values.putNull("institutionalId");
        } else {
            values.put("institutionalId", institutionalId);
        }
        values.put("verified", verified ? 1 : 0);
        values.put("verificationStatus", verified
                ? Constants.VERIFICATION_VERIFIED : Constants.VERIFICATION_PENDING);
        db.insertWithOnConflict(TABLE_USERS, null, values, SQLiteDatabase.CONFLICT_IGNORE);
    }

    private void refreshSeedPassword(SQLiteDatabase db, String userId,
                                     String passwordHash, String passwordSalt) {
        ContentValues values = new ContentValues();
        values.put("passwordHash", passwordHash);
        values.put("passwordSalt", passwordSalt);
        db.update(TABLE_USERS, values, "id = ?", new String[]{userId});
    }

    // ==================== UTILISATEURS ====================

    public User authenticateUser(String email, String password) {
        if (email == null || password == null) return null;
        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
        SQLiteDatabase db = getWritableDatabase();
        User authenticatedUser = null;
        boolean needsPasswordUpgrade = false;
        try (Cursor cursor = db.query(
                TABLE_USERS,
                AUTHENTICATION_USER_COLUMNS,
                "email = ? COLLATE NOCASE",
                new String[]{cleanEmail},
                null, null, null)) {
            if (!cursor.moveToFirst()) {
                return null;
            }
            String storedHash = cursor.getString(cursor.getColumnIndexOrThrow("passwordHash"));
            String storedSalt = cursor.getString(cursor.getColumnIndexOrThrow("passwordSalt"));
            if (!PasswordUtils.verifyPassword(password, storedHash, storedSalt)) {
                return null;
            }
            authenticatedUser = mapUser(cursor);
            needsPasswordUpgrade = PasswordUtils.isLegacyHash(storedHash);
        }
        if (needsPasswordUpgrade && authenticatedUser != null) {
            PasswordUtils.HashedPassword upgraded = PasswordUtils.hashPassword(password);
            ContentValues values = new ContentValues();
            values.put("passwordHash", upgraded.hashBase64);
            values.put("passwordSalt", upgraded.saltBase64);
            db.update(TABLE_USERS, values, "id = ?", new String[]{authenticatedUser.id});
        }
        return authenticatedUser;
    }

    public User insertUser(String fullName, String email, String password,
                           String institutionalId, String role, boolean verified) {
        String cleanEmail = email.trim().toLowerCase(Locale.ROOT);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (getUserByEmailInternal(db, cleanEmail) != null) {
                throw UserFacingException.state(R.string.ui_email_already_registered);
            }
            PasswordUtils.HashedPassword hashed = PasswordUtils.hashPassword(password);
            String userId = UUID.randomUUID().toString();

            ContentValues values = new ContentValues();
            values.put("id", userId);
            values.put("fullName", fullName.trim());
            values.put("email", cleanEmail);
            values.put("passwordHash", hashed.hashBase64);
            values.put("passwordSalt", hashed.saltBase64);
            values.put("role", role);
            if (institutionalId == null || institutionalId.trim().isEmpty()) {
                values.putNull("institutionalId");
            } else {
                values.put("institutionalId", institutionalId.trim());
            }
            values.put("verified", verified ? 1 : 0);
            values.put("verificationStatus", verified
                    ? Constants.VERIFICATION_VERIFIED : Constants.VERIFICATION_PENDING);

            db.insertOrThrow(TABLE_USERS, null, values);
            db.setTransactionSuccessful();
            notifyDataChanged(Constants.USERS);
            return new User(userId, fullName.trim(), cleanEmail, role,
                    institutionalId == null ? null : institutionalId.trim(), verified,
                    verified ? Constants.VERIFICATION_VERIFIED : Constants.VERIFICATION_PENDING);
        } finally {
            db.endTransaction();
        }
    }

    public User getUserById(String userId) {
        if (userId == null || userId.trim().isEmpty()) return null;
        SQLiteDatabase db = getReadableDatabase();
        try (Cursor cursor = db.query(
                TABLE_USERS,
                USER_COLUMNS,
                "id = ?",
                new String[]{userId.trim()},
                null, null, null)) {
            return cursor.moveToFirst() ? mapUser(cursor) : null;
        }
    }

    private User getUserByEmailInternal(SQLiteDatabase db, String cleanEmail) {
        try (Cursor cursor = db.query(
                TABLE_USERS,
                USER_COLUMNS,
                "email = ? COLLATE NOCASE",
                new String[]{cleanEmail},
                null, null, null)) {
            return cursor.moveToFirst() ? mapUser(cursor) : null;
        }
    }

    public List<User> getUnverifiedUsers() {
        SQLiteDatabase db = getReadableDatabase();
        List<User> users = new ArrayList<>();
        try (Cursor cursor = db.query(
                TABLE_USERS,
                USER_COLUMNS,
                "verificationStatus = ? AND role IN (?, ?)",
                new String[]{Constants.VERIFICATION_PENDING, Constants.ROLE_STUDENT, Constants.ROLE_TEACHER},
                null, null, "fullName COLLATE NOCASE ASC")) {
            while (cursor.moveToNext()) {
                users.add(mapUser(cursor));
            }
        }
        return users;
    }

    public List<User> getUsersByRole(String role) {
        SQLiteDatabase db = getReadableDatabase();
        List<User> users = new ArrayList<>();
        try (Cursor cursor = db.query(
                TABLE_USERS,
                USER_COLUMNS,
                "role = ?",
                new String[]{role},
                null, null, "fullName COLLATE NOCASE ASC")) {
            while (cursor.moveToNext()) {
                users.add(mapUser(cursor));
            }
        }
        return users;
    }

    public List<User> getUsersForAdmin() {
        SQLiteDatabase db = getReadableDatabase();
        List<User> users = new ArrayList<>();
        try (Cursor cursor = db.query(
                TABLE_USERS,
                USER_COLUMNS,
                null,
                null,
                null, null,
                "CASE verificationStatus WHEN 'PENDING' THEN 0 "
                        + "WHEN 'VERIFIED' THEN 1 WHEN 'REJECTED' THEN 2 ELSE 3 END, "
                        + "fullName COLLATE NOCASE ASC")) {
            while (cursor.moveToNext()) {
                users.add(mapUser(cursor));
            }
        }
        return users;
    }

    public User updateUserProfile(String userId, String fullName, String email) {
        if (userId == null || userId.trim().isEmpty()) {
            throw UserFacingException.argument(R.string.ui_user_id_invalid);
        }
        String cleanName = fullName == null ? "" : fullName.trim();
        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            User existing = getUserById(userId.trim());
            if (existing == null) {
                throw UserFacingException.state(R.string.ui_profile_not_found);
            }
            User sameEmail = getUserByEmailInternal(db, cleanEmail);
            if (sameEmail != null && !sameEmail.id.equals(existing.id)) {
                throw UserFacingException.state(R.string.ui_email_already_registered);
            }

            ContentValues values = new ContentValues();
            values.put("fullName", cleanName);
            values.put("email", cleanEmail);
            db.update(TABLE_USERS, values, "id = ?", new String[]{existing.id});

            ContentValues reportValues = new ContentValues();
            reportValues.put("authorName", cleanName);
            db.update(TABLE_REPORTS, reportValues, "authorId = ?", new String[]{existing.id});
            ContentValues commentValues = new ContentValues();
            commentValues.put("authorName", cleanName);
            db.update(TABLE_COMMENTS, commentValues, "authorId = ?", new String[]{existing.id});

            db.setTransactionSuccessful();
            notifyDataChanged(Constants.USERS);
            notifyDataChanged(Constants.REPORTS);
            notifyDataChanged(Constants.COMMENTS);
            return new User(existing.id, cleanName, cleanEmail, existing.role,
                    existing.institutionalId, existing.verified, existing.verificationStatus);
        } finally {
            db.endTransaction();
        }
    }

    public void verifyUser(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            throw UserFacingException.argument(R.string.ui_user_id_invalid);
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            User target = getUserById(userId);
            if (target == null || (!Constants.ROLE_STUDENT.equals(target.role)
                    && !Constants.ROLE_TEACHER.equals(target.role))) {
                throw UserFacingException.argument(R.string.ui_user_profile_type_not_found);
            }
            ContentValues values = new ContentValues();
            values.put("verified", 1);
            values.put("verificationStatus", Constants.VERIFICATION_VERIFIED);
            db.update(TABLE_USERS, values, "id = ?", new String[]{userId.trim()});
            db.setTransactionSuccessful();
            notifyDataChanged(Constants.USERS);
        } finally {
            db.endTransaction();
        }
    }

    public void rejectUser(String userId) {
        updateVerificationStatus(userId, Constants.VERIFICATION_REJECTED);
    }

    public void promoteToTechnician(String userId) {
        updateUserRole(userId, Constants.ROLE_TECHNICIAN);
    }

    public void updateUserRole(String userId, String role) {
        if (userId == null || userId.trim().isEmpty()) {
            throw UserFacingException.argument(R.string.ui_user_id_invalid);
        }
        if (!isSupportedRole(role)) {
            throw UserFacingException.argument(R.string.ui_role_invalid);
        }

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            User target = getUserById(userId.trim());
            if (target == null) {
                throw UserFacingException.argument(R.string.ui_user_id_invalid);
            }
            if (role.equals(target.role)) {
                db.setTransactionSuccessful();
                return;
            }
            if ((Constants.ROLE_TECHNICIAN.equals(role) || Constants.ROLE_ADMIN.equals(role))
                    && (!target.verified
                    || !Constants.VERIFICATION_VERIFIED.equals(target.verificationStatus))) {
                throw UserFacingException.state(R.string.ui_role_change_unverified);
            }
            if ((Constants.ROLE_STUDENT.equals(role) || Constants.ROLE_TEACHER.equals(role))
                    && (target.institutionalId == null || target.institutionalId.trim().isEmpty())) {
                throw UserFacingException.state(R.string.ui_role_requires_institutional_id);
            }
            if (Constants.ROLE_ADMIN.equals(target.role)
                    && !Constants.ROLE_ADMIN.equals(role)
                    && countUsersWithRole(db, Constants.ROLE_ADMIN) <= 1) {
                throw UserFacingException.state(R.string.ui_last_admin_required);
            }

            ContentValues values = new ContentValues();
            values.put("role", role);
            db.update(TABLE_USERS, values, "id = ?", new String[]{target.id});
            db.setTransactionSuccessful();
            notifyDataChanged(Constants.USERS);
        } finally {
            db.endTransaction();
        }
    }

    public void deleteUser(String userId) {
        if (userId == null || userId.trim().isEmpty()) {
            throw UserFacingException.argument(R.string.ui_user_id_invalid);
        }

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            User target = getUserById(userId.trim());
            if (target == null) {
                throw UserFacingException.argument(R.string.ui_user_id_invalid);
            }
            if (Constants.ROLE_ADMIN.equals(target.role)
                    && countUsersWithRole(db, Constants.ROLE_ADMIN) <= 1) {
                throw UserFacingException.state(R.string.ui_last_admin_required);
            }
            if (hasUserReferences(db, target.id)) {
                throw UserFacingException.state(R.string.ui_user_delete_has_activity);
            }

            db.delete(TABLE_USERS, "id = ?", new String[]{target.id});
            db.setTransactionSuccessful();
            notifyDataChanged(Constants.USERS);
        } finally {
            db.endTransaction();
        }
    }

    private static boolean isSupportedRole(String role) {
        return Constants.ROLE_STUDENT.equals(role)
                || Constants.ROLE_TEACHER.equals(role)
                || Constants.ROLE_TECHNICIAN.equals(role)
                || Constants.ROLE_ADMIN.equals(role);
    }

    private static long countUsersWithRole(SQLiteDatabase db, String role) {
        return DatabaseUtils.longForQuery(
                db, "SELECT COUNT(*) FROM " + TABLE_USERS + " WHERE role = ?", new String[]{role});
    }

    private static boolean hasUserReferences(SQLiteDatabase db, String userId) {
        long references = DatabaseUtils.longForQuery(db,
                "SELECT "
                        + "(SELECT COUNT(*) FROM " + TABLE_REPORTS
                        + " WHERE authorId = ? OR technicianId = ?) + "
                        + "(SELECT COUNT(*) FROM " + TABLE_COMMENTS + " WHERE authorId = ?) + "
                        + "(SELECT COUNT(*) FROM " + TABLE_VOTES + " WHERE voterId = ?)",
                new String[]{userId, userId, userId, userId});
        return references > 0;
    }

    private void updateVerificationStatus(String userId, String status) {
        if (userId == null || userId.trim().isEmpty()) {
            throw UserFacingException.argument(R.string.ui_user_id_invalid);
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            User target = getUserById(userId.trim());
            if (target == null || (!Constants.ROLE_STUDENT.equals(target.role)
                    && !Constants.ROLE_TEACHER.equals(target.role))) {
                throw UserFacingException.argument(R.string.ui_user_profile_type_not_found);
            }
            ContentValues values = new ContentValues();
            values.put("verified", Constants.VERIFICATION_VERIFIED.equals(status) ? 1 : 0);
            values.put("verificationStatus", status);
            db.update(TABLE_USERS, values, "id = ?", new String[]{target.id});
            db.setTransactionSuccessful();
            notifyDataChanged(Constants.USERS);
        } finally {
            db.endTransaction();
        }
    }

    // ==================== SIGNALEMENTS ====================

    public void createReportTransaction(Report report) {
        boolean isStudent = Constants.ROLE_STUDENT.equals(report.authorRole);
        report.id = UUID.randomUUID().toString();
        report.status = isStudent ? Constants.PENDING_VALIDATION : Constants.SUBMITTED_TO_ADMIN;
        report.positiveVotes = 1;
        report.negativeVotes = 0;
        report.technicianId = null;
        long now = System.currentTimeMillis();
        report.createdAt = new Date(now);

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues reportValues = new ContentValues();
            reportValues.put("id", report.id);
            reportValues.put("title", report.title.trim());
            reportValues.put("description", report.description.trim());
            reportValues.put("location", report.location.trim());
            reportValues.put("observedAt", report.observedAt.trim());
            reportValues.put("photoUrl", report.photoUrl != null ? report.photoUrl : "");
            reportValues.put("authorId", report.authorId);
            reportValues.put("authorName", report.authorName);
            reportValues.put("authorRole", report.authorRole);
            reportValues.put("status", report.status);
            reportValues.putNull("technicianId");
            reportValues.put("positiveVotes", report.positiveVotes);
            reportValues.put("negativeVotes", 0);
            reportValues.put("createdAt", now);

            db.insertOrThrow(TABLE_REPORTS, null, reportValues);

            ContentValues initialVote = new ContentValues();
            initialVote.put("reportId", report.id);
            initialVote.put("voterId", report.authorId);
            initialVote.put("voterRole", report.authorRole);
            initialVote.put("value", 1);
            db.insertOrThrow(TABLE_VOTES, null, initialVote);

            db.setTransactionSuccessful();
            notifyDataChanged(Constants.REPORTS);
        } finally {
            db.endTransaction();
        }
    }

    public List<Report> getReports() {
        return queryReports(null, null, "createdAt DESC");
    }

    public List<Report> getReportsByAuthor(String authorId) {
        if (authorId == null) return new ArrayList<>();
        return queryReports("authorId = ?", new String[]{authorId}, "createdAt DESC");
    }

    public List<Report> getReportsForAdmin() {
        return queryReports(
                "status IN (?, ?)",
                new String[]{Constants.SUBMITTED_TO_ADMIN, Constants.TO_CONFIRM},
                "createdAt DESC"
        );
    }

    public List<Report> getAllReportsForAdmin() {
        return queryReports(null, null,
                "CASE status WHEN 'TO_CONFIRM' THEN 0 WHEN 'SUBMITTED_TO_ADMIN' THEN 1 "
                        + "WHEN 'IN_PROGRESS' THEN 2 WHEN 'PENDING_VALIDATION' THEN 3 "
                        + "WHEN 'RESOLVED' THEN 4 ELSE 5 END, createdAt DESC");
    }

    public List<Report> getReportsForTechnician(String technicianId) {
        if (technicianId == null) return new ArrayList<>();
        return queryReports("technicianId = ?", new String[]{technicianId}, "createdAt DESC");
    }

    public List<Report> getCompletedReportsForTechnician(String technicianId) {
        if (technicianId == null) return new ArrayList<>();
        return queryReports(
                "technicianId = ? AND status = ?",
                new String[]{technicianId, Constants.RESOLVED},
                "createdAt DESC");
    }

    public Report getReport(String reportId) {
        if (reportId == null || reportId.trim().isEmpty()) return null;
        List<Report> list = queryReports("id = ?", new String[]{reportId}, null);
        return list.isEmpty() ? null : list.get(0);
    }

    public void applyUserVoteState(List<Report> reports, String voterId) {
        for (Report report : reports) {
            report.currentUserVote = 0;
        }
        if (voterId == null || voterId.trim().isEmpty()) return;
        Map<String, Integer> votes = new HashMap<>();
        try (Cursor cursor = getReadableDatabase().query(
                TABLE_VOTES,
                new String[]{"reportId", "value"},
                "voterId = ?",
                new String[]{voterId},
                null, null, null)) {
            while (cursor.moveToNext()) {
                votes.put(
                        cursor.getString(cursor.getColumnIndexOrThrow("reportId")),
                        cursor.getInt(cursor.getColumnIndexOrThrow("value")));
            }
        }
        for (Report report : reports) {
            report.currentUserVote = votes.getOrDefault(report.id, 0);
        }
    }

    public void voteTransaction(String reportId, String voterId, String voterRole, int value) {
        if (value != 1 && value != 0) {
            throw UserFacingException.argument(R.string.ui_vote_invalid);
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Integer previousVote = null;
            try (Cursor voteCursor = db.query(
                    TABLE_VOTES,
                    new String[]{"value"},
                    "reportId = ? AND voterId = ?",
                    new String[]{reportId, voterId},
                    null, null, null)) {
                if (voteCursor.moveToFirst()) {
                    previousVote = voteCursor.getInt(voteCursor.getColumnIndexOrThrow("value"));
                }
            }

            String currentStatus;
            String reportAuthorId;
            String reportAuthorRole;
            try (Cursor reportCursor = db.query(
                    TABLE_REPORTS,
                    new String[]{"status", "authorId", "authorRole"},
                    "id = ?",
                    new String[]{reportId},
                    null, null, null)) {
                if (!reportCursor.moveToFirst()) {
                    throw UserFacingException.state(R.string.ui_report_not_found);
                }
                currentStatus = reportCursor.getString(reportCursor.getColumnIndexOrThrow("status"));
                reportAuthorId = reportCursor.getString(reportCursor.getColumnIndexOrThrow("authorId"));
                reportAuthorRole = reportCursor.getString(reportCursor.getColumnIndexOrThrow("authorRole"));
            }
            if (voterId != null && voterId.equals(reportAuthorId)) {
                throw UserFacingException.security(R.string.ui_vote_own_report_forbidden);
            }

            if (previousVote == null && value == 0) {
                // Nothing to change.
            } else if (previousVote == null) {
                ContentValues voteValues = new ContentValues();
                voteValues.put("reportId", reportId);
                voteValues.put("voterId", voterId);
                voteValues.put("voterRole", voterRole);
                voteValues.put("value", value);
                db.insertOrThrow(TABLE_VOTES, null, voteValues);
            } else if (value == 0) {
                db.delete(TABLE_VOTES, "reportId = ? AND voterId = ?",
                        new String[]{reportId, voterId});
            } else if (previousVote != value) {
                ContentValues voteValues = new ContentValues();
                voteValues.put("value", value);
                db.update(TABLE_VOTES, voteValues,
                        "reportId = ? AND voterId = ?", new String[]{reportId, voterId});
            }

            int positiveVotes = (int) DatabaseUtils.longForQuery(db,
                    "SELECT COUNT(*) FROM " + TABLE_VOTES
                            + " WHERE reportId = ? AND value = 1",
                    new String[]{reportId});
            int negativeVotes = (int) DatabaseUtils.longForQuery(db,
                    "SELECT COUNT(*) FROM " + TABLE_VOTES
                            + " WHERE reportId = ? AND value = -1",
                    new String[]{reportId});

            ContentValues updates = new ContentValues();
            updates.put("positiveVotes", positiveVotes);
            updates.put("negativeVotes", negativeVotes);
            if (value == 1 && Constants.PENDING_VALIDATION.equals(currentStatus) && positiveVotes >= 3) {
                updates.put("status", Constants.SUBMITTED_TO_ADMIN);
            } else if (value == 0 && Constants.SUBMITTED_TO_ADMIN.equals(currentStatus)
                    && Constants.ROLE_STUDENT.equals(reportAuthorRole)
                    && positiveVotes < 3) {
                updates.put("status", Constants.PENDING_VALIDATION);
            }
            db.update(TABLE_REPORTS, updates, "id = ?", new String[]{reportId});

            db.setTransactionSuccessful();
            notifyDataChanged(Constants.REPORTS);
        } finally {
            db.endTransaction();
        }
    }

    public void assignTechnician(String reportId, String technicianId) {
        if (technicianId == null || technicianId.trim().isEmpty()) {
            throw UserFacingException.argument(R.string.ui_technician_invalid);
        }
        String cleanTechId = technicianId.trim();

        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            User tech = getUserById(cleanTechId);
            if (tech == null || !Constants.ROLE_TECHNICIAN.equals(tech.role)) {
                throw UserFacingException.argument(R.string.ui_technician_invalid);
            }
            Report report = getReport(reportId);
            if (report == null) {
                throw UserFacingException.state(R.string.ui_report_not_found);
            }
            if (!Constants.PENDING_VALIDATION.equals(report.status)
                    && !Constants.SUBMITTED_TO_ADMIN.equals(report.status)) {
                throw UserFacingException.state(R.string.ui_invalid_report_state);
            }
            ContentValues values = new ContentValues();
            values.put("technicianId", cleanTechId);
            values.put("status", Constants.IN_PROGRESS);
            db.update(TABLE_REPORTS, values, "id = ?", new String[]{reportId});

            db.setTransactionSuccessful();
            notifyDataChanged(Constants.REPORTS);
        } finally {
            db.endTransaction();
        }
    }

    public void rejectReport(String reportId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Report report = getReport(reportId);
            if (report == null) {
                throw UserFacingException.state(R.string.ui_report_not_found);
            }
            if (!Constants.SUBMITTED_TO_ADMIN.equals(report.status)) {
                throw UserFacingException.state(R.string.ui_invalid_report_state);
            }
            ContentValues values = new ContentValues();
            values.put("status", Constants.REJECTED);
            values.putNull("technicianId");
            db.update(TABLE_REPORTS, values, "id = ?", new String[]{reportId});

            db.setTransactionSuccessful();
            notifyDataChanged(Constants.REPORTS);
        } finally {
            db.endTransaction();
        }
    }

    public void technicianFinished(String reportId, String currentTechnicianId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Report report = getReport(reportId);
            if (report == null) {
                throw UserFacingException.state(R.string.ui_report_not_found);
            }
            if (!currentTechnicianId.equals(report.technicianId)) {
                throw UserFacingException.security(R.string.ui_technician_assignments_only);
            }
            if (!Constants.IN_PROGRESS.equals(report.status)) {
                throw UserFacingException.state(R.string.ui_invalid_report_state);
            }
            ContentValues values = new ContentValues();
            values.put("status", Constants.TO_CONFIRM);
            db.update(TABLE_REPORTS, values, "id = ?", new String[]{reportId});

            db.setTransactionSuccessful();
            notifyDataChanged(Constants.REPORTS);
        } finally {
            db.endTransaction();
        }
    }

    public void confirmResolution(String reportId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Report report = getReport(reportId);
            if (report == null) {
                throw UserFacingException.state(R.string.ui_report_not_found);
            }
            if (!Constants.TO_CONFIRM.equals(report.status)) {
                throw UserFacingException.state(R.string.ui_invalid_report_state);
            }
            ContentValues values = new ContentValues();
            values.put("status", Constants.RESOLVED);
            db.update(TABLE_REPORTS, values, "id = ?", new String[]{reportId});

            db.setTransactionSuccessful();
            notifyDataChanged(Constants.REPORTS);
        } finally {
            db.endTransaction();
        }
    }

    public void reopenResolution(String reportId) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Report report = getReport(reportId);
            if (report == null) {
                throw UserFacingException.state(R.string.ui_report_not_found);
            }
            if (!Constants.TO_CONFIRM.equals(report.status)) {
                throw UserFacingException.state(R.string.ui_invalid_report_state);
            }
            ContentValues values = new ContentValues();
            values.put("status", Constants.IN_PROGRESS);
            db.update(TABLE_REPORTS, values, "id = ?", new String[]{reportId});
            db.setTransactionSuccessful();
            notifyDataChanged(Constants.REPORTS);
        } finally {
            db.endTransaction();
        }
    }

    public void deleteReport(String reportId) {
        if (reportId == null || reportId.trim().isEmpty()) {
            throw UserFacingException.state(R.string.ui_report_not_found);
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            int deleted = db.delete(TABLE_REPORTS, "id = ?", new String[]{reportId.trim()});
            if (deleted == 0) {
                throw UserFacingException.state(R.string.ui_report_not_found);
            }
            db.setTransactionSuccessful();
            notifyDataChanged(Constants.REPORTS);
            notifyDataChanged(Constants.COMMENTS);
        } finally {
            db.endTransaction();
        }
    }

    // ==================== COMMENTAIRES ====================

    public void addComment(String reportId, String authorId, String authorName, String text) {
        if (text == null || text.trim().isEmpty()) {
            throw UserFacingException.argument(R.string.ui_comment_required);
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (getReport(reportId) == null) {
                throw UserFacingException.state(R.string.ui_report_not_found);
            }
            ContentValues values = new ContentValues();
            values.put("id", UUID.randomUUID().toString());
            values.put("reportId", reportId);
            values.put("authorId", authorId);
            values.put("authorName", authorName);
            values.put("text", text.trim());
            values.put("createdAt", System.currentTimeMillis());
            db.insertOrThrow(TABLE_COMMENTS, null, values);

            db.setTransactionSuccessful();
            notifyDataChanged(Constants.COMMENTS);
        } finally {
            db.endTransaction();
        }
    }

    public List<Comment> getComments(String reportId) {
        if (reportId == null) return new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        List<Comment> comments = new ArrayList<>();
        try (Cursor cursor = db.query(
                TABLE_COMMENTS,
                new String[]{"id", "reportId", "authorId", "authorName", "text", "createdAt"},
                "reportId = ?",
                new String[]{reportId},
                null, null, "createdAt ASC")) {
            while (cursor.moveToNext()) {
                comments.add(mapComment(cursor));
            }
        }
        return comments;
    }

    public void deleteComment(String commentId) {
        if (commentId == null || commentId.trim().isEmpty()) {
            throw UserFacingException.state(R.string.ui_comment_not_found);
        }
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            int deleted = db.delete(TABLE_COMMENTS, "id = ?", new String[]{commentId.trim()});
            if (deleted == 0) {
                throw UserFacingException.state(R.string.ui_comment_not_found);
            }
            db.setTransactionSuccessful();
            notifyDataChanged(Constants.COMMENTS);
        } finally {
            db.endTransaction();
        }
    }

    // ==================== MAPPINGS ====================

    private List<Report> queryReports(String selection, String[] selectionArgs, String orderBy) {
        SQLiteDatabase db = getReadableDatabase();
        List<Report> list = new ArrayList<>();
        try (Cursor cursor = db.query(
                TABLE_REPORTS,
                null,
                selection,
                selectionArgs,
                null, null, orderBy)) {
            while (cursor.moveToNext()) {
                list.add(mapReport(cursor));
            }
        }
        return list;
    }

    private User mapUser(Cursor cursor) {
        String id = cursor.getString(cursor.getColumnIndexOrThrow("id"));
        String fullName = cursor.getString(cursor.getColumnIndexOrThrow("fullName"));
        String email = cursor.getString(cursor.getColumnIndexOrThrow("email"));
        String role = cursor.getString(cursor.getColumnIndexOrThrow("role"));
        int instIdx = cursor.getColumnIndexOrThrow("institutionalId");
        String institutionalId = cursor.isNull(instIdx) ? null : cursor.getString(instIdx);
        boolean verified = cursor.getInt(cursor.getColumnIndexOrThrow("verified")) == 1;
        String verificationStatus = cursor.getString(cursor.getColumnIndexOrThrow("verificationStatus"));
        return new User(id, fullName, email, role, institutionalId, verified, verificationStatus);
    }

    private Report mapReport(Cursor cursor) {
        Report report = new Report();
        report.id = cursor.getString(cursor.getColumnIndexOrThrow("id"));
        report.title = cursor.getString(cursor.getColumnIndexOrThrow("title"));
        report.description = cursor.getString(cursor.getColumnIndexOrThrow("description"));
        report.location = cursor.getString(cursor.getColumnIndexOrThrow("location"));
        report.observedAt = cursor.getString(cursor.getColumnIndexOrThrow("observedAt"));
        report.photoUrl = cursor.getString(cursor.getColumnIndexOrThrow("photoUrl"));
        report.authorId = cursor.getString(cursor.getColumnIndexOrThrow("authorId"));
        report.authorName = cursor.getString(cursor.getColumnIndexOrThrow("authorName"));
        report.authorRole = cursor.getString(cursor.getColumnIndexOrThrow("authorRole"));
        report.status = cursor.getString(cursor.getColumnIndexOrThrow("status"));
        int techIdx = cursor.getColumnIndexOrThrow("technicianId");
        report.technicianId = cursor.isNull(techIdx) ? null : cursor.getString(techIdx);
        report.positiveVotes = cursor.getInt(cursor.getColumnIndexOrThrow("positiveVotes"));
        report.negativeVotes = cursor.getInt(cursor.getColumnIndexOrThrow("negativeVotes"));
        report.createdAt = new Date(cursor.getLong(cursor.getColumnIndexOrThrow("createdAt")));
        return report;
    }

    private Comment mapComment(Cursor cursor) {
        String id = cursor.getString(cursor.getColumnIndexOrThrow("id"));
        String reportId = cursor.getString(cursor.getColumnIndexOrThrow("reportId"));
        String authorId = cursor.getString(cursor.getColumnIndexOrThrow("authorId"));
        String authorName = cursor.getString(cursor.getColumnIndexOrThrow("authorName"));
        String text = cursor.getString(cursor.getColumnIndexOrThrow("text"));
        Date createdAt = new Date(cursor.getLong(cursor.getColumnIndexOrThrow("createdAt")));
        return new Comment(id, reportId, authorId, authorName, text, createdAt);
    }
}
