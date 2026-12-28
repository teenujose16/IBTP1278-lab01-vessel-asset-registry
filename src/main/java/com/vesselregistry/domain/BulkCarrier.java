package com.vesselregistry.domain;

import java.time.LocalDate;

/**
 * Vessel designed to transport unpackaged dry bulk cargo such as grain, ore, or coal.
 */
public class BulkCarrier extends Vessel {

    private final int cargoHoldCount;
    private final double grainCapacityCubicMeters;
    private final boolean geared;

    public BulkCarrier(
            ImoNumber imoNumber,
            String name,
            double deadweightTonnage,
            int yearBuilt,
            int cargoHoldCount,
            double grainCapacityCubicMeters,
            boolean geared) {
        this(imoNumber, name, deadweightTonnage, yearBuilt, null, cargoHoldCount, grainCapacityCubicMeters, geared);
    }

    public BulkCarrier(
            ImoNumber imoNumber,
            String name,
            double deadweightTonnage,
            int yearBuilt,
            LocalDate lastDryDockDate,
            int cargoHoldCount,
            double grainCapacityCubicMeters,
            boolean geared) {
        super(imoNumber, name, VesselType.BULK_CARRIER, deadweightTonnage, yearBuilt, lastDryDockDate);
        if (cargoHoldCount <= 0) {
            throw new IllegalArgumentException(
                    "cargoHoldCount must be positive, got: " + cargoHoldCount);
        }
        this.cargoHoldCount = cargoHoldCount;
        this.grainCapacityCubicMeters = requirePositive(grainCapacityCubicMeters, "grainCapacityCubicMeters");
        this.geared = geared;
    }

    public int getCargoHoldCount() {
        return cargoHoldCount;
    }

    public double getGrainCapacityCubicMeters() {
        return grainCapacityCubicMeters;
    }

    public boolean isGeared() {
        return geared;
    }

    @Override
    public double getCargoVolumeCubicMeters() {
        return grainCapacityCubicMeters;
    }

    @Override
    public String getCargoSpecification() {
        String cranes = geared ? "geared" : "gearless";
        return "%.1f m3 %s bulk carrier (%d holds)".formatted(grainCapacityCubicMeters, cranes, cargoHoldCount);
    }
}
