package com.vesselregistry.domain;

import java.util.Objects;

/**
 * Classification of vessels supported by the registry.
 */
public enum VesselType {
    TANKER("Tanker"),
    BULK_CARRIER("Bulk Carrier"),
    CONTAINER("Container Ship"),
    GENERAL_CARGO("General Cargo");

    private final String displayName;

    VesselType(String displayName) {
        this.displayName = Objects.requireNonNull(displayName, "displayName must not be null");
    }

    public String getDisplayName() {
        return displayName;
    }
}
