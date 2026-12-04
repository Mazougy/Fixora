package com.adamOmar.fixora.utils;

import android.util.Base64;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.StringRes;

import com.adamOmar.fixora.R;
import com.bumptech.glide.Glide;

public final class ReportUi {
    private ReportUi() {}

    public static void bindStatus(TextView view, String status) {
        int label = R.string.ui_status_unknown;
        int background = R.drawable.bg_status_pending;
        if (Constants.PENDING_VALIDATION.equals(status)) {
            label = R.string.ui_status_pending;
        } else if (Constants.SUBMITTED_TO_ADMIN.equals(status)) {
            label = R.string.fixora_pending_label;
        } else if (Constants.IN_PROGRESS.equals(status)) {
            label = R.string.ui_status_in_progress;
            background = R.drawable.bg_status_in_progress;
        } else if (Constants.TO_CONFIRM.equals(status)) {
            label = R.string.ui_status_to_confirm;
            background = R.drawable.bg_status_in_progress;
        } else if (Constants.RESOLVED.equals(status)) {
            label = R.string.ui_status_resolved;
            background = R.drawable.bg_status_resolved;
        } else if (Constants.REJECTED.equals(status)) {
            label = R.string.ui_status_rejected;
        }
        view.setText(label);
        view.setBackgroundResource(background);
    }

    @StringRes
    public static int roleLabel(String role) {
        if (Constants.ROLE_STUDENT.equals(role)) return R.string.ui_role_student;
        if (Constants.ROLE_TEACHER.equals(role)) return R.string.ui_role_teacher;
        if (Constants.ROLE_ADMIN.equals(role)) return R.string.ui_role_admin;
        if (Constants.ROLE_TECHNICIAN.equals(role)) return R.string.ui_role_technician;
        return R.string.ui_role_unknown;
    }

    public static void displayPhoto(ImageView image, String photo) {
        Glide.with(image).clear(image);
        image.setVisibility(View.GONE);
        if (photo == null || photo.trim().isEmpty()) return;

        Object source = photo;
        if (photo.startsWith("data:image") || (photo.length() > 250 && !photo.contains("://"))) {
            try {
                source = Base64.decode(photo.substring(photo.indexOf(',') + 1), Base64.DEFAULT);
            } catch (IllegalArgumentException invalidPhoto) {
                return;
            }
        }

        image.setClipToOutline(true);
        image.setVisibility(View.VISIBLE);
        Glide.with(image).load(source).placeholder(R.drawable.reddit_pill_bg).into(image);
    }
}
