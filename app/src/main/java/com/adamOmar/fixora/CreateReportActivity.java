package com.adamOmar.fixora;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.Constants;
import com.adamOmar.fixora.utils.DateTimeUi;
import com.bumptech.glide.Glide;

import java.util.Calendar;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class CreateReportActivity extends DataActivity {
    private static final String STATE_PHOTO_URI = "selectedPhoto";
    private static final String STATE_OBSERVED_AT = "observedAtMillis";
    private static final int MAX_PHOTO_DIMENSION = 600;

    private EditText editTitle;
    private EditText editDescription;
    private EditText editLocation;
    private EditText editObservedAt;
    private ImageView imagePreview;
    private Button btnSelectPhoto;
    private Button btnRemovePhoto;
    private Button btnSubmit;
    private CharSequence submitLabel;
    private Uri selectedImageUri;
    private Calendar selectedObservedAt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_report);

        editTitle = findViewById(R.id.editTitle);
        editDescription = findViewById(R.id.editDescription);
        editLocation = findViewById(R.id.editLocation);
        editObservedAt = findViewById(R.id.editObservedAt);
        imagePreview = findViewById(R.id.imagePreview);
        imagePreview.setClipToOutline(true);
        btnSelectPhoto = findViewById(R.id.btnSelectPhoto);
        btnRemovePhoto = findViewById(R.id.btnRemovePhoto);
        btnSubmit = findViewById(R.id.btnSubmitReport);
        submitLabel = btnSubmit.getText();

        ActivityResultLauncher<String> pickImage = registerForActivityResult(
                new ActivityResultContracts.GetContent(), uri -> {
                    if (uri != null) showSelectedPhoto(uri);
                });
        btnSelectPhoto.setOnClickListener(view -> pickImage.launch("image/*"));
        btnRemovePhoto.setOnClickListener(view -> clearSelectedPhoto());
        editObservedAt.setOnClickListener(view -> chooseObservedDateTime());
        btnSubmit.setOnClickListener(view -> submitReport());

        if (savedInstanceState != null) {
            String photoUri = savedInstanceState.getString(STATE_PHOTO_URI);
            if (photoUri != null) showSelectedPhoto(Uri.parse(photoUri));
            long observedAtMillis = savedInstanceState.getLong(STATE_OBSERVED_AT, 0L);
            if (observedAtMillis > 0L) showObservedDateTime(observedAtMillis);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (selectedImageUri != null) outState.putString(STATE_PHOTO_URI, selectedImageUri.toString());
        if (selectedObservedAt != null) {
            outState.putLong(STATE_OBSERVED_AT, selectedObservedAt.getTimeInMillis());
        }
    }

    private void showSelectedPhoto(Uri uri) {
        selectedImageUri = uri;
        imagePreview.setVisibility(View.VISIBLE);
        btnRemovePhoto.setVisibility(View.VISIBLE);
        Glide.with(this).load(uri).into(imagePreview);
    }

    private void clearSelectedPhoto() {
        selectedImageUri = null;
        Glide.with(this).clear(imagePreview);
        imagePreview.setVisibility(View.GONE);
        btnRemovePhoto.setVisibility(View.GONE);
    }

    private void chooseObservedDateTime() {
        Calendar now = Calendar.getInstance();
        DatePickerDialog datePicker = new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(Calendar.YEAR, year);
            selected.set(Calendar.MONTH, month);
            selected.set(Calendar.DAY_OF_MONTH, day);
            new TimePickerDialog(this, (timeView, hour, minute) -> {
                selected.set(Calendar.HOUR_OF_DAY, hour);
                selected.set(Calendar.MINUTE, minute);
                selected.set(Calendar.SECOND, 0);
                selected.set(Calendar.MILLISECOND, 0);
                showObservedDateTime(selected.getTimeInMillis());
            }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE),
                    android.text.format.DateFormat.is24HourFormat(this)).show();
        }, now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH));
        datePicker.getDatePicker().setMaxDate(System.currentTimeMillis());
        datePicker.show();
    }

    private void showObservedDateTime(long millis) {
        selectedObservedAt = Calendar.getInstance();
        selectedObservedAt.setTimeInMillis(millis);
        editObservedAt.setText(DateTimeUi.format(selectedObservedAt.getTime()));
        editObservedAt.setError(null);
    }

    private void submitReport() {
        Report report = new Report();
        report.title = editTitle.getText().toString().trim();
        report.description = editDescription.getText().toString().trim();
        report.location = editLocation.getText().toString().trim();
        report.observedAt = selectedObservedAt == null
                ? "" : DateTimeUi.toStorage(selectedObservedAt);
        Uri photoUri = selectedImageUri;

        if (!checkRequired(editTitle, report.title, R.string.ui_title_required)
                || !checkRequired(editDescription, report.description, R.string.ui_description_required)
                || !checkRequired(editLocation, report.location, R.string.ui_location_required)
                || !checkRequired(editObservedAt, report.observedAt, R.string.ui_observed_at_required)) {
            return;
        }
        setSaving(true);
        runData(() -> saveReport(report, photoUri), saved -> {
            if (!saved) {
                openLogin();
                return;
            }
            message(R.string.ui_report_saved);
            finish();
        }, error -> {
            setSaving(false);
            showError(error);
        });
    }

    private boolean saveReport(Report report, Uri photoUri) throws Exception {
        User user = auth().getCurrentUser();
        if (user == null) return false;
        if (!Constants.ROLE_STUDENT.equals(user.role) && !Constants.ROLE_TEACHER.equals(user.role)) {
            throw new IllegalStateException(getString(R.string.ui_report_not_allowed));
        }
        if (!user.verified) {
            throw new IllegalStateException(getString(R.string.ui_profile_not_verified));
        }

        report.authorId = user.id;
        report.authorName = user.fullName;
        report.authorRole = user.role;
        report.photoUrl = photoUri == null ? "" : encodePhoto(photoUri);
        reports().createReport(report);
        return true;
    }

    private boolean checkRequired(EditText field, String value, int errorId) {
        if (!value.isEmpty()) return true;
        field.setError(getString(errorId));
        field.requestFocus();
        return false;
    }

    private void setSaving(boolean saving) {
        btnSubmit.setEnabled(!saving);
        btnSelectPhoto.setEnabled(!saving);
        btnRemovePhoto.setEnabled(!saving);
        btnSubmit.setText(saving ? getString(R.string.ui_report_sending) : submitLabel);
    }

    private String encodePhoto(Uri uri) throws IOException {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try {
            try (InputStream input = getContentResolver().openInputStream(uri)) {
                BitmapFactory.decodeStream(input, null, options);
            }
            if (options.outWidth <= 0 || options.outHeight <= 0) throw new IOException();

            int largestSide = Math.max(options.outWidth, options.outHeight);
            options.inSampleSize = 1;
            while (largestSide / options.inSampleSize >= 2 * MAX_PHOTO_DIMENSION) {
                options.inSampleSize *= 2;
            }
            options.inJustDecodeBounds = false;

            try (InputStream input = getContentResolver().openInputStream(uri)) {
                Bitmap original = BitmapFactory.decodeStream(input, null, options);
                if (original == null) throw new IOException();
                return toJpegDataUri(original);
            }
        } catch (IOException | SecurityException error) {
            throw new IOException(getString(R.string.ui_photo_unreadable), error);
        }
    }

    private String toJpegDataUri(Bitmap original) throws IOException {
        Bitmap image = original;
        try {
            int largestSide = Math.max(original.getWidth(), original.getHeight());
            if (largestSide > MAX_PHOTO_DIMENSION) {
                float scale = (float) MAX_PHOTO_DIMENSION / largestSide;
                int width = Math.max(1, Math.round(original.getWidth() * scale));
                int height = Math.max(1, Math.round(original.getHeight() * scale));
                image = Bitmap.createScaledBitmap(original, width, height, true);
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (!image.compress(Bitmap.CompressFormat.JPEG, 70, output)) throw new IOException();
            return "data:image/jpeg;base64," + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP);
        } finally {
            if (image != original) image.recycle();
            original.recycle();
        }
    }
}
