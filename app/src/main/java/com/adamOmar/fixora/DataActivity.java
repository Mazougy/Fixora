package com.adamOmar.fixora;

import android.content.Intent;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.adamOmar.fixora.repositories.AuthData;
import com.adamOmar.fixora.repositories.ReportData;
import com.adamOmar.fixora.utils.AppSettings;
import com.adamOmar.fixora.utils.UserFacingException;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public abstract class DataActivity extends AppCompatActivity {
    protected static final String EXTRA_REPORT_ID = "reportId";
    protected static final String EXTRA_SCROLL_TO_COMMENTS = "scrollToComments";
    private static final ExecutorService DATA_EXECUTOR = Executors.newSingleThreadExecutor();
    private String displayedLanguageCode;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppSettings.wrapContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        displayedLanguageCode = new AppSettings(this).getLanguageCode();
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        String selectedLanguageCode = new AppSettings(this).getLanguageCode();
        if (!selectedLanguageCode.equals(displayedLanguageCode)) {
            recreate();
        }
    }

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        View content = findViewById(android.R.id.content);
        ViewCompat.setOnApplyWindowInsetsListener(content, (view, insets) -> {
            Insets safeArea = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            view.setPadding(safeArea.left, safeArea.top, safeArea.right, safeArea.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(content);

        View backButton = findViewById(R.id.btnBack);
        if (backButton != null) {
            backButton.setOnClickListener(view -> getOnBackPressedDispatcher().onBackPressed());
        }
    }

    protected AuthData auth() {
        return ((FixoraApplication) getApplication()).getAuthRepository();
    }

    protected ReportData reports() {
        return ((FixoraApplication) getApplication()).getReportRepository();
    }

    protected <T> void runData(Callable<T> operation, Consumer<T> onSuccess) {
        runData(operation, onSuccess, this::showError);
    }

    // Le repository travaille en arrière-plan et les vues sont mises à jour sur le fil principal.
    protected <T> void runData(Callable<T> operation, Consumer<T> onSuccess, Consumer<Exception> onError) {
        DATA_EXECUTOR.execute(() -> {
            try {
                T result = operation.call();
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) onSuccess.accept(result);
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) onError.accept(error);
                });
            }
        });
    }

    protected void message(@StringRes int messageId) {
        Toast.makeText(this, messageId, Toast.LENGTH_SHORT).show();
    }

    protected void showError(Exception error) {
        String message;
        if (error instanceof UserFacingException.Localized) {
            message = getString(((UserFacingException.Localized) error).getMessageResource());
        } else {
            message = error.getLocalizedMessage();
            if (message == null || message.trim().isEmpty()) {
                message = getString(R.string.ui_error_generic);
            }
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    protected void openLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    protected void signOut() {
        runData(() -> {
            auth().logout();
            return null;
        }, unused -> openLogin());
    }

    protected void openReport(String reportId) {
        openReport(reportId, false);
    }

    protected void openReport(String reportId, boolean scrollToComments) {
        startActivity(new Intent(this, ReportDetailsActivity.class)
                .putExtra(EXTRA_REPORT_ID, reportId)
                .putExtra(EXTRA_SCROLL_TO_COMMENTS, scrollToComments));
    }
}
