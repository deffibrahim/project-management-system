package com.pms.model;

import java.sql.Timestamp;

public final class TaskActivity {
    private final String actorName, action, detail;
    private final Timestamp createdAt;
    public TaskActivity(String actorName, String action, String detail, Timestamp createdAt) {
        this.actorName = actorName; this.action = action; this.detail = detail; this.createdAt = createdAt;
    }
    public String getActorName() { return actorName; }
    public String getAction() { return action; }
    public String getDetail() { return detail; }
    public Timestamp getCreatedAt() { return createdAt; }
}
