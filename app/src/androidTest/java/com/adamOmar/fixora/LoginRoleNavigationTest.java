package com.adamOmar.fixora;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.adamOmar.fixora.database.DatabaseHelper;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.repositories.AuthData;
import com.adamOmar.fixora.utils.AppSettings;
import com.adamOmar.fixora.utils.Constants;
import com.adamOmar.fixora.utils.SessionManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.function.BooleanSupplier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class LoginRoleNavigationTest {
    private static final long TIMEOUT_MS = 60_000;
    private static final String INSTITUTIONAL_DOMAIN = "@fsm.u-monastir.tn";

    private Instrumentation instrumentation;
    private Context context;
    private FixoraApplication application;

    @Before
    public void setUp() {
        instrumentation = InstrumentationRegistry.getInstrumentation();
        context = instrumentation.getTargetContext();
        application = (FixoraApplication) context.getApplicationContext();
        updateAppSettings(AppSettings.LANGUAGE_FRENCH, false);
        application.getAuthRepository().logout();
        application.getDatabaseHelper().close();
        context.deleteDatabase(DatabaseHelper.DATABASE_NAME);
    }

    @After
    public void tearDown() {
        application.getAuthRepository().logout();
        application.getDatabaseHelper().close();
        context.deleteDatabase(DatabaseHelper.DATABASE_NAME);
        new SessionManager(context).clearSession();
        updateAppSettings(AppSettings.LANGUAGE_FRENCH, false);
    }

    @Test
    public void rejectsWrongPasswordAndRoutesEverySeededRole() {
        loginWithWrongPassword();
        loginAndExpect("admin" + INSTITUTIONAL_DOMAIN, "Admin123!", AdminActivity.class);
        loginAndExpect("enseignant" + INSTITUTIONAL_DOMAIN, "Teacher123!", MainActivity.class);
        loginAndExpect("technicien1" + INSTITUTIONAL_DOMAIN, "Tech123!", TechnicianActivity.class);
        loginAndExpect("etudiant" + INSTITUTIONAL_DOMAIN, "Student123!", MainActivity.class);
    }

    @Test
    public void createReportShowsVerificationToastUntilAdminApproves() throws Exception {
        updateAppSettings(AppSettings.LANGUAGE_ENGLISH, false);
        AuthData auth = application.getAuthRepository();
        String email = "pending.student" + INSTITUTIONAL_DOMAIN;
        auth.register("Pending Student", email, "Student123!", "12340987", Constants.ROLE_STUDENT);
        User student = auth.login(email, "Student123!");
        assertNotNull(student);

        MainActivity feed = (MainActivity) instrumentation.startActivitySync(
                new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        Instrumentation.ActivityMonitor formMonitor = instrumentation.addMonitor(
                CreateReportActivity.class.getName(), null, false);
        Activity form = null;
        try {
            Button create = feed.findViewById(R.id.btnCreateReport);
            await("Create button on the feed", () -> onMain(() ->
                    feed.hasWindowFocus() && create.isShown() && create.isEnabled()));
            String expectedToast = feed.getString(R.string.ui_profile_not_verified);
            instrumentation.getUiAutomation().executeAndWaitForEvent(
                    () -> runOnMain(create::performClick),
                    event -> event.getEventType() == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED
                            && event.getText().stream().anyMatch(expectedToast::contentEquals),
                    TIMEOUT_MS).recycle();
            assertEquals(0, formMonitor.getHits());

            auth.login("admin" + INSTITUTIONAL_DOMAIN, "Admin123!");
            auth.verifyUser(student.id);
            auth.login(email, "Student123!");
            runOnMain(create::performClick);
            form = instrumentation.waitForMonitorWithTimeout(formMonitor, TIMEOUT_MS);
            assertNotNull("Create form should open after approval", form);
        } finally {
            instrumentation.removeMonitor(formMonitor);
            finishAndLogOut(form != null ? form : feed);
        }
    }

    @Test
    public void settingsOpenFromLoginAndPreferencesPersist() {
        Instrumentation.ActivityMonitor monitor = instrumentation.addMonitor(
                SettingsActivity.class.getName(), null, false);
        LoginActivity login = startLogin();
        runOnMain(() -> login.findViewById(R.id.btnLoginSettings).performClick());

        Activity destination = instrumentation.waitForMonitorWithTimeout(monitor, TIMEOUT_MS);
        instrumentation.removeMonitor(monitor);
        assertNotNull("Settings did not open from the login screen", destination);
        assertTrue(destination instanceof SettingsActivity);
        Spinner language = destination.findViewById(R.id.spinnerLanguage);
        assertNotNull("Language selector is missing", language);
        assertNotNull("Dark theme switch is missing",
                destination.findViewById(R.id.switchDarkMode));
        assertEquals(View.GONE,
                destination.findViewById(R.id.settingsAccountSection).getVisibility());
        finishAndLogOut(destination);
        finishAndLogOut(login);

        updateAppSettings(AppSettings.LANGUAGE_ARABIC, true);
        AppSettings restored = new AppSettings(context);
        assertEquals(AppSettings.LANGUAGE_ARABIC, restored.getLanguageCode());
        assertTrue(restored.isDarkThemeEnabled());

        updateAppSettings(AppSettings.LANGUAGE_FRENCH, false);
        AppSettings reset = new AppSettings(context);
        assertEquals(AppSettings.LANGUAGE_FRENCH, reset.getLanguageCode());
        assertFalse(reset.isDarkThemeEnabled());
    }

    private void loginWithWrongPassword() {
        LoginActivity login = startLogin();
        runOnMain(() -> {
            emailField(login).setText("admin" + INSTITUTIONAL_DOMAIN);
            passwordField(login).setText("incorrect");
            login.findViewById(R.id.btnLogin).performClick();
        });
        await("wrong password rejected", () -> onMain(() -> {
            Button button = login.findViewById(R.id.btnLogin);
            return button.isEnabled() && passwordField(login).getError() != null;
        }));
        finishAndLogOut(login);
    }

    private void loginAndExpect(String email, String password, Class<? extends Activity> expectedScreen) {
        Instrumentation.ActivityMonitor monitor = instrumentation.addMonitor(
                expectedScreen.getName(), null, false);
        LoginActivity login = startLogin();
        runOnMain(() -> {
            emailField(login).setText(email);
            passwordField(login).setText(password);
            login.findViewById(R.id.btnLogin).performClick();
        });

        Activity destination = instrumentation.waitForMonitorWithTimeout(monitor, TIMEOUT_MS);
        instrumentation.removeMonitor(monitor);
        assertNotNull("No destination opened for " + email, destination);
        assertTrue(expectedScreen.isInstance(destination));

        if (expectedScreen == MainActivity.class) {
            await("feed actions ready for " + email, () -> onMain(() ->
                    destination.findViewById(R.id.btnCreateReport).getVisibility() == View.VISIBLE
                            && destination.findViewById(R.id.btnAdmin).getVisibility() == View.GONE
                            && destination.findViewById(R.id.btnTechnician).getVisibility() == View.GONE));
        }
        finishAndLogOut(destination);
    }

    private void updateAppSettings(String languageCode, boolean darkThemeEnabled) {
        runOnMain(() -> {
            AppSettings settings = new AppSettings(context);
            settings.setLanguageCode(languageCode);
            settings.setDarkThemeEnabled(darkThemeEnabled);
        });
        instrumentation.waitForIdleSync();
    }

    private LoginActivity startLogin() {
        LoginActivity login = (LoginActivity) instrumentation.startActivitySync(
                new Intent(context, LoginActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        await("login form enabled", () -> onMain(() ->
                login.findViewById(R.id.btnLogin).isEnabled()));
        return login;
    }

    private void finishAndLogOut(Activity activity) {
        runOnMain(() -> {
            application.getAuthRepository().logout();
            activity.finishAffinity();
        });
        instrumentation.waitForIdleSync();
    }

    private static EditText emailField(Activity activity) {
        return activity.findViewById(R.id.editEmail);
    }

    private static EditText passwordField(Activity activity) {
        return activity.findViewById(R.id.editPassword);
    }

    private void await(String description, BooleanSupplier condition) {
        long deadline = SystemClock.uptimeMillis() + TIMEOUT_MS;
        while (SystemClock.uptimeMillis() < deadline) {
            if (condition.getAsBoolean()) return;
            SystemClock.sleep(100);
        }
        throw new AssertionError("Timed out waiting for " + description);
    }

    private void runOnMain(Runnable action) {
        instrumentation.runOnMainSync(action);
    }

    private <T> T onMain(java.util.function.Supplier<T> action) {
        final Object[] result = new Object[1];
        runOnMain(() -> result[0] = action.get());
        @SuppressWarnings("unchecked")
        T typedResult = (T) result[0];
        return typedResult;
    }
}
