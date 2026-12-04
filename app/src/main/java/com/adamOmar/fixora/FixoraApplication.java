package com.adamOmar.fixora;

import android.app.Application;

import com.adamOmar.fixora.legacy.FirebaseData;
import com.adamOmar.fixora.repositories.AuthData;
import com.adamOmar.fixora.repositories.ReportData;
import com.google.firebase.FirebaseApp;

public class FixoraApplication extends Application {
    private AuthData authRepository;
    private ReportData reportRepository;

    @Override
    public void onCreate() {
        super.onCreate();
        FirebaseApp.initializeApp(this);
        FirebaseData legacyData = new FirebaseData();
        authRepository = legacyData;
        reportRepository = legacyData;
    }

    public AuthData getAuthRepository() {
        return authRepository;
    }

    public ReportData getReportRepository() {
        return reportRepository;
    }
}
