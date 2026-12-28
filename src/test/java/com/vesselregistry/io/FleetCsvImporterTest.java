package com.vesselregistry.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.vesselregistry.domain.BulkCarrier;
import com.vesselregistry.domain.Tanker;
import com.vesselregistry.domain.Vessel;
import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.Test;

class FleetCsvImporterTest {

    private static final String HEADER =
            "record_type,imo_number,vessel_name,vessel_type,dwt,year_built,last_dry_dock_date,"
                    + "liquid_capacity_m3,double_hull,cargo_grade,cargo_hold_count,grain_capacity_m3,geared,"
                    + "job_id,equipment_id,equipment_name,equipment_serial,equipment_category,"
                    + "equipment_installed_date,job_description,scheduled_date,status,completed_date,cost";

    private final FleetCsvImporter importer = new FleetCsvImporter();

    @Test
    void importsSyntheticFleetCsvWithFifteenVesselsAndSixtyJobs() throws IOException {
        FleetData data = importer.importFromClasspath("/fleet-data.csv");

        assertEquals(15L, data.vessels().count());
        assertEquals(60L, data.maintenanceJobs().count());
        assertEquals(28L, data.equipment().count());

        List<Vessel> allVessels = data.vessels().findAll();
        long tankers = allVessels.stream().filter(Tanker.class::isInstance).count();
        long bulkCarriers = allVessels.stream().filter(BulkCarrier.class::isInstance).count();
        assertEquals(8L, tankers);
        assertEquals(7L, bulkCarriers);
        assertTrue(allVessels.stream().allMatch(v -> v.getLastDryDockDate().isPresent()));
        assertTrue(allVessels.stream().allMatch(v -> !v.getEquipment().isEmpty()));
    }

    @Test
    void collectsValidationErrorsAcrossMultipleInvalidRows() {
        String badCsv = String.join("\n",
                HEADER,
                "VESSEL,9800010,MV Bad CheckDigit,TANKER,50000,2020,2024-01-01,55000,true,Crude Oil,,,,,,,,,,,,,,",
                "VESSEL,9074729,MV Good One,TANKER,50000,2020,2024-01-01,55000,true,Crude Oil,,,,,,,,,,,,,,",
                "VESSEL,9074729,MV Duplicate Imo,TANKER,50000,2020,2024-01-01,55000,true,Crude Oil,,,,,,,,,,,,,,",
                "JOB,9319466,,,,,,,,,,,,20000000-0000-4000-8000-000000000001,"
                        + "10000000-0000-4000-8000-000000000001,Pump,P-1,Cargo,2020-01-01,"
                        + "Inspect pump,2026-08-01,COMPLETED,,-100.00");

        CsvValidationException ex = assertThrows(
                CsvValidationException.class,
                () -> importer.importFromReader(new StringReader(badCsv)));

        List<String> errors = ex.getErrors();
        assertEquals(3, errors.size());
        assertTrue(errors.stream().anyMatch(e -> e.contains("check-digit")));
        assertTrue(errors.stream().anyMatch(e -> e.contains("duplicate vessel IMO")));
        assertTrue(errors.stream().anyMatch(e -> e.contains("unknown vessel IMO")));
    }

    @Test
    void rejectsMismatchedHeader() {
        String badHeaderCsv = "record_type,imo_number\nVESSEL,9074729\n";
        CsvValidationException ex = assertThrows(
                CsvValidationException.class,
                () -> importer.importFromReader(new StringReader(badHeaderCsv)));

        assertEquals(1, ex.getErrors().size());
        assertTrue(ex.getErrors().getFirst().contains("Invalid header"));
    }

    @Test
    void rejectsInconsistentEquipmentMetadataAndNegativeCost() {
        String csv = String.join("\n",
                HEADER,
                "VESSEL,9074729,MV Alpha,TANKER,50000,2020,2024-01-01,55000,true,Crude Oil,,,,,,,,,,,,,,",
                "JOB,9074729,,,,,,,,,,,,20000000-0000-4000-8000-000000000001,"
                        + "10000000-0000-4000-8000-000000000001,Pump,P-1,Cargo,2020-01-01,"
                        + "First job,2026-08-01,SCHEDULED,,100.00",
                "JOB,9074729,,,,,,,,,,,,20000000-0000-4000-8000-000000000002,"
                        + "10000000-0000-4000-8000-000000000001,Different Name,P-1,Cargo,2020-01-01,"
                        + "Second job,2026-09-01,SCHEDULED,,200.00",
                "JOB,9074729,,,,,,,,,,,,20000000-0000-4000-8000-000000000003,"
                        + "10000000-0000-4000-8000-000000000002,Radar,R-1,Navigation,2020-01-01,"
                        + "Third job,2026-09-01,SCHEDULED,,-50.00");

        CsvValidationException ex = assertThrows(
                CsvValidationException.class,
                () -> importer.importFromReader(new StringReader(csv)));

        assertEquals(2, ex.getErrors().size());
        assertTrue(ex.getErrors().stream().anyMatch(e -> e.contains("inconsistent metadata")));
        assertTrue(ex.getErrors().stream().anyMatch(e -> e.contains("cost must not be negative")));
    }
}
