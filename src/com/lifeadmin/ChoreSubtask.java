package com.lifeadmin;

public class ChoreSubtask {
    private final int id;
    private final int choreId;
    private final String title;
    private final boolean done;

    public ChoreSubtask(int id, int choreId, String title, boolean done) {
        this.id = id;
        this.choreId = choreId;
        this.title = title;
        this.done = done;
    }

    public int getId() { return id; }
    public int getChoreId() { return choreId; }
    public String getTitle() { return title; }
    public boolean isDone() { return done; }
}
