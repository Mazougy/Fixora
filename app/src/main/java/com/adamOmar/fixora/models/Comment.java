package com.adamOmar.fixora.models;

import java.util.Date;

public class Comment {
    public String id;
    public String reportId;
    public String authorId;
    public String authorName;
    public String text;
    public Date createdAt;

    public Comment() { }

    public Comment(String id, String reportId, String authorId, String authorName, String text, Date createdAt) {
        this.id = id;
        this.reportId = reportId;
        this.authorId = authorId;
        this.authorName = authorName;
        this.text = text;
        this.createdAt = createdAt;
    }
}
