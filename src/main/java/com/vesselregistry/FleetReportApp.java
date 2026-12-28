package com.vesselregistry;

import com.vesselregistry.domain.ImoNumber;
import com.vesselregistry.domain.MaintenanceJob;
import com.vesselregistry.domain.Vessel;
import com.vesselregistry.io.FleetCsvImporter;
import com.vesselregistry.io.FleetData;
import com.vesselregistry.io.FleetReportExporter;
import com.vesselregistry.report.EquipmentCostSummary;
import com.vesselregistry.report.FleetReportService;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * Console entrypoint that imports the synthetic fleet CSV and prints all Stream reports.
 */
public final class FleetReportApp {

    private static final String DEFAULT_RESOURCE = "/fleet-data.csv";

    private FleetReportApp() {
    }

    public static void main(String[] args) throws IOException {
        LocalDate asOfDate = args.length > 0 ? LocalDate.parse(args[0]) : LocalDate.now();
        Path exportDir = args.length > 1 ? Path.of(args[1]) : Path.of("target", "reports");
        FleetCsvImporter importer = new FleetCsvImporter();
        FleetData fleetData = importer.importFromClasspath(DEFAULT_RESOURCE);
        FleetReportService reports = new FleetReportService(fleetData);
        FleetReportExporter exporter = new FleetReportExporter(reports);

        Path jsonPath = exportDir.resolve("fleet-reports.json");
        Path csvPath = exportDir.resolve("fleet-reports.csv");
        var exportFuture = exporter.exportAllAsync(jsonPath, csvPath, asOfDate);

        System.out.printf("Imported %d vessels, %d equipment items, %d maintenance jobs (as of %s)%n%n",
                fleetData.vessels().count(),
                fleetData.equipment().count(),
                fleetData.maintenanceJobs().count(),
                asOfDate);

        System.out.println("=== 1. Overdue Jobs per Vessel ===");
        Map<ImoNumber, List<MaintenanceJob>> overdue = reports.overdueJobsPerVessel(asOfDate);
        overdue.forEach((imo, jobs) -> {
            String vesselName = reports.requireVessel(imo).getName();
            System.out.printf("  %s (%s): %d overdue%n", imo, vesselName, jobs.size());
            jobs.forEach(job -> System.out.printf("    - [%s] %s (%s)%n",
                    job.getScheduledDate(), job.getDescription(), job.getStatus()));
        });

        System.out.printf("%n=== 2. Maintenance Cost by Vessel and Month ===%n");
        Map<ImoNumber, Map<YearMonth, BigDecimal>> costByVesselMonth = reports.maintenanceCostByVesselAndMonth();
        costByVesselMonth.forEach((imo, monthlyTotals) -> {
            String vesselName = reports.requireVessel(imo).getName();
            System.out.printf("  %s (%s):%n", imo, vesselName);
            monthlyTotals.forEach((month, total) -> System.out.printf("    - %s: $%,.2f%n", month, total));
        });

        System.out.printf("%n=== 3. Top-5 Costliest Equipment ===%n");
        List<EquipmentCostSummary> top5 = reports.top5CostliestEquipment();
        for (int i = 0; i < top5.size(); i++) {
            EquipmentCostSummary item = top5.get(i);
            System.out.printf("  %d. %s (%s, %s): $%,.2f%n",
                    i + 1, item.equipmentName(), item.serialNumber(), item.vesselImo(), item.totalCost());
        }

        System.out.printf("%n=== 4. Vessels Due for Dry-Dock (> 30 Months) ===%n");
        List<Vessel> dueForDryDock = reports.vesselsDueForDryDock(asOfDate);
        dueForDryDock.forEach(vessel -> System.out.printf("  - %s (%s): last dry-dock %s%n",
                vessel.getImoNumber(),
                vessel.getName(),
                vessel.getLastDryDockDate().orElseThrow()));

        List<Path> exportedFiles = exportFuture.join();
        System.out.printf("%nExported reports asynchronously:%n");
        exportedFiles.forEach(path -> System.out.printf("  - %s%n", path));
    }
}
