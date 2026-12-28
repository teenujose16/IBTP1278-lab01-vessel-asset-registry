package com.vesselregistry.report;

import com.vesselregistry.domain.Equipment;
import com.vesselregistry.domain.ImoNumber;
import com.vesselregistry.domain.JobStatus;
import com.vesselregistry.domain.MaintenanceJob;
import com.vesselregistry.domain.Vessel;
import com.vesselregistry.exception.VesselNotFoundException;
import com.vesselregistry.io.FleetData;
import com.vesselregistry.repository.Repository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Stream-based analytical reports over vessel, equipment, and maintenance job repositories.
 *
 * <p>Cost reports exclude {@link JobStatus#CANCELLED} jobs and attribute job costs to the
 * {@link YearMonth} of the job's {@code scheduledDate}.
 */
public class FleetReportService {

    public static final int DRY_DOCK_INTERVAL_MONTHS = 30;

    private static final Comparator<ImoNumber> BY_IMO_VALUE = Comparator.comparing(ImoNumber::value);

    private final Repository<Vessel, ImoNumber> vesselRepository;
    private final Repository<Equipment, UUID> equipmentRepository;
    private final Repository<MaintenanceJob, UUID> maintenanceJobRepository;

    public FleetReportService(FleetData fleetData) {
        this(
                Objects.requireNonNull(fleetData, "fleetData must not be null").vessels(),
                fleetData.equipment(),
                fleetData.maintenanceJobs());
    }

    public FleetReportService(
            Repository<Vessel, ImoNumber> vesselRepository,
            Repository<Equipment, UUID> equipmentRepository,
            Repository<MaintenanceJob, UUID> maintenanceJobRepository) {
        this.vesselRepository = Objects.requireNonNull(vesselRepository, "vesselRepository must not be null");
        this.equipmentRepository = Objects.requireNonNull(equipmentRepository, "equipmentRepository must not be null");
        this.maintenanceJobRepository =
                Objects.requireNonNull(maintenanceJobRepository, "maintenanceJobRepository must not be null");
    }

    /**
     * Looks up a vessel by IMO number or throws the unchecked {@link VesselNotFoundException}.
     */
    public Vessel requireVessel(ImoNumber imoNumber) {
        Objects.requireNonNull(imoNumber, "imoNumber must not be null");
        return vesselRepository.findById(imoNumber)
                .orElseThrow(() -> new VesselNotFoundException(imoNumber));
    }

    /**
     * Returns non-terminal maintenance jobs for a specific vessel scheduled strictly before
     * {@code asOfDate}, throwing {@link VesselNotFoundException} if the vessel is not registered.
     */
    public List<MaintenanceJob> overdueJobsForVessel(ImoNumber imoNumber, LocalDate asOfDate) {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        requireVessel(imoNumber);
        return maintenanceJobRepository.findAll().stream()
                .filter(job -> job.getVesselImo().equals(imoNumber))
                .filter(job -> job.isOverdue(asOfDate))
                .sorted(Comparator.comparing(MaintenanceJob::getScheduledDate)
                        .thenComparing(MaintenanceJob::getId))
                .toList();
    }

    /**
     * Returns non-terminal maintenance jobs scheduled strictly before {@code asOfDate},
     * grouped by vessel IMO number.
     */
    public Map<ImoNumber, List<MaintenanceJob>> overdueJobsPerVessel(LocalDate asOfDate) {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        return maintenanceJobRepository.findAll().stream()
                .filter(job -> job.isOverdue(asOfDate))
                .sorted(Comparator.comparing(MaintenanceJob::getScheduledDate)
                        .thenComparing(MaintenanceJob::getId))
                .collect(Collectors.groupingBy(
                        MaintenanceJob::getVesselImo,
                        () -> new TreeMap<>(BY_IMO_VALUE),
                        Collectors.toUnmodifiableList()));
    }

    /**
     * Returns total non-cancelled maintenance cost grouped by vessel IMO number and month.
     */
    public Map<ImoNumber, Map<YearMonth, BigDecimal>> maintenanceCostByVesselAndMonth() {
        return maintenanceJobRepository.findAll().stream()
                .filter(job -> job.getStatus() != JobStatus.CANCELLED)
                .collect(Collectors.groupingBy(
                        MaintenanceJob::getVesselImo,
                        () -> new TreeMap<>(BY_IMO_VALUE),
                        Collectors.groupingBy(
                                job -> YearMonth.from(job.getScheduledDate()),
                                TreeMap::new,
                                Collectors.reducing(BigDecimal.ZERO, MaintenanceJob::getCost, BigDecimal::add))));
    }

    /**
     * Returns the top 5 costliest pieces of equipment across non-cancelled maintenance jobs.
     */
    public List<EquipmentCostSummary> top5CostliestEquipment() {
        return topCostliestEquipment(5);
    }

    /**
     * Returns up to {@code limit} costliest pieces of equipment ordered by total cost descending.
     */
    public List<EquipmentCostSummary> topCostliestEquipment(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be positive, got: " + limit);
        }
        Map<UUID, List<MaintenanceJob>> jobsByEquipment = maintenanceJobRepository.findAll().stream()
                .filter(job -> job.getStatus() != JobStatus.CANCELLED)
                .collect(Collectors.groupingBy(MaintenanceJob::getEquipmentId));

        return jobsByEquipment.entrySet().stream()
                .map(entry -> toCostSummary(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(EquipmentCostSummary::totalCost).reversed()
                        .thenComparing(EquipmentCostSummary::equipmentId))
                .limit(limit)
                .toList();
    }

    /**
     * Returns vessels whose last recorded dry-dock date is strictly more than 30 months before
     * {@code asOfDate}, ordered oldest dry-dock first.
     */
    public List<Vessel> vesselsDueForDryDock(LocalDate asOfDate) {
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        return vesselRepository.findAll().stream()
                .filter(vessel -> vessel.isDueForDryDock(asOfDate))
                .sorted(Comparator.comparing(
                        (Vessel vessel) -> vessel.getLastDryDockDate().orElseThrow())
                        .thenComparing(Vessel::getImoNumber, BY_IMO_VALUE))
                .toList();
    }

    private EquipmentCostSummary toCostSummary(UUID equipmentId, List<MaintenanceJob> jobs) {
        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new IllegalStateException(
                        "Equipment not found for maintenance jobs: " + equipmentId));
        ImoNumber vesselImo = jobs.getFirst().getVesselImo();
        BigDecimal totalCost = jobs.stream()
                .map(MaintenanceJob::getCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new EquipmentCostSummary(
                equipment.getId(),
                equipment.getName(),
                equipment.getSerialNumber(),
                vesselImo,
                totalCost);
    }
}
