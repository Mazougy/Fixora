package com.adamOmar.fixora.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.adamOmar.fixora.R;
import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.utils.ReportUi;

import java.util.List;

public class ReportAdapter extends RecyclerView.Adapter<ReportAdapter.ReportViewHolder> {
    private static final Object VOTE_PROGRESS_PAYLOAD = new Object();

    public interface OnReportClick {
        void onClick(Report report);
    }

    public interface OnCommentsClick {
        void onClick(Report report);
    }

    public interface OnVoteClick {
        void onVote(Report report, int value);
    }

    public interface OnAuthorClick {
        void onClick(Report report);
    }

    private List<Report> reports;
    private final OnReportClick listener;
    private final OnCommentsClick commentsListener;
    private final OnVoteClick voteListener;
    private boolean votingEnabled = true;
    private boolean voteInProgress;
    private String currentUserId;
    private OnAuthorClick authorClickListener;

    public ReportAdapter(List<Report> reports, OnReportClick listener) {
        this(reports, listener, report -> listener.onClick(report), null);
    }

    public ReportAdapter(List<Report> reports, OnReportClick listener, OnVoteClick voteListener) {
        this(reports, listener, report -> listener.onClick(report), voteListener);
    }

    public ReportAdapter(List<Report> reports, OnReportClick listener,
                         OnCommentsClick commentsListener, OnVoteClick voteListener) {
        this.reports = reports;
        this.listener = listener;
        this.commentsListener = commentsListener;
        this.voteListener = voteListener;
    }

    public void setReports(List<Report> reports) {
        this.reports = reports;
        notifyDataSetChanged();
    }

    public void setAuthorClickListener(OnAuthorClick listener) {
        this.authorClickListener = listener;
        notifyDataSetChanged();
    }

    public void setCurrentUserId(String userId) {
        currentUserId = userId;
        notifyDataSetChanged();
    }

    public void setVotingEnabled(boolean enabled) {
        if (enabled == votingEnabled) return;
        votingEnabled = enabled;
        notifyDataSetChanged();
    }

    public void setVoteInProgress(boolean inProgress) {
        if (inProgress == voteInProgress) return;
        voteInProgress = inProgress;
        notifyItemRangeChanged(0, getItemCount(), VOTE_PROGRESS_PAYLOAD);
    }

    @NonNull
    @Override
    public ReportViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_report, parent, false);
        return new ReportViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ReportViewHolder holder, int position) {
        Report report = reports.get(position);
        Context context = holder.itemView.getContext();

        holder.title.setText(report.title == null ? context.getString(R.string.fixora_report) : report.title);
        holder.location.setText(context.getString(R.string.ui_report_location, report.location));
        String authorName = report.authorName == null ? context.getString(R.string.ui_author_unknown) : report.authorName;
        holder.authorInfo.setText(context.getString(R.string.ui_report_author, authorName));
        holder.authorInfo.setClickable(authorClickListener != null);
        holder.authorInfo.setFocusable(authorClickListener != null);
        holder.authorInfo.setTextColor(context.getColor(authorClickListener != null
                ? R.color.fixora_blue : R.color.fixora_text_secondary));
        holder.authorInfo.setOnClickListener(authorClickListener == null
                ? null : view -> authorClickListener.onClick(report));
        ReportUi.bindStatus(holder.status, report.status);

        boolean showVoteButtons = voteListener != null && votingEnabled
                && (currentUserId == null || !currentUserId.equals(report.authorId));
        long score = (long) report.positiveVotes - report.negativeVotes;
        String scoreLabel = context.getString(R.string.fixora_report_action_score, score);
        holder.voteCount.setText(showVoteButtons
                ? context.getString(R.string.fixora_report_action_score_value, score) : scoreLabel);
        holder.voteCount.setContentDescription(showVoteButtons ? scoreLabel : null);

        ReportUi.displayPhoto(holder.imagePhoto, report.photoUrl);

        holder.itemView.setOnClickListener(v -> listener.onClick(report));
        holder.commentsContainer.setOnClickListener(v -> commentsListener.onClick(report));

        holder.btnUpvote.setVisibility(showVoteButtons ? View.VISIBLE : View.GONE);
        holder.btnDownvote.setVisibility(showVoteButtons ? View.VISIBLE : View.GONE);
        holder.btnUpvote.setOnClickListener(showVoteButtons
                ? v -> voteListener.onVote(report, 1) : null);
        holder.btnDownvote.setOnClickListener(showVoteButtons
                ? v -> {
                    if (report.currentUserVote == 1) voteListener.onVote(report, 0);
                } : null);
        holder.btnUpvote.setSelected(report.currentUserVote == 1);
        holder.btnDownvote.setSelected(report.currentUserVote == -1);
        bindVoteProgress(holder);
    }

    @Override
    public void onBindViewHolder(@NonNull ReportViewHolder holder, int position, @NonNull List<Object> payloads) {
        if (payloads.contains(VOTE_PROGRESS_PAYLOAD)) {
            bindVoteProgress(holder);
            return;
        }
        super.onBindViewHolder(holder, position, payloads);
    }

    private void bindVoteProgress(ReportViewHolder holder) {
        int position = holder.getBindingAdapterPosition();
        Report report = position == RecyclerView.NO_POSITION ? null : reports.get(position);
        int currentVote = report == null ? 0 : report.currentUserVote;
        holder.btnUpvote.setEnabled(!voteInProgress);
        holder.btnDownvote.setEnabled(!voteInProgress && currentVote == 1);
        holder.btnUpvote.setAlpha(voteInProgress ? 0.60f : currentVote == 1 ? 0.45f : 1f);
        holder.btnDownvote.setAlpha(voteInProgress ? 0.60f : currentVote == 1 ? 1f : 0.45f);
        Context context = holder.itemView.getContext();
        holder.btnUpvote.setColorFilter(context.getColor(currentVote == 1
                ? R.color.fixora_blue : R.color.fixora_report_action_on_surface));
        holder.btnDownvote.setColorFilter(context.getColor(R.color.fixora_report_action_on_surface));
        holder.btnUpvote.setContentDescription(context.getString(R.string.fixora_upvote));
        holder.btnDownvote.setContentDescription(context.getString(R.string.fixora_downvote));
    }

    @Override
    public int getItemCount() {
        return reports.size();
    }

    static class ReportViewHolder extends RecyclerView.ViewHolder {
        TextView authorInfo;
        TextView title;
        TextView location;
        TextView status;
        TextView voteCount;
        ImageButton btnUpvote;
        ImageButton btnDownvote;
        View commentsContainer;
        ImageView imagePhoto;

        public ReportViewHolder(@NonNull View itemView) {
            super(itemView);
            authorInfo = itemView.findViewById(R.id.txtAuthorInfo);
            title = itemView.findViewById(R.id.txtReportTitle);
            location = itemView.findViewById(R.id.txtReportLocation);
            status = itemView.findViewById(R.id.txtReportStatus);
            voteCount = itemView.findViewById(R.id.txtVoteCount);
            btnUpvote = itemView.findViewById(R.id.btnUpvote);
            btnDownvote = itemView.findViewById(R.id.btnDownvote);
            commentsContainer = itemView.findViewById(R.id.btnCommentsContainer);
            commentsContainer.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override
                public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName(Button.class.getName());
                }
            });
            imagePhoto = itemView.findViewById(R.id.imgReportPhoto);
        }
    }
}
