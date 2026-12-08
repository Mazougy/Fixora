package com.adamOmar.fixora.repositories;

import com.adamOmar.fixora.models.Comment;
import com.adamOmar.fixora.models.Report;

import java.util.List;

public interface ReportData {
    List<Report> getReports();
    List<Report> getReportsByAuthor(String authorId);
    List<Report> getReportsForAdmin();
    List<Report> getAllReportsForAdmin();
    List<Report> getCompletedReportsForTechnician(String technicianId);
    List<Report> getReportsForTechnician(String technicianId);
    Report getReport(String reportId);
    List<Comment> getComments(String reportId);
    void createReport(Report report);
    void addComment(String reportId, String uid, String name, String text);
    void deleteComment(String commentId);
    void deleteReport(String reportId);
    void vote(String reportId, String uid, String role, int value);
    void assignTechnician(String reportId, String technicianId);
    void rejectReport(String reportId);
    void technicianFinished(String reportId);
    void confirmResolution(String reportId);
    void reopenResolution(String reportId);
}
