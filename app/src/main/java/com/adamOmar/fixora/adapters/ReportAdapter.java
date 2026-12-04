package com.adamOmar.fixora.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.adamOmar.fixora.R;
import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.utils.ReportUi;

import java.util.List;

public class ReportAdapter extends RecyclerView.Adapter<ReportAdapter.ReportViewHolder> {

    public interface OnReportClick {
        void onClick(Report report);
    }

    public interface OnVoteClick {
        void onVote(Report report, int value);
    }

    private List<Report> reports;
    private final OnReportClick listener;
    private final OnVoteClick voteListener;
    private boolean votingEnabled = true;

    public ReportAdapter(List<Report> reports, OnReportClick listener) {
        this(reports, listener, null);
    }

    public ReportAdapter(List<Report> reports, OnReportClick listener, OnVoteClick voteListener) {
        this.reports = reports;
        this.listener = listener;
        this.voteListener = voteListener;
    }

    public void setReports(List<Report> reports) {
        this.reports = reports;
        notifyDataSetChanged();
    }

    public void setVotingEnabled(boolean enabled) {
        if (enabled == votingEnabled) return;
        votingEnabled = enabled;
        notifyDataSetChanged();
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
        ReportUi.bindStatus(holder.status, report.status);

        int score = report.positiveVotes - report.negativeVotes;
        holder.voteCount.setText(String.valueOf(score));

        ReportUi.displayPhoto(holder.imagePhoto, report.photoUrl);

        holder.itemView.setOnClickListener(v -> listener.onClick(report));
        holder.commentsContainer.setOnClickListener(v -> listener.onClick(report));

        boolean showVoteButtons = voteListener != null && votingEnabled;
        holder.btnUpvote.setVisibility(showVoteButtons ? View.VISIBLE : View.GONE);
        holder.btnDownvote.setVisibility(showVoteButtons ? View.VISIBLE : View.GONE);
        if (showVoteButtons) {
            holder.btnUpvote.setOnClickListener(v -> voteListener.onVote(report, 1));
            holder.btnDownvote.setOnClickListener(v -> voteListener.onVote(report, -1));
        }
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
        TextView btnUpvote;
        TextView btnDownvote;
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
            imagePhoto = itemView.findViewById(R.id.imgReportPhoto);
        }
    }
}
