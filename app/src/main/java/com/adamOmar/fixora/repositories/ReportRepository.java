package com.adamOmar.fixora.repositories;

import com.adamOmar.fixora.models.Report;
import com.adamOmar.fixora.utils.Constants;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Transaction;
import java.util.HashMap;
import java.util.Map;

public class ReportRepository {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public Task<Void> createReport(Report report) {
        DocumentReference reportRef = db.collection(Constants.REPORTS).document();
        report.id = reportRef.getId();
        boolean isStudent = Constants.ROLE_STUDENT.equals(report.authorRole);
        report.status = isStudent ? Constants.PENDING_VALIDATION : Constants.SUBMITTED_TO_ADMIN;
        report.positiveVotes = isStudent ? 1 : 0; // vote positif initial de l'étudiant
        report.negativeVotes = 0;

        Map<String, Object> data = new HashMap<>();
        data.put("title", report.title);
        data.put("description", report.description);
        data.put("location", report.location);
        data.put("observedAt", report.observedAt);
        data.put("photoUrl", report.photoUrl != null ? report.photoUrl : "");
        data.put("authorId", report.authorId);
        data.put("authorName", report.authorName);
        data.put("authorRole", report.authorRole);
        data.put("status", report.status);
        data.put("technicianId", "");
        data.put("positiveVotes", report.positiveVotes);
        data.put("negativeVotes", 0);
        data.put("createdAt", FieldValue.serverTimestamp());

        return db.runTransaction(transaction -> {
            transaction.set(reportRef, data);
            if (isStudent) {
                DocumentReference voteRef = reportRef.collection(Constants.VOTES)
                        .document(report.authorId);
                Map<String, Object> vote = new HashMap<>();
                vote.put("value", 1);
                vote.put("voterRole", report.authorRole);
                transaction.set(voteRef, vote);
            }
            return null;
        });
    }

    // Un compte ne peut voter qu'une seule fois pour un signalement.
    public Task<Void> vote(String reportId, String uid, String role, int value) {
        if (value != 1 && value != -1) {
            throw new IllegalArgumentException("Le vote doit être 1 ou -1");
        }
        DocumentReference reportRef = db.collection(Constants.REPORTS).document(reportId);
        DocumentReference voteRef = reportRef.collection(Constants.VOTES).document(uid);
        return db.runTransaction(transaction -> {
            if (transaction.get(voteRef).exists()) {
                throw new IllegalStateException("Vous avez déjà voté pour ce signalement.");
            }
            com.google.firebase.firestore.DocumentSnapshot snapshot = transaction.get(reportRef);
            if (!snapshot.exists()) throw new IllegalStateException("Signalement introuvable.");
            long positive = snapshot.getLong("positiveVotes") == null ? 0 : snapshot.getLong("positiveVotes");
            long negative = snapshot.getLong("negativeVotes") == null ? 0 : snapshot.getLong("negativeVotes");
            positive += value == 1 ? 1 : 0;
            negative += value == -1 ? 1 : 0;

            Map<String, Object> voteData = new HashMap<>();
            voteData.put("value", value);
            voteData.put("voterRole", role);
            transaction.set(voteRef, voteData);

            Map<String, Object> updates = new HashMap<>();
            updates.put("positiveVotes", positive);
            updates.put("negativeVotes", negative);
            String status = snapshot.getString("status");
            if (value == 1 && Constants.PENDING_VALIDATION.equals(status) && positive >= 3) {
                updates.put("status", Constants.SUBMITTED_TO_ADMIN);
            }
            transaction.update(reportRef, updates);
            return null;
        });
    }

    public Task<Void> addComment(String reportId, String uid, String name, String text) {
        Map<String, Object> comment = new HashMap<>();
        comment.put("authorId", uid);
        comment.put("authorName", name);
        comment.put("text", text);
        comment.put("createdAt", FieldValue.serverTimestamp());
        return db.collection(Constants.REPORTS).document(reportId)
                .collection(Constants.COMMENTS).add(comment).continueWith(task -> {
                    if (!task.isSuccessful()) throw task.getException();
                    return null;
                });
    }

    public Task<Void> rejectReport(String reportId) {
        return db.collection(Constants.REPORTS).document(reportId)
                .update("status", Constants.REJECTED);
    }

    public Task<Void> assignTechnician(String reportId, String technicianUid) {
        String cleanUid = technicianUid.trim();
        return db.collection(Constants.USERS).document(cleanUid).get().continueWithTask(task -> {
            if (!task.isSuccessful()) throw task.getException();
            if (!task.getResult().exists() ||
                    !Constants.ROLE_TECHNICIAN.equals(task.getResult().getString("role"))) {
                throw new IllegalArgumentException("Cet UID ne correspond pas à un technicien.");
            }
            Map<String, Object> updates = new HashMap<>();
            updates.put("technicianId", cleanUid);
            updates.put("status", Constants.IN_PROGRESS);
            return db.collection(Constants.REPORTS).document(reportId).update(updates);
        });
    }

    public Task<Void> technicianFinished(String reportId) {
        return db.collection(Constants.REPORTS).document(reportId)
                .update("status", Constants.TO_CONFIRM);
    }

    public Task<Void> confirmResolution(String reportId) {
        return db.collection(Constants.REPORTS).document(reportId)
                .update("status", Constants.RESOLVED);
    }

    public Task<Void> verifyUser(String uid) {
        return db.collection(Constants.USERS).document(uid).update("verified", true);
    }
}
