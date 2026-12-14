package com.docuflow.domain.enums;

public enum UserTier {
    PRO(1),
    FREE(2);

    private final int priority;

    UserTier(int priority) {
        this.priority = priority;
    }

    public int getPriority() {
        return priority;
    }
}
