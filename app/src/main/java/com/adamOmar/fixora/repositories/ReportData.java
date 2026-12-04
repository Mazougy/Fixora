package com.adamOmar.fixora.repositories;

import com.adamOmar.fixora.models.Comment;
import com.adamOmar.fixora.models.Report;

import java.util.List;

/** Opérations sur les signalements utilisées par les écrans. */
public interface ReportData {
    List<Report> getReports() throws Exception;

    List<Report> getReportsByAuthor(String authorId) throws Exception;

    List<Report> getReportsForAdmin() throws Exception;

    List<Report> getReportsForTechnician(String technicianId) throws Exception;

    Report getReport(String reportId) throws Exception;

    List<Comment> getComments(String reportId) throws Exception;

    void createReport(Report report) throws Exception;

    void addComment(String reportId, String uid, String name, String text) throws Exception;

    void vote(String reportId, String uid, String role, int value) throws Exception;

    void assignTechnician(String reportId, String technicianId) throws Exception;

    void rejectReport(String reportId) throws Exception;

    void technicianFinished(String reportId) throws Exception;

    void confirmResolution(String reportId) throws Exception;
}
