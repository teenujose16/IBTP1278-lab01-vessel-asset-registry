package com.vesselregistry.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.vesselregistry.report.FleetReportService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FleetReportExporterTest {

    private static final LocalDate AS_OF = LocalDate.of(2026, 12, 22);

    private FleetReportExporter exporter;

    @BeforeEach
    void setUp() throws IOException {
        FleetData fleetData = new FleetCsvImporter().importFromClasspath("/fleet-data.csv");
        exporter = new FleetReportExporter(new FleetReportService(fleetData));
    }

    @Test
    void exportsJsonAndCsvReportsAsynchronously(@TempDir Path tempDir) throws IOException {
        Path jsonPath = tempDir.resolve("nested/fleet-reports.json");
        Path csvPath = tempDir.resolve("nested/fleet-reports.csv");

        List<Path> exported = exporter.exportAllAsync(jsonPath, csvPath, AS_OF).join();

        assertEquals(List.of(jsonPath, csvPath), exported);
        assertTrue(Files.exists(jsonPath));
        assertTrue(Files.exists(csvPath));

        String json = Files.readString(jsonPath, StandardCharsets.UTF_8);
        assertTrue(json.startsWith("{\n"));
        assertTrue(json.contains("\"asOfDate\": \"2026-12-22\""));
        assertTrue(json.contains("\"overdueJobsPerVessel\""));
        assertTrue(json.contains("\"maintenanceCostByVesselAndMonth\""));
        assertTrue(json.contains("\"top5CostliestEquipment\""));
        assertTrue(json.contains("\"CL-EH-101\""));
        assertTrue(json.contains("\"vesselsDueForDryDock\""));
        assertTrue(json.contains("\"MV Beryl Tide\""));

        String csv = Files.readString(csvPath, StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("report_type,imo_number,vessel_name,period_or_date,reference_id,label,status_or_rank,amount\n"));
        assertTrue(csv.contains("OVERDUE_JOB,"));
        assertTrue(csv.contains("COST_BY_VESSEL_MONTH,"));
        assertTrue(csv.contains("TOP_EQUIPMENT,"));
        assertTrue(csv.contains("DRY_DOCK_DUE,"));
    }

    @Test
    void completesExceptionallyWhenOutputPathIsDirectory(@TempDir Path tempDir) {
        CompletionException ex = assertThrows(
                CompletionException.class,
                () -> exporter.exportReportsToJsonAsync(tempDir, AS_OF).join());

        assertInstanceOf(UncheckedIOException.class, ex.getCause());
    }
}
