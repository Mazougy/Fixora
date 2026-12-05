package com.adamOmar.fixora.utils;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Conserve uniquement l'identifiant de session dans SharedPreferences (aucun mot de passe).
 */
public class SessionManager {

    private static final String PREFS_NAME = "fixora_session";
    private static final String KEY_USER_ID = "session_user_id";

    private final SharedPreferences prefs;

    public SessionManager(Context context) {
        this.prefs = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public void saveSessionUserId(String userId) {
        if (userId == null || userId.trim().isEmpty()) return;
        prefs.edit().putString(KEY_USER_ID, userId.trim()).apply();
    }

    public String getSessionUserId() {
        String id = prefs.getString(KEY_USER_ID, null);
        return (id == null || id.trim().isEmpty()) ? null : id;
    }

    public void clearSession() {
        prefs.edit().remove(KEY_USER_ID).apply();
    }
}
