package com.adamOmar.fixora;

import android.os.Bundle;
import android.view.View;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.adamOmar.fixora.models.Comment;
import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.models.User;
import com.adamOmar.fixora.utils.Constants;
import com.adamOmar.fixora.utils.DateTimeUi;
import com.adamOmar.fixora.utils.ReportUi;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

public class ReportDetailsActivity extends DataActivity {
    private String reportId;
    private String reportAuthorId;
    private User currentUser;
    private boolean reportLoaded;
    private int currentUserVote;
    private boolean commentsLoaded;
    private boolean voting;
    private boolean postingComment;
    private boolean deletingComment;
    private boolean deletingReport;
    private boolean scrollToCommentsRequested;

    private TextView txtAuthor;
    private TextView txtTitle;
    private TextView txtDescription;
    private TextView txtLocation;
    private TextView txtObservedAt;
    private TextView txtStatus;
    private TextView txtVotes;
    private TextView commentsHeading;
    private TextView txtComments;
    private LinearLayout commentsContainer;
    private View commentComposer;
    private ScrollView detailScroll;
    private View reportActions;
    private ImageView imgPhoto;
    private EditText editComment;
    private ImageButton btnPositive;
    private ImageButton btnNegative;
    private Button btnComment;
    private Button btnDeleteReport;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_details);

        reportId = getIntent().getStringExtra(EXTRA_REPORT_ID);
        scrollToCommentsRequested = savedInstanceState == null
                && getIntent().getBooleanExtra(EXTRA_SCROLL_TO_COMMENTS, false);
        if (reportId == null || reportId.trim().isEmpty()) {
            message(R.string.ui_report_not_found);
            finish();
            return;
        }

        txtAuthor = findViewById(R.id.txtDetailAuthor);
        txtTitle = findViewById(R.id.txtDetailTitle);
        txtDescription = findViewById(R.id.txtDetailDescription);
        txtLocation = findViewById(R.id.txtDetailLocation);
        txtObservedAt = findViewById(R.id.txtDetailObservedAt);
        txtStatus = findViewById(R.id.txtDetailStatus);
        txtVotes = findViewById(R.id.txtDetailVotes);
        commentsHeading = findViewById(R.id.txtReportCommentsHeading);
        txtComments = findViewById(R.id.txtComments);
        commentsContainer = findViewById(R.id.commentsContainer);
        commentComposer = findViewById(R.id.commentComposer);
        detailScroll = findViewById(R.id.reportDetailScroll);
        reportActions = findViewById(R.id.reportDetailActions);
        imgPhoto = findViewById(R.id.imgDetailPhoto);
        editComment = findViewById(R.id.editComment);
        btnPositive = findViewById(R.id.btnPositive);
        btnNegative = findViewById(R.id.btnNegative);
        btnComment = findViewById(R.id.btnComment);
        btnDeleteReport = findViewById(R.id.btnDeleteReport);

        findViewById(R.id.btnDetailComments).setOnClickListener(view ->
                detailScroll.smoothScrollTo(0, commentsHeading.getTop()));
        btnPositive.setOnClickListener(view -> castVote(1));
        btnNegative.setOnClickListener(view -> castVote(0));
        btnComment.setOnClickListener(view -> addComment());
        btnDeleteReport.setOnClickListener(view -> confirmDeleteReport());
        txtAuthor.setOnClickListener(view -> openAuthorProfile());
        updateActions();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (isFinishing()) return;
        runData(auth()::getCurrentUser, user -> {
            if (user == null) {
                openLogin();
                return;
            }
            currentUser = user;
            loadReport();
            loadComments();
        });
    }

    private void loadReport() {
        runData(() -> reports().getReport(reportId), report -> {
            if (report == null) {
                message(R.string.ui_report_not_found);
                finish();
                return;
            }
            showReport(report);
        });
    }

    private void showReport(Report report) {
        txtTitle.setText(report.title == null ? getString(R.string.fixora_report) : report.title);
        txtDescription.setText(report.description);
        txtLocation.setText(getString(R.string.ui_report_location, report.location));
        txtObservedAt.setText(getString(R.string.ui_report_observed_at,
                DateTimeUi.formatForDisplay(report.observedAt)));
        String author = report.authorName == null ? getString(R.string.ui_author_unknown) : report.authorName;
        txtAuthor.setText(getString(R.string.ui_report_author, author));
        reportAuthorId = report.authorId;
        boolean authorAvailable = reportAuthorId != null && !reportAuthorId.trim().isEmpty();
        txtAuthor.setClickable(authorAvailable);
        txtAuthor.setFocusable(authorAvailable);
        txtAuthor.setTextColor(getColor(authorAvailable
                ? R.color.fixora_blue : R.color.fixora_text_secondary));
        long score = (long) report.positiveVotes - report.negativeVotes;
        boolean canVote = canVote(currentUser);
        String scoreLabel = getString(R.string.fixora_report_action_score, score);
        txtVotes.setText(canVote ? getString(R.string.fixora_report_action_score_value, score) : scoreLabel);
        txtVotes.setContentDescription(canVote ? scoreLabel : null);
        ReportUi.bindStatus(txtStatus, report.status);
        ReportUi.displayPhoto(imgPhoto, report.photoUrl);
        currentUserVote = report.currentUserVote;
        reportLoaded = true;
        reportActions.setVisibility(View.VISIBLE);
        updateActions();
        scrollToCommentsWhenReady();
    }

    private void openAuthorProfile() {
        if (reportAuthorId == null || reportAuthorId.trim().isEmpty()) return;
        startActivity(new android.content.Intent(this, UserProfileActivity.class)
                .putExtra(UserProfileActivity.EXTRA_USER_ID, reportAuthorId));
    }

    private void loadComments() {
        runData(() -> reports().getComments(reportId), this::showComments, error -> {
            commentsHeading.setText(R.string.fixora_comments);
            commentsContainer.removeAllViews();
            commentsContainer.setVisibility(View.GONE);
            txtComments.setVisibility(View.VISIBLE);
            txtComments.setText(R.string.ui_comments_load_error);
            commentsLoaded = true;
            scrollToCommentsWhenReady();
            showError(error);
        });
    }

    private void showComments(List<Comment> comments) {
        commentsLoaded = true;
        commentsHeading.setText(getString(R.string.fixora_report_action_comments_total, comments.size()));
        commentsContainer.removeAllViews();
        if (comments.isEmpty()) {
            commentsContainer.setVisibility(View.GONE);
            txtComments.setVisibility(View.VISIBLE);
            txtComments.setText(R.string.fixora_comments_empty);
            scrollToCommentsWhenReady();
            return;
        }

        txtComments.setVisibility(View.GONE);
        commentsContainer.setVisibility(View.VISIBLE);
        for (Comment comment : comments) {
            addCommentRow(comment);
        }
        scrollToCommentsWhenReady();
    }

    private void addCommentRow(Comment comment) {
        View item = getLayoutInflater().inflate(
                R.layout.item_comment, commentsContainer, false);
        TextView author = item.findViewById(R.id.txtCommentAuthor);
        TextView body = item.findViewById(R.id.txtCommentBody);
        View delete = item.findViewById(R.id.btnDeleteComment);

        author.setText(comment.authorName == null
                ? getString(R.string.ui_author_unknown) : comment.authorName);
        body.setText(comment.text);
        if (canModerateComments()) {
            delete.setVisibility(View.VISIBLE);
            delete.setEnabled(!deletingComment);
            delete.setOnClickListener(view -> confirmDeleteComment(comment, delete));
        }
        commentsContainer.addView(item);
    }

    private void scrollToCommentsWhenReady() {
        if (!scrollToCommentsRequested || !reportLoaded || !commentsLoaded) return;
        scrollToCommentsRequested = false;
        detailScroll.getViewTreeObserver().addOnGlobalLayoutListener(
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        detailScroll.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                        detailScroll.smoothScrollTo(0, commentsHeading.getTop());
                        commentsHeading.announceForAccessibility(getString(R.string.fixora_comments));
                    }
                });
        detailScroll.requestLayout();
    }

    private void addComment() {
        User author = currentUser;
        if (author == null || !reportLoaded || postingComment || !canComment(author)) return;

        String text = editComment.getText().toString().trim();
        if (text.isEmpty()) {
            editComment.setError(getString(R.string.ui_comment_required));
            editComment.requestFocus();
            return;
        }

        postingComment = true;
        updateActions();
        runData(() -> {
            reports().addComment(reportId, author.id, author.fullName, text);
            return null;
        }, unused -> {
            postingComment = false;
            if (editComment.getText().toString().trim().equals(text)) editComment.setText("");
            updateActions();
            loadComments();
        }, error -> {
            postingComment = false;
            updateActions();
            showError(error);
        });
    }

    private void confirmDeleteComment(Comment comment, View deleteButton) {
        if (!canModerateComments() || deletingComment) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.fixora_delete_comment_dialog_title)
                .setMessage(R.string.fixora_delete_comment_dialog_body)
                .setNegativeButton(R.string.fixora_cancel, null)
                .setPositiveButton(R.string.fixora_delete, (dialog, which) ->
                        deleteComment(comment.id, deleteButton))
                .show();
    }

    private void deleteComment(String commentId, View deleteButton) {
        if (!canModerateComments() || deletingComment) return;
        deletingComment = true;
        deleteButton.setEnabled(false);
        runData(() -> {
            reports().deleteComment(commentId);
            return null;
        }, unused -> {
            deletingComment = false;
            message(R.string.fixora_comment_deleted);
            loadComments();
        }, error -> {
            deletingComment = false;
            if (deleteButton.getParent() != null) deleteButton.setEnabled(true);
            showError(error);
        });
    }

    private void confirmDeleteReport() {
        if (!canDeleteReport(currentUser) || deletingReport) return;
        String displayTitle = txtTitle.getText().toString();
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.admin_message_delete_report_dialog_title)
                .setMessage(getString(R.string.admin_message_delete_report_dialog_body, displayTitle))
                .setNegativeButton(R.string.fixora_cancel, null)
                .setPositiveButton(R.string.fixora_delete, (dialog, which) -> deleteReport())
                .show();
    }

    private void deleteReport() {
        if (!canDeleteReport(currentUser) || deletingReport) return;
        deletingReport = true;
        updateActions();
        runData(() -> {
            reports().deleteReport(reportId);
            return null;
        }, unused -> {
            deletingReport = false;
            message(R.string.admin_message_report_deleted);
            finish();
        }, error -> {
            deletingReport = false;
            updateActions();
            showError(error);
        });
    }

    private void castVote(int value) {
        User voter = currentUser;
        if (!reportLoaded || voting || !canVote(voter)) return;
        if (value == 1 && currentUserVote == 1) {
            message(R.string.ui_vote_duplicate);
            return;
        }

        voting = true;
        updateActions();
        runData(() -> {
            reports().vote(reportId, voter.id, voter.role, value);
            return null;
        }, unused -> {
            voting = false;
            updateActions();
            message(R.string.ui_vote_saved);
            loadReport();
        }, error -> {
            voting = false;
            updateActions();
            showError(error);
        });
    }

    private void updateActions() {
        boolean canVote = canVote(currentUser);
        btnPositive.setVisibility(canVote ? View.VISIBLE : View.GONE);
        btnNegative.setVisibility(canVote ? View.VISIBLE : View.GONE);
        boolean upvoteEnabled = reportLoaded && canVote && !voting;
        boolean removeVoteEnabled = upvoteEnabled && currentUserVote == 1;
        btnPositive.setEnabled(upvoteEnabled);
        btnNegative.setEnabled(removeVoteEnabled);
        btnPositive.setSelected(currentUserVote == 1);
        btnPositive.setAlpha(voting ? 0.60f : currentUserVote == 1 ? 0.45f : 1f);
        btnNegative.setAlpha(voting ? 0.60f : currentUserVote == 1 ? 1f : 0.45f);
        btnPositive.setColorFilter(getColor(currentUserVote == 1
                ? R.color.fixora_blue : R.color.fixora_report_action_on_surface));
        btnNegative.setColorFilter(getColor(R.color.fixora_report_action_on_surface));
        boolean canDelete = canDeleteReport(currentUser);
        btnDeleteReport.setVisibility(canDelete ? View.VISIBLE : View.GONE);
        btnDeleteReport.setEnabled(reportLoaded && canDelete && !deletingReport);
        boolean canComment = canComment(currentUser);
        commentComposer.setVisibility(canComment ? View.VISIBLE : View.GONE);
        btnComment.setEnabled(reportLoaded && canComment && !postingComment);
    }

    private boolean canVote(User user) {
        return user != null
                && (Constants.ROLE_STUDENT.equals(user.role) || Constants.ROLE_TEACHER.equals(user.role))
                && !user.id.equals(reportAuthorId);
    }

    private boolean canDeleteReport(User user) {
        return reportLoaded && user != null
                && (Constants.ROLE_ADMIN.equals(user.role) || user.id.equals(reportAuthorId));
    }

    private boolean canComment(User user) {
        return user != null && (Constants.ROLE_STUDENT.equals(user.role)
                || Constants.ROLE_TEACHER.equals(user.role)
                || Constants.ROLE_ADMIN.equals(user.role));
    }

    private boolean canModerateComments() {
        return currentUser != null && Constants.ROLE_ADMIN.equals(currentUser.role);
    }
}
