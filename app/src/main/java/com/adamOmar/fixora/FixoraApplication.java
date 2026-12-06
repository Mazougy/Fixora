package com.adamOmar.fixora;

import android.app.Application;
import android.content.Context;

import com.adamOmar.fixora.database.DatabaseHelper;
import com.adamOmar.fixora.repositories.AuthData;
import com.adamOmar.fixora.repositories.AuthRepository;
import com.adamOmar.fixora.repositories.ReportData;
import com.adamOmar.fixora.repositories.ReportRepository;
import com.adamOmar.fixora.utils.AppSettings;

public class FixoraApplication extends Application {

    private DatabaseHelper databaseHelper;
    private AuthData authRepository;
    private ReportData reportRepository;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppSettings.wrapContext(base));
    }

    @Override
    public void onCreate() {
        super.onCreate();
        AppSettings settings = new AppSettings(this);
        settings.applyTheme();
        settings.applyLanguage();
        databaseHelper = new DatabaseHelper(this);
        authRepository = new AuthRepository(this, databaseHelper);
        reportRepository = new ReportRepository(databaseHelper, authRepository);
    }

    public DatabaseHelper getDatabaseHelper() {
        return databaseHelper;
    }

    public AuthData getAuthRepository() {
        return authRepository;
    }

    public ReportData getReportRepository() {
        return reportRepository;
    }
}
