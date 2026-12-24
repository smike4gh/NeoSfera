package com.example.taskmanager.service;

/** Published when a task is assigned (created or reassigned) to a specific user. */
public class TaskAssignedEvent {

    private final Long assigneeId;
    private final Long taskId;
    private final Long taskNumber;
    private final String title;

    public TaskAssignedEvent(Long assigneeId, Long taskId, Long taskNumber, String title) {
        this.assigneeId = assigneeId;
        this.taskId = taskId;
        this.taskNumber = taskNumber;
        this.title = title;
    }

    public Long getAssigneeId() {
        return assigneeId;
    }

    public Long getTaskId() {
        return taskId;
    }

    public Long getTaskNumber() {
        return taskNumber;
    }

    public String getTitle() {
        return title;
    }
}
