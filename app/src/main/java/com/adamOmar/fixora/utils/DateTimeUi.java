package com.adamOmar.fixora.utils;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public final class DateTimeUi {
    private static final String STORAGE_PATTERN = "yyyy-MM-dd'T'HH:mm:ss";

    private DateTimeUi() {}

    public static String toStorage(Calendar calendar) {
        SimpleDateFormat formatter = new SimpleDateFormat(STORAGE_PATTERN, Locale.ROOT);
        formatter.setTimeZone(TimeZone.getDefault());
        return formatter.format(calendar.getTime());
    }

    public static String formatForDisplay(String storedValue) {
        if (storedValue == null || storedValue.trim().isEmpty()) return "";
        try {
            SimpleDateFormat storageFormat = new SimpleDateFormat(STORAGE_PATTERN, Locale.ROOT);
            storageFormat.setTimeZone(TimeZone.getDefault());
            Date date = storageFormat.parse(storedValue);
            return format(date);
        } catch (ParseException ignored) {
            return storedValue;
        }
    }

    public static String format(Date date) {
        return DateFormat.getDateTimeInstance(
                DateFormat.MEDIUM, DateFormat.SHORT, Locale.getDefault()).format(date);
    }
}
