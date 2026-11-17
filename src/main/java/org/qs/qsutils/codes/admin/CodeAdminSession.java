package org.qs.qsutils.codes.admin;

import java.util.List;

public class CodeAdminSession {

    public enum EditField {
        EVENT_NAME,
        ACTION_CHOOSE_TYPE,
        ACTION_CONTENT,
        ACTIONS_REMOVE,
        REUSABLE,
        MAX_USES,
        WEIGHT,
        INCLUDE_IN_ALL,
        ADD_CODE,
        REMOVE_CODE,
        NEW_EVENT_NAME,
        RESET_ALL_CONFIRM,
        RESET_EVENT_CONFIRM,
        CODE_MAX_USES,
        DELETE_EVENT_CONFIRM
    }

    private final String eventName;
    private final EditField field;
    private final int actionIndex;
    private final String pendingType;
    private final String pendingCode;

    public CodeAdminSession(String eventName, EditField field) {
        this(eventName, field, -1);
    }

    public CodeAdminSession(String eventName, EditField field, int actionIndex) {
        this(eventName, field, actionIndex, null);
    }

    public CodeAdminSession(String eventName, EditField field, int actionIndex, String pendingType) {
        this(eventName, field, actionIndex, pendingType, null);
    }

    public CodeAdminSession(String eventName, EditField field, int actionIndex, String pendingType, String pendingCode) {
        this.eventName = eventName;
        this.field = field;
        this.actionIndex = actionIndex;
        this.pendingType = pendingType;
        this.pendingCode = pendingCode;
    }

    public static CodeAdminSession wizard(String eventName, String pendingType) {
        return new CodeAdminSession(
                eventName,
                pendingType == null
                        ? EditField.ACTION_CHOOSE_TYPE
                        : EditField.ACTION_CONTENT,
                -1,
                pendingType
        );
    }

    public String getEventName() {
        return eventName;
    }

    public EditField getField() {
        return field;
    }

    public int getActionIndex() {
        return actionIndex;
    }

    public String getPendingType() {
        return pendingType;
    }

    public String getPendingCode() {
        return pendingCode;
    }
}
