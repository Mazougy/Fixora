package com.adamOmar.fixora.utils;

import android.widget.TextView;

import androidx.annotation.StringRes;

import com.adamOmar.fixora.R;
import com.adamOmar.fixora.models.User;

public final class UserUi {
    private UserUi() {}

    public static void bindVerification(TextView view, User user) {
        String status = user == null ? null : user.verificationStatus;
        int label;
        int background;
        if (Constants.VERIFICATION_VERIFIED.equals(status) || (user != null && user.verified)) {
            label = R.string.ui_verification_verified;
            background = R.drawable.bg_status_resolved;
        } else if (Constants.VERIFICATION_REJECTED.equals(status)) {
            label = R.string.ui_verification_rejected;
            background = R.drawable.bg_status_rejected;
        } else {
            label = R.string.ui_verification_pending;
            background = R.drawable.bg_status_pending;
        }
        view.setText(label);
        view.setBackgroundResource(background);
        view.setVisibility(android.view.View.VISIBLE);
    }

    @StringRes
    public static int verificationLabel(User user) {
        String status = user == null ? null : user.verificationStatus;
        if (Constants.VERIFICATION_VERIFIED.equals(status) || (user != null && user.verified)) {
            return R.string.ui_verification_verified;
        }
        if (Constants.VERIFICATION_REJECTED.equals(status)) {
            return R.string.ui_verification_rejected;
        }
        return R.string.ui_verification_pending;
    }
}
