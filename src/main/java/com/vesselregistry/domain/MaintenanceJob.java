package com.vesselregistry.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Represents a scheduled, active, or finished maintenance job for vessel equipment.
 */
public class MaintenanceJob {

    private final UUID id;
    private final ImoNumber vesselImo;
    private final UUID equipmentId;
    private final String description;
    private final LocalDate scheduledDate;
    private final BigDecimal cost;
    private JobStatus status;
    private LocalDate completedDate;

    public MaintenanceJob(
            ImoNumber vesselImo,
            UUID equipmentId,
            String description,
            LocalDate scheduledDate) {
        this(vesselImo, equipmentId, description, scheduledDate, BigDecimal.ZERO);
    }

    public MaintenanceJob(
            ImoNumber vesselImo,
            UUID equipmentId,
            String description,
            LocalDate scheduledDate,
            BigDecimal cost) {
        this(UUID.randomUUID(), vesselImo, equipmentId, description, scheduledDate, JobStatus.SCHEDULED, null, cost);
    }

    public MaintenanceJob(
            UUID id,
            ImoNumber vesselImo,
            UUID equipmentId,
            String description,
            LocalDate scheduledDate,
            JobStatus status,
            LocalDate completedDate) {
        this(id, vesselImo, equipmentId, description, scheduledDate, status, completedDate, BigDecimal.ZERO);
    }

    public MaintenanceJob(
            UUID id,
            ImoNumber vesselImo,
            UUID equipmentId,
            String description,
            LocalDate scheduledDate,
            JobStatus status,
            LocalDate completedDate,
            BigDecimal cost) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.vesselImo = Objects.requireNonNull(vesselImo, "vesselImo must not be null");
        this.equipmentId = Objects.requireNonNull(equipmentId, "equipmentId must not be null");
        this.description = requireNonBlank(description, "description");
        this.scheduledDate = Objects.requireNonNull(scheduledDate, "scheduledDate must not be null");
        this.status = Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(cost, "cost must not be null");
        if (cost.signum() < 0) {
            throw new IllegalArgumentException("cost must not be negative, got: " + cost);
        }
        this.cost = cost;
        if (status == JobStatus.COMPLETED && completedDate == null) {
            throw new IllegalArgumentException("completedDate must be provided when status is COMPLETED");
        }
        if (status != JobStatus.COMPLETED && completedDate != null) {
            throw new IllegalArgumentException("completedDate must be null unless status is COMPLETED");
        }
        this.completedDate = completedDate;
    }

    public UUID getId() {
        return id;
    }

    public ImoNumber getVesselImo() {
        return vesselImo;
    }

    public UUID getEquipmentId() {
        return equipmentId;
    }

    public String getDescription() {
        return description;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public BigDecimal getCost() {
        return cost;
    }

    public boolean isOverdue(LocalDate asOfDate) {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        return !status.isTerminal() && scheduledDate.isBefore(asOfDate);
    }

    public JobStatus getStatus() {
        return status;
    }

    public Optional<LocalDate> getCompletedDate() {
        return Optional.ofNullable(completedDate);
    }

    public void start() {
        transitionTo(JobStatus.IN_PROGRESS);
    }

    public void complete(LocalDate completionDate) {
        Objects.requireNonNull(completionDate, "completionDate must not be null");
        transitionTo(JobStatus.COMPLETED);
        this.completedDate = completionDate;
    }

    public void cancel() {
        transitionTo(JobStatus.CANCELLED);
    }

    private void transitionTo(JobStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new IllegalStateException(
                    "Cannot transition maintenance job %s from %s to %s".formatted(id, status, target));
        }
        this.status = target;
    }

    private static String requireNonBlank(String value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " must not be null");
        String trimmed = value.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return trimmed;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MaintenanceJob other)) {
            return false;
        }
        return id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return "MaintenanceJob{id=%s, vesselImo=%s, equipmentId=%s, status=%s, scheduledDate=%s, completedDate=%s, cost=%s}"
                .formatted(id, vesselImo, equipmentId, status, scheduledDate, completedDate, cost);
    }
}
