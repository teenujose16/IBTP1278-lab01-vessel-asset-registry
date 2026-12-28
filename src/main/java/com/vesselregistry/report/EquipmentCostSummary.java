package com.vesselregistry.report;

import com.vesselregistry.domain.ImoNumber;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * Aggregated non-cancelled maintenance spend for a single piece of equipment.
 */
public record EquipmentCostSummary(
        UUID equipmentId,
        String equipmentName,
        String serialNumber,
        ImoNumber vesselImo,
        BigDecimal totalCost) {

    public EquipmentCostSummary {
        Objects.requireNonNull(equipmentId, "equipmentId must not be null");
        Objects.requireNonNull(equipmentName, "equipmentName must not be null");
        Objects.requireNonNull(serialNumber, "serialNumber must not be null");
        Objects.requireNonNull(vesselImo, "vesselImo must not be null");
        Objects.requireNonNull(totalCost, "totalCost must not be null");
    }
}
