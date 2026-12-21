package com.vesselregistry.domain;

import java.util.Objects;

/**
 * Lifecycle states for a {@link MaintenanceJob}, including allowed state transitions.
 */
public enum JobStatus {
    SCHEDULED("Scheduled"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    private final String displayName;

    JobStatus(String displayName) {
        this.displayName = Objects.requireNonNull(displayName, "displayName must not be null");
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }

    public boolean canTransitionTo(JobStatus target) {
        Objects.requireNonNull(target, "target status must not be null");
        return switch (this) {
            case SCHEDULED -> target == IN_PROGRESS || target == CANCELLED;
            case IN_PROGRESS -> target == COMPLETED || target == CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }
}
