package com.vesselregistry.domain;

import java.time.LocalDate;

/**
 * Vessel designed to carry liquid cargoes in bulk.
 */
public class Tanker extends Vessel {

    private final double liquidCapacityCubicMeters;
    private final boolean doubleHull;
    private final String cargoGrade;

    public Tanker(
            ImoNumber imoNumber,
            String name,
            double deadweightTonnage,
            int yearBuilt,
            double liquidCapacityCubicMeters,
            boolean doubleHull,
            String cargoGrade) {
        this(imoNumber, name, deadweightTonnage, yearBuilt, null, liquidCapacityCubicMeters, doubleHull, cargoGrade);
    }

    public Tanker(
            ImoNumber imoNumber,
            String name,
            double deadweightTonnage,
            int yearBuilt,
            LocalDate lastDryDockDate,
            double liquidCapacityCubicMeters,
            boolean doubleHull,
            String cargoGrade) {
        super(imoNumber, name, VesselType.TANKER, deadweightTonnage, yearBuilt, lastDryDockDate);
        this.liquidCapacityCubicMeters = requirePositive(liquidCapacityCubicMeters, "liquidCapacityCubicMeters");
        this.doubleHull = doubleHull;
        this.cargoGrade = requireNonBlank(cargoGrade, "cargoGrade");
    }

    public double getLiquidCapacityCubicMeters() {
        return liquidCapacityCubicMeters;
    }

    public boolean isDoubleHull() {
        return doubleHull;
    }

    public String getCargoGrade() {
        return cargoGrade;
    }

    @Override
    public double getCargoVolumeCubicMeters() {
        return liquidCapacityCubicMeters;
    }

    @Override
    public String getCargoSpecification() {
        String hull = doubleHull ? "double-hull" : "single-hull";
        return "%.1f m3 %s tanker (%s)".formatted(liquidCapacityCubicMeters, hull, cargoGrade);
    }
}
