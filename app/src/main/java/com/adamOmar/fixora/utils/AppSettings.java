package com.adamOmar.fixora.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import java.util.Locale;

/** Préférences locales du thème et de la langue de l'application. */
public final class AppSettings {
    public static final String LANGUAGE_FRENCH = "fr";
    public static final String LANGUAGE_ENGLISH = "en";
    public static final String LANGUAGE_ARABIC = "ar";

    private static final String PREFS_NAME = "fixora_app_settings";
    private static final String KEY_DARK_THEME = "dark_theme";
    private static final String KEY_LANGUAGE = "language";
    private static final String DEFAULT_LANGUAGE = LANGUAGE_FRENCH;

    private final SharedPreferences preferences;

    public AppSettings(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isDarkThemeEnabled() {
        return preferences.getBoolean(KEY_DARK_THEME, false);
    }

    public void setDarkThemeEnabled(boolean enabled) {
        preferences.edit().putBoolean(KEY_DARK_THEME, enabled).apply();
        applyTheme(enabled);
    }

    public String getLanguageCode() {
        return normalizeLanguage(preferences.getString(KEY_LANGUAGE, DEFAULT_LANGUAGE));
    }

    public void setLanguageCode(String languageCode) {
        String normalized = normalizeLanguage(languageCode);
        preferences.edit().putString(KEY_LANGUAGE, normalized).apply();
        applyLanguage(normalized);
    }

    public void applyTheme() {
        applyTheme(isDarkThemeEnabled());
    }

    public void applyLanguage() {
        applyLanguage(getLanguageCode());
    }

    public static int languageIndex(String languageCode) {
        if (LANGUAGE_ENGLISH.equals(normalizeLanguage(languageCode))) return 1;
        if (LANGUAGE_ARABIC.equals(normalizeLanguage(languageCode))) return 2;
        return 0;
    }

    public static String languageCodeAt(int index) {
        if (index == 1) return LANGUAGE_ENGLISH;
        if (index == 2) return LANGUAGE_ARABIC;
        return LANGUAGE_FRENCH;
    }

    private static void applyTheme(boolean darkTheme) {
        AppCompatDelegate.setDefaultNightMode(darkTheme
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }

    private static void applyLanguage(String languageCode) {
        LocaleListCompat locales = LocaleListCompat.forLanguageTags(languageCode);
        if (!locales.equals(AppCompatDelegate.getApplicationLocales())) {
            AppCompatDelegate.setApplicationLocales(locales);
        }
        Locale.setDefault(new Locale(languageCode));
    }

    private static String normalizeLanguage(String languageCode) {
        if (LANGUAGE_ENGLISH.equals(languageCode)) return LANGUAGE_ENGLISH;
        if (LANGUAGE_ARABIC.equals(languageCode)) return LANGUAGE_ARABIC;
        return DEFAULT_LANGUAGE;
    }
}
