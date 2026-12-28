package com.vesselregistry.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.vesselregistry.domain.ImoNumber;
import com.vesselregistry.domain.MaintenanceJob;
import com.vesselregistry.domain.Vessel;
import com.vesselregistry.io.FleetCsvImporter;
import com.vesselregistry.io.FleetData;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FleetReportServiceTest {

    private static final LocalDate AS_OF = LocalDate.of(2026, 12, 22);

    private FleetData fleetData;
    private FleetReportService reportService;

    @BeforeEach
    void setUp() throws IOException {
        fleetData = new FleetCsvImporter().importFromClasspath("/fleet-data.csv");
        reportService = new FleetReportService(fleetData);
    }

    @Test
    void reportsOverdueJobsPerVessel() {
        Map<ImoNumber, List<MaintenanceJob>> overdue = reportService.overdueJobsPerVessel(AS_OF);

        int totalOverdue = overdue.values().stream().mapToInt(List::size).sum();
        assertEquals(8, overdue.size());
        assertEquals(11, totalOverdue);
        assertTrue(overdue.values().stream()
                .flatMap(List::stream)
                .allMatch(job -> !job.getStatus().isTerminal() && job.getScheduledDate().isBefore(AS_OF)));
    }

    @Test
    void groupsMaintenanceCostByVesselAndMonthExcludingCancelledJobs() {
        Map<ImoNumber, Map<YearMonth, BigDecimal>> costs = reportService.maintenanceCostByVesselAndMonth();

        assertEquals(15, costs.size());

        // MV Aurora Crest (IMO 9800013): July 48500.00, Sept 18400.00, Oct 31200.00, Nov 26900.00, Dec 4600.00
        ImoNumber auroraImo = findImoByName("MV Aurora Crest");
        Map<YearMonth, BigDecimal> auroraCosts = costs.get(auroraImo);
        assertEquals(0, new BigDecimal("48500.00").compareTo(auroraCosts.get(YearMonth.of(2026, 7))));
        assertEquals(0, new BigDecimal("31200.00").compareTo(auroraCosts.get(YearMonth.of(2026, 10))));
        assertEquals(0, new BigDecimal("26900.00").compareTo(auroraCosts.get(YearMonth.of(2026, 11))));

        // MV Lumen Carrier (IMO 9800128): Dec job (4800.00) is CANCELLED so Dec must be absent
        ImoNumber lumenImo = findImoByName("MV Lumen Carrier");
        Map<YearMonth, BigDecimal> lumenCosts = costs.get(lumenImo);
        assertFalse(lumenCosts.containsKey(YearMonth.of(2026, 12)));
        assertEquals(0, new BigDecimal("15800.00").compareTo(lumenCosts.get(YearMonth.of(2026, 9))));
    }

    @Test
    void reportsTopFiveCostliestEquipmentInDescendingOrder() {
        List<EquipmentCostSummary> top5 = reportService.top5CostliestEquipment();

        assertEquals(5, top5.size());
        assertEquals("CL-EH-101", top5.get(0).serialNumber());
        assertEquals(0, new BigDecimal("104200.00").compareTo(top5.get(0).totalCost()));
        assertEquals("SS-GV-201", top5.get(1).serialNumber());
        assertEquals(0, new BigDecimal("84700.00").compareTo(top5.get(1).totalCost()));
        assertEquals("TC-AU-101", top5.get(2).serialNumber());
        assertEquals(0, new BigDecimal("79700.00").compareTo(top5.get(2).totalCost()));
        assertEquals("CP-EH-201", top5.get(3).serialNumber());
        assertEquals(0, new BigDecimal("49300.00").compareTo(top5.get(3).totalCost()));
        assertEquals("CP-AU-201", top5.get(4).serialNumber());
        assertEquals(0, new BigDecimal("45300.00").compareTo(top5.get(4).totalCost()));

        assertThrows(IllegalArgumentException.class, () -> reportService.topCostliestEquipment(0));
    }

    @Test
    void reportsVesselsDueForDryDockMoreThanThirtyMonths() {
        List<Vessel> due = reportService.vesselsDueForDryDock(AS_OF);

        assertEquals(5, due.size());
        assertEquals(List.of(
                "MV Aurora Crest",
                "MV Cobalt Mariner",
                "MV Ember Horizon",
                "MV Granite Voyager",
                "MV Beryl Tide"),
                due.stream().map(Vessel::getName).toList());

        // Exact 30-month boundary (2024-06-22) must NOT be included
        assertTrue(due.stream().noneMatch(v -> v.getName().equals("MV Ironwood Venture")));
    }

    private ImoNumber findImoByName(String name) {
        return fleetData.vessels().findAll().stream()
                .filter(v -> v.getName().equals(name))
                .map(Vessel::getImoNumber)
                .findFirst()
                .orElseThrow();
    }
}
