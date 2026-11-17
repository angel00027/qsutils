package org.qs.qsutils.scheduler.admin;

public class SchedAdminSession {

    public enum EditField {
        NEW_TASK_NAME,
        NEW_TASK_TYPE,
        TASK_TYPE,
        TASK_TIME,
        TASK_DAY,
        TASK_MONTH,
        TASK_DATE,
        TASK_DURATION,
        TASK_EVERY,
        TASK_RUN_ON_START,
        ACTION_CHOOSE_TYPE,
        ACTION_CONTENT,
        ACTIONS_REMOVE,
        START_ACTIONS_REMOVE,
        ANNOUNCE_ACTIONS_REMOVE,
        END_ACTIONS_REMOVE,
        ANNOUNCE_AT_ADD,
        ANNOUNCE_AT_REMOVE
    }

    private final String taskKey;
    private final EditField field;
    private final String actionListKey;
    private final String pendingType;

    public SchedAdminSession(String taskKey, EditField field) {
        this(taskKey, field, null, null);
    }

    public SchedAdminSession(String taskKey, EditField field, String actionListKey, String pendingType) {
        this.taskKey = taskKey;
        this.field = field;
        this.actionListKey = actionListKey;
        this.pendingType = pendingType;
    }

    public static SchedAdminSession wizard(String taskKey, String actionListKey) {
        return new SchedAdminSession(taskKey, EditField.ACTION_CHOOSE_TYPE, actionListKey, null);
    }

    public static SchedAdminSession actionContent(String taskKey, String actionListKey, String pendingType) {
        return new SchedAdminSession(taskKey, EditField.ACTION_CONTENT, actionListKey, pendingType);
    }

    public String getTaskKey() {
        return taskKey;
    }

    public EditField getField() {
        return field;
    }

    public String getActionListKey() {
        return actionListKey;
    }

    public String getPendingType() {
        return pendingType;
    }
}