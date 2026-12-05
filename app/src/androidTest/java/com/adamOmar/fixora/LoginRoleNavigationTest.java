package com.adamOmar.fixora;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.adamOmar.fixora.database.DatabaseHelper;
import com.adamOmar.fixora.utils.SessionManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.function.BooleanSupplier;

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
    }

    @Test
    public void rejectsWrongPasswordAndRoutesEverySeededRole() {
        loginWithWrongPassword();
        loginAndExpect("admin" + INSTITUTIONAL_DOMAIN, "Admin123!", AdminActivity.class);
        loginAndExpect("enseignant" + INSTITUTIONAL_DOMAIN, "Teacher123!", MainActivity.class);
        loginAndExpect("technicien1" + INSTITUTIONAL_DOMAIN, "Tech123!", TechnicianActivity.class);
        loginAndExpect("etudiant" + INSTITUTIONAL_DOMAIN, "Student123!", MainActivity.class);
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
        await("role screen ready for " + email, () -> onMain(() ->
                destination.getWindow().getDecorView().hasWindowFocus()));

        if (expectedScreen == MainActivity.class) {
            await("feed actions ready for " + email, () -> onMain(() ->
                    destination.findViewById(R.id.btnCreateReport).getVisibility() == View.VISIBLE
                            && destination.findViewById(R.id.btnAdmin).getVisibility() == View.GONE
                            && destination.findViewById(R.id.btnTechnician).getVisibility() == View.GONE));
        }
        finishAndLogOut(destination);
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
        runOnMain(activity::finish);
        runOnMain(() -> application.getAuthRepository().logout());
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
