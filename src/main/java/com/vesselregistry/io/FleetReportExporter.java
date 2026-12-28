package com.vesselregistry.io;

import com.vesselregistry.domain.ImoNumber;
import com.vesselregistry.domain.MaintenanceJob;
import com.vesselregistry.domain.Vessel;
import com.vesselregistry.report.EquipmentCostSummary;
import com.vesselregistry.report.FleetReportService;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;

/**
 * Exports all fleet analytical reports to JSON and CSV files asynchronously using
 * {@link CompletableFuture} and try-with-resources file writers.
 */
public class FleetReportExporter {

    private final FleetReportService reportService;
    private final Executor executor;

    public FleetReportExporter(FleetReportService reportService) {
        this(reportService, ForkJoinPool.commonPool());
    }

    public FleetReportExporter(FleetReportService reportService, Executor executor) {
        this.reportService = Objects.requireNonNull(reportService, "reportService must not be null");
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
    }

    /**
     * Asynchronously exports all four fleet reports as a formatted JSON document.
     */
    public CompletableFuture<Path> exportReportsToJsonAsync(Path outputPath, LocalDate asOfDate) {
        Objects.requireNonNull(outputPath, "outputPath must not be null");
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        return CompletableFuture.supplyAsync(() -> {
            String json = buildJsonReport(asOfDate);
            writeUtf8(outputPath, json);
            return outputPath;
        }, executor);
    }

    /**
     * Asynchronously exports all four fleet reports as a unified CSV document.
     */
    public CompletableFuture<Path> exportReportsToCsvAsync(Path outputPath, LocalDate asOfDate) {
        Objects.requireNonNull(outputPath, "outputPath must not be null");
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        return CompletableFuture.supplyAsync(() -> {
            String csv = buildCsvReport(asOfDate);
            writeUtf8(outputPath, csv);
            return outputPath;
        }, executor);
    }

    /**
     * Runs JSON and CSV report exports concurrently and completes with both output paths.
     */
    public CompletableFuture<List<Path>> exportAllAsync(Path jsonPath, Path csvPath, LocalDate asOfDate) {
        CompletableFuture<Path> jsonFuture = exportReportsToJsonAsync(jsonPath, asOfDate);
        CompletableFuture<Path> csvFuture = exportReportsToCsvAsync(csvPath, asOfDate);
        return jsonFuture.thenCombine(csvFuture, List::of);
    }

    private String buildJsonReport(LocalDate asOfDate) {
        Map<ImoNumber, List<MaintenanceJob>> overdue = reportService.overdueJobsPerVessel(asOfDate);
        Map<ImoNumber, Map<YearMonth, BigDecimal>> costByVesselMonth =
                reportService.maintenanceCostByVesselAndMonth();
        List<EquipmentCostSummary> top5 = reportService.top5CostliestEquipment();
        List<Vessel> dueForDryDock = reportService.vesselsDueForDryDock(asOfDate);

        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"asOfDate\": ").append(jsonString(asOfDate.toString())).append(",\n");

        // 1. Overdue jobs per vessel
        sb.append("  \"overdueJobsPerVessel\": [\n");
        int overdueVesselIdx = 0;
        for (Map.Entry<ImoNumber, List<MaintenanceJob>> entry : overdue.entrySet()) {
            Vessel vessel = reportService.requireVessel(entry.getKey());
            sb.append("    {\n");
            sb.append("      \"imoNumber\": ").append(jsonString(vessel.getImoNumber().value())).append(",\n");
            sb.append("      \"vesselName\": ").append(jsonString(vessel.getName())).append(",\n");
            sb.append("      \"overdueCount\": ").append(entry.getValue().size()).append(",\n");
            sb.append("      \"jobs\": [\n");
            List<MaintenanceJob> jobs = entry.getValue();
            for (int j = 0; j < jobs.size(); j++) {
                MaintenanceJob job = jobs.get(j);
                sb.append("        {\n");
                sb.append("          \"jobId\": ").append(jsonString(job.getId().toString())).append(",\n");
                sb.append("          \"equipmentId\": ").append(jsonString(job.getEquipmentId().toString()))
                        .append(",\n");
                sb.append("          \"description\": ").append(jsonString(job.getDescription())).append(",\n");
                sb.append("          \"scheduledDate\": ").append(jsonString(job.getScheduledDate().toString()))
                        .append(",\n");
                sb.append("          \"status\": ").append(jsonString(job.getStatus().name())).append(",\n");
                sb.append("          \"cost\": ").append(job.getCost().toPlainString()).append("\n");
                sb.append("        }").append(j + 1 < jobs.size() ? "," : "").append("\n");
            }
            sb.append("      ]\n");
            sb.append("    }").append(++overdueVesselIdx < overdue.size() ? "," : "").append("\n");
        }
        sb.append("  ],\n");

        // 2. Maintenance cost by vessel and month
        sb.append("  \"maintenanceCostByVesselAndMonth\": [\n");
        int costVesselIdx = 0;
        for (Map.Entry<ImoNumber, Map<YearMonth, BigDecimal>> entry : costByVesselMonth.entrySet()) {
            Vessel vessel = reportService.requireVessel(entry.getKey());
            sb.append("    {\n");
            sb.append("      \"imoNumber\": ").append(jsonString(vessel.getImoNumber().value())).append(",\n");
            sb.append("      \"vesselName\": ").append(jsonString(vessel.getName())).append(",\n");
            sb.append("      \"monthlyTotals\": {\n");
            int monthIdx = 0;
            Map<YearMonth, BigDecimal> months = entry.getValue();
            for (Map.Entry<YearMonth, BigDecimal> monthEntry : months.entrySet()) {
                sb.append("        ").append(jsonString(monthEntry.getKey().toString())).append(": ")
                        .append(monthEntry.getValue().toPlainString())
                        .append(++monthIdx < months.size() ? "," : "").append("\n");
            }
            sb.append("      }\n");
            sb.append("    }").append(++costVesselIdx < costByVesselMonth.size() ? "," : "").append("\n");
        }
        sb.append("  ],\n");

        // 3. Top-5 costliest equipment
        sb.append("  \"top5CostliestEquipment\": [\n");
        for (int i = 0; i < top5.size(); i++) {
            EquipmentCostSummary item = top5.get(i);
            sb.append("    {\n");
            sb.append("      \"rank\": ").append(i + 1).append(",\n");
            sb.append("      \"equipmentId\": ").append(jsonString(item.equipmentId().toString())).append(",\n");
            sb.append("      \"equipmentName\": ").append(jsonString(item.equipmentName())).append(",\n");
            sb.append("      \"serialNumber\": ").append(jsonString(item.serialNumber())).append(",\n");
            sb.append("      \"imoNumber\": ").append(jsonString(item.vesselImo().value())).append(",\n");
            sb.append("      \"totalCost\": ").append(item.totalCost().toPlainString()).append("\n");
            sb.append("    }").append(i + 1 < top5.size() ? "," : "").append("\n");
        }
        sb.append("  ],\n");

        // 4. Vessels due for dry-dock
        sb.append("  \"vesselsDueForDryDock\": [\n");
        for (int i = 0; i < dueForDryDock.size(); i++) {
            Vessel vessel = dueForDryDock.get(i);
            sb.append("    {\n");
            sb.append("      \"imoNumber\": ").append(jsonString(vessel.getImoNumber().value())).append(",\n");
            sb.append("      \"vesselName\": ").append(jsonString(vessel.getName())).append(",\n");
            sb.append("      \"vesselType\": ").append(jsonString(vessel.getVesselType().name())).append(",\n");
            sb.append("      \"lastDryDockDate\": ")
                    .append(jsonString(vessel.getLastDryDockDate().orElseThrow().toString())).append("\n");
            sb.append("    }").append(i + 1 < dueForDryDock.size() ? "," : "").append("\n");
        }
        sb.append("  ]\n");
        sb.append("}\n");
        return sb.toString();
    }

    private String buildCsvReport(LocalDate asOfDate) {
        Map<ImoNumber, List<MaintenanceJob>> overdue = reportService.overdueJobsPerVessel(asOfDate);
        Map<ImoNumber, Map<YearMonth, BigDecimal>> costByVesselMonth =
                reportService.maintenanceCostByVesselAndMonth();
        List<EquipmentCostSummary> top5 = reportService.top5CostliestEquipment();
        List<Vessel> dueForDryDock = reportService.vesselsDueForDryDock(asOfDate);

        List<String> lines = new ArrayList<>();
        lines.add("report_type,imo_number,vessel_name,period_or_date,reference_id,label,status_or_rank,amount");

        overdue.forEach((imo, jobs) -> {
            Vessel vessel = reportService.requireVessel(imo);
            for (MaintenanceJob job : jobs) {
                lines.add(csvRow(
                        "OVERDUE_JOB",
                        imo.value(),
                        vessel.getName(),
                        job.getScheduledDate().toString(),
                        job.getId().toString(),
                        job.getDescription(),
                        job.getStatus().name(),
                        job.getCost().toPlainString()));
            }
        });

        costByVesselMonth.forEach((imo, monthlyTotals) -> {
            Vessel vessel = reportService.requireVessel(imo);
            monthlyTotals.forEach((month, total) -> lines.add(csvRow(
                    "COST_BY_VESSEL_MONTH",
                    imo.value(),
                    vessel.getName(),
                    month.toString(),
                    "",
                    "Monthly maintenance total",
                    "",
                    total.toPlainString())));
        });

        for (int i = 0; i < top5.size(); i++) {
            EquipmentCostSummary item = top5.get(i);
            Vessel vessel = reportService.requireVessel(item.vesselImo());
            lines.add(csvRow(
                    "TOP_EQUIPMENT",
                    item.vesselImo().value(),
                    vessel.getName(),
                    asOfDate.toString(),
                    item.equipmentId().toString(),
                    item.equipmentName() + " (" + item.serialNumber() + ")",
                    String.valueOf(i + 1),
                    item.totalCost().toPlainString()));
        }

        for (Vessel vessel : dueForDryDock) {
            lines.add(csvRow(
                    "DRY_DOCK_DUE",
                    vessel.getImoNumber().value(),
                    vessel.getName(),
                    vessel.getLastDryDockDate().orElseThrow().toString(),
                    "",
                    vessel.getVesselType().name(),
                    "DUE",
                    ""));
        }

        return String.join("\n", lines) + "\n";
    }

    private static void writeUtf8(Path outputPath, String content) {
        try {
            Path parent = outputPath.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (BufferedWriter writer = Files.newBufferedWriter(outputPath, StandardCharsets.UTF_8)) {
                writer.write(content);
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Failed to write report to " + outputPath, ex);
        }
    }

    private static String csvRow(String... columns) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < columns.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(csvEscape(columns[i]));
        }
        return sb.toString();
    }

    private static String csvEscape(String raw) {
        if (raw == null) {
            return "";
        }
        boolean needsQuotes = raw.indexOf(',') >= 0
                || raw.indexOf('"') >= 0
                || raw.indexOf('\n') >= 0
                || raw.indexOf('\r') >= 0;
        if (!needsQuotes) {
            return raw;
        }
        return "\"" + raw.replace("\"", "\"\"") + "\"";
    }

    private static String jsonString(String raw) {
        if (raw == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(raw.length() + 2);
        sb.append('"');
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (ch < 0x20) {
                        sb.append("\\u%04x".formatted((int) ch));
                    } else {
                        sb.append(ch);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
