package com.adamOmar.fixora.models;

import java.util.Date;

public class Report {
    public String id;
    public String title;
    public String description;
    public String location;
    public String observedAt;
    public String photoUrl;
    public String authorId;
    public String authorName;
    public String authorRole;
    public String status;
    public String technicianId;
    public int positiveVotes;
    public int negativeVotes;
    public int currentUserVote;
    public Date createdAt;

    public Report() { }
}
