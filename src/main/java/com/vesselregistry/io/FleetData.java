package com.vesselregistry.io;

import com.vesselregistry.domain.Equipment;
import com.vesselregistry.domain.ImoNumber;
import com.vesselregistry.domain.MaintenanceJob;
import com.vesselregistry.domain.Vessel;
import com.vesselregistry.repository.Repository;
import java.util.Objects;
import java.util.UUID;

/**
 * Container for repositories populated by {@link FleetCsvImporter}.
 */
public record FleetData(
        Repository<Vessel, ImoNumber> vessels,
        Repository<Equipment, UUID> equipment,
        Repository<MaintenanceJob, UUID> maintenanceJobs) {

    public FleetData {
        Objects.requireNonNull(vessels, "vessels repository must not be null");
        Objects.requireNonNull(equipment, "equipment repository must not be null");
        Objects.requireNonNull(maintenanceJobs, "maintenanceJobs repository must not be null");
    }
}
