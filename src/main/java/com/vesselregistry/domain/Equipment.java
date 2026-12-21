package com.vesselregistry.domain;

import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Represents a piece of shipboard equipment installed on a vessel.
 */
public class Equipment {

    private final UUID id;
    private final String name;
    private final String serialNumber;
    private final String category;
    private final LocalDate installedDate;

    public Equipment(String name, String serialNumber, String category, LocalDate installedDate) {
        this(UUID.randomUUID(), name, serialNumber, category, installedDate);
    }

    public Equipment(
            UUID id,
            String name,
            String serialNumber,
            String category,
            LocalDate installedDate) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.name = requireNonBlank(name, "name");
        this.serialNumber = requireNonBlank(serialNumber, "serialNumber");
        this.category = requireNonBlank(category, "category");
        this.installedDate = Objects.requireNonNull(installedDate, "installedDate must not be null");
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSerialNumber() {
        return serialNumber;
    }

    public String getCategory() {
        return category;
    }

    public LocalDate getInstalledDate() {
        return installedDate;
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
        if (!(o instanceof Equipment other)) {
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
        return "Equipment{id=%s, name='%s', serialNumber='%s', category='%s', installedDate=%s}"
                .formatted(id, name, serialNumber, category, installedDate);
    }
}
