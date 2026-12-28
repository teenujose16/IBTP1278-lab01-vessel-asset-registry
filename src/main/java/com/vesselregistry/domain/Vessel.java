package com.vesselregistry.domain;

import java.time.LocalDate;
import java.time.Year;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Abstract base class for registered maritime vessels.
 *
 * <p>Equality and hashing are based on the vessel's unique {@link ImoNumber}.
 */
public abstract class Vessel {

    private static final int EARLIEST_BUILD_YEAR = 1800;

    private final ImoNumber imoNumber;
    private String name;
    private final VesselType vesselType;
    private final double deadweightTonnage;
    private final int yearBuilt;
    private LocalDate lastDryDockDate;
    private final List<Equipment> equipment = new ArrayList<>();

    protected Vessel(
            ImoNumber imoNumber,
            String name,
            VesselType vesselType,
            double deadweightTonnage,
            int yearBuilt) {
        this(imoNumber, name, vesselType, deadweightTonnage, yearBuilt, null);
    }

    protected Vessel(
            ImoNumber imoNumber,
            String name,
            VesselType vesselType,
            double deadweightTonnage,
            int yearBuilt,
            LocalDate lastDryDockDate) {
        this.imoNumber = Objects.requireNonNull(imoNumber, "imoNumber must not be null");
        this.name = requireNonBlank(name, "name");
        this.vesselType = Objects.requireNonNull(vesselType, "vesselType must not be null");
        this.deadweightTonnage = requirePositive(deadweightTonnage, "deadweightTonnage");
        int maxYear = Year.now().getValue() + 2;
        if (yearBuilt < EARLIEST_BUILD_YEAR || yearBuilt > maxYear) {
            throw new IllegalArgumentException(
                    "yearBuilt must be between %d and %d, got: %d".formatted(EARLIEST_BUILD_YEAR, maxYear, yearBuilt));
        }
        this.yearBuilt = yearBuilt;
        this.lastDryDockDate = lastDryDockDate;
    }

    public ImoNumber getImoNumber() {
        return imoNumber;
    }

    public String getName() {
        return name;
    }

    public void rename(String newName) {
        this.name = requireNonBlank(newName, "newName");
    }

    public VesselType getVesselType() {
        return vesselType;
    }

    public double getDeadweightTonnage() {
        return deadweightTonnage;
    }

    public int getYearBuilt() {
        return yearBuilt;
    }

    public Optional<LocalDate> getLastDryDockDate() {
        return Optional.ofNullable(lastDryDockDate);
    }

    public void recordDryDock(LocalDate dryDockDate) {
        this.lastDryDockDate = Objects.requireNonNull(dryDockDate, "dryDockDate must not be null");
    }

    /**
     * Returns {@code true} if the vessel has a recorded dry-dock date strictly more than
     * 30 months prior to {@code asOfDate}.
     */
    public boolean isDueForDryDock(LocalDate asOfDate) {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        return lastDryDockDate != null && lastDryDockDate.isBefore(asOfDate.minusMonths(30));
    }

    public List<Equipment> getEquipment() {
        return Collections.unmodifiableList(equipment);
    }

    public void addEquipment(Equipment item) {
        Objects.requireNonNull(item, "equipment item must not be null");
        if (findEquipmentById(item.getId()).isPresent()) {
            throw new IllegalArgumentException(
                    "Equipment with id %s is already installed on %s".formatted(item.getId(), imoNumber));
        }
        equipment.add(item);
    }

    public boolean removeEquipment(UUID equipmentId) {
        Objects.requireNonNull(equipmentId, "equipmentId must not be null");
        return equipment.removeIf(item -> item.getId().equals(equipmentId));
    }

    public Optional<Equipment> findEquipmentById(UUID equipmentId) {
        Objects.requireNonNull(equipmentId, "equipmentId must not be null");
        return equipment.stream()
                .filter(item -> item.getId().equals(equipmentId))
                .findFirst();
    }

    /**
     * Returns the vessel's primary volumetric cargo capacity in cubic meters.
     */
    public abstract double getCargoVolumeCubicMeters();

    /**
     * Returns a human-readable summary of the vessel's cargo configuration.
     */
    public abstract String getCargoSpecification();

    protected static String requireNonBlank(String value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " must not be null");
        String trimmed = value.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return trimmed;
    }

    protected static double requirePositive(double value, String fieldName) {
        if (!Double.isFinite(value) || value <= 0.0) {
            throw new IllegalArgumentException(fieldName + " must be a positive finite number, got: " + value);
        }
        return value;
    }

    @Override
    public final boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Vessel other)) {
            return false;
        }
        return imoNumber.equals(other.imoNumber);
    }

    @Override
    public final int hashCode() {
        return imoNumber.hashCode();
    }

    @Override
    public String toString() {
        return "%s{imoNumber=%s, name='%s', vesselType=%s, dwt=%.1f, yearBuilt=%d}"
                .formatted(getClass().getSimpleName(), imoNumber, name, vesselType, deadweightTonnage, yearBuilt);
    }
}
