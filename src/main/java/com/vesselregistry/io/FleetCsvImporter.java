package com.vesselregistry.io;

import com.vesselregistry.domain.BulkCarrier;
import com.vesselregistry.domain.Equipment;
import com.vesselregistry.domain.ImoNumber;
import com.vesselregistry.domain.JobStatus;
import com.vesselregistry.domain.MaintenanceJob;
import com.vesselregistry.domain.Tanker;
import com.vesselregistry.domain.Vessel;
import com.vesselregistry.domain.VesselType;
import com.vesselregistry.exception.InvalidImoNumberException;
import com.vesselregistry.exception.VesselNotFoundException;
import com.vesselregistry.repository.InMemoryRepository;
import com.vesselregistry.repository.Repository;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Imports a unified synthetic fleet CSV containing {@code VESSEL} and {@code JOB} rows
 * into typed {@link Repository} instances with strict field-level and cross-record validation.
 */
public class FleetCsvImporter {

    private static final List<String> EXPECTED_HEADER = List.of(
            "record_type",
            "imo_number",
            "vessel_name",
            "vessel_type",
            "dwt",
            "year_built",
            "last_dry_dock_date",
            "liquid_capacity_m3",
            "double_hull",
            "cargo_grade",
            "cargo_hold_count",
            "grain_capacity_m3",
            "geared",
            "job_id",
            "equipment_id",
            "equipment_name",
            "equipment_serial",
            "equipment_category",
            "equipment_installed_date",
            "job_description",
            "scheduled_date",
            "status",
            "completed_date",
            "cost");

    public FleetData importFromPath(Path csvPath) throws IOException {
        Objects.requireNonNull(csvPath, "csvPath must not be null");
        try (BufferedReader reader = Files.newBufferedReader(csvPath, StandardCharsets.UTF_8)) {
            return importFromReader(reader);
        }
    }

    public FleetData importFromClasspath(String resourcePath) throws IOException {
        Objects.requireNonNull(resourcePath, "resourcePath must not be null");
        String normalized = resourcePath.startsWith("/") ? resourcePath : "/" + resourcePath;
        try (InputStream stream = FleetCsvImporter.class.getResourceAsStream(normalized)) {
            if (stream == null) {
                throw new IOException("Classpath resource not found: " + normalized);
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                return importFromReader(reader);
            }
        }
    }

    public FleetData importFromReader(Reader reader) throws IOException {
        Objects.requireNonNull(reader, "reader must not be null");
        BufferedReader bufferedReader = reader instanceof BufferedReader br ? br : new BufferedReader(reader);

        List<String> errors = new ArrayList<>();
        List<IndexedRow> vesselRows = new ArrayList<>();
        List<IndexedRow> jobRows = new ArrayList<>();

        LineCounter lineCounter = new LineCounter();
        String headerLine = readNextDataLine(bufferedReader, lineCounter);
        if (headerLine == null) {
            throw new CsvValidationException(List.of("CSV file is empty or missing header row"));
        }
        List<String> header;
        try {
            header = parseCsvLine(headerLine);
        } catch (IllegalArgumentException ex) {
            throw new CsvValidationException(List.of("Line %d: %s".formatted(lineCounter.value, ex.getMessage())));
        }
        if (!EXPECTED_HEADER.equals(header)) {
            throw new CsvValidationException(List.of(
                    "Invalid header. Expected %s but got %s".formatted(EXPECTED_HEADER, header)));
        }

        String rawLine;
        while ((rawLine = bufferedReader.readLine()) != null) {
            lineCounter.value++;
            if (rawLine.isBlank() || rawLine.stripLeading().startsWith("#")) {
                continue;
            }
            List<String> fields;
            try {
                fields = parseCsvLine(rawLine);
            } catch (IllegalArgumentException ex) {
                errors.add("Line %d: %s".formatted(lineCounter.value, ex.getMessage()));
                continue;
            }
            if (fields.size() != EXPECTED_HEADER.size()) {
                errors.add("Line %d: expected %d columns, got %d"
                        .formatted(lineCounter.value, EXPECTED_HEADER.size(), fields.size()));
                continue;
            }
            String recordType = fields.get(0).strip().toUpperCase(Locale.ROOT);
            switch (recordType) {
                case "VESSEL" -> vesselRows.add(new IndexedRow(lineCounter.value, fields));
                case "JOB" -> jobRows.add(new IndexedRow(lineCounter.value, fields));
                default -> errors.add("Line %d: unknown record_type '%s' (expected VESSEL or JOB)"
                        .formatted(lineCounter.value, fields.get(0)));
            }
        }

        Repository<Vessel, ImoNumber> vesselRepo = new InMemoryRepository<>(Vessel::getImoNumber);
        Repository<Equipment, UUID> equipmentRepo = new InMemoryRepository<>(Equipment::getId);
        Repository<MaintenanceJob, UUID> jobRepo = new InMemoryRepository<>(MaintenanceJob::getId);
        Map<UUID, ImoNumber> equipmentOwner = new HashMap<>();

        for (IndexedRow row : vesselRows) {
            parseVesselRow(row, vesselRepo, errors);
        }
        for (IndexedRow row : jobRows) {
            parseJobRow(row, vesselRepo, equipmentRepo, jobRepo, equipmentOwner, errors);
        }

        if (!errors.isEmpty()) {
            throw new CsvValidationException(errors);
        }
        return new FleetData(vesselRepo, equipmentRepo, jobRepo);
    }

    private static void parseVesselRow(
            IndexedRow row,
            Repository<Vessel, ImoNumber> vesselRepo,
            List<String> errors) {
        int line = row.lineNumber();
        List<String> f = row.fields();
        try {
            ImoNumber imo = ImoNumber.parse(f.get(1));
            if (vesselRepo.existsById(imo)) {
                errors.add("Line %d: duplicate vessel IMO %s".formatted(line, imo));
                return;
            }
            String name = f.get(2);
            VesselType type = parseEnum(f.get(3), VesselType.class, "vessel_type");
            double dwt = parseDouble(f.get(4), "dwt");
            int yearBuilt = parseInt(f.get(5), "year_built");
            LocalDate lastDryDockDate = parseDate(f.get(6), "last_dry_dock_date");

            Vessel vessel = switch (type) {
                case TANKER -> new Tanker(
                        imo,
                        name,
                        dwt,
                        yearBuilt,
                        lastDryDockDate,
                        parseDouble(f.get(7), "liquid_capacity_m3"),
                        parseBooleanStrict(f.get(8), "double_hull"),
                        f.get(9));
                case BULK_CARRIER -> new BulkCarrier(
                        imo,
                        name,
                        dwt,
                        yearBuilt,
                        lastDryDockDate,
                        parseInt(f.get(10), "cargo_hold_count"),
                        parseDouble(f.get(11), "grain_capacity_m3"),
                        parseBooleanStrict(f.get(12), "geared"));
                default -> throw new IllegalArgumentException(
                        "Unsupported vessel_type for import: " + type);
            };
            vesselRepo.save(vessel);
        } catch (InvalidImoNumberException | IllegalArgumentException | DateTimeParseException ex) {
            errors.add("Line %d: %s".formatted(line, ex.getMessage()));
        }
    }

    private static void parseJobRow(
            IndexedRow row,
            Repository<Vessel, ImoNumber> vesselRepo,
            Repository<Equipment, UUID> equipmentRepo,
            Repository<MaintenanceJob, UUID> jobRepo,
            Map<UUID, ImoNumber> equipmentOwner,
            List<String> errors) {
        int line = row.lineNumber();
        List<String> f = row.fields();
        try {
            ImoNumber imo = ImoNumber.parse(f.get(1));
            Vessel vessel = vesselRepo.findById(imo)
                    .orElseThrow(() -> new VesselNotFoundException(
                            imo, "unknown vessel IMO %s referenced by maintenance job".formatted(imo)));

            UUID jobId = parseUuid(f.get(13), "job_id");
            if (jobRepo.existsById(jobId)) {
                errors.add("Line %d: duplicate job_id %s".formatted(line, jobId));
                return;
            }

            UUID equipmentId = parseUuid(f.get(14), "equipment_id");
            String eqName = f.get(15);
            String eqSerial = f.get(16);
            String eqCategory = f.get(17);
            LocalDate eqInstalled = parseDate(f.get(18), "equipment_installed_date");
            Equipment candidate = new Equipment(equipmentId, eqName, eqSerial, eqCategory, eqInstalled);

            ImoNumber existingOwner = equipmentOwner.get(equipmentId);
            if (existingOwner != null && !existingOwner.equals(imo)) {
                errors.add("Line %d: equipment_id %s is already assigned to vessel %s, cannot assign to %s"
                        .formatted(line, equipmentId, existingOwner, imo));
                return;
            }

            Equipment existingEquipment = equipmentRepo.findById(equipmentId).orElse(null);
            if (existingEquipment != null) {
                if (!sameEquipmentMetadata(existingEquipment, candidate)) {
                    errors.add("Line %d: inconsistent metadata for equipment_id %s"
                            .formatted(line, equipmentId));
                    return;
                }
            } else {
                equipmentRepo.save(candidate);
                equipmentOwner.put(equipmentId, imo);
                vessel.addEquipment(candidate);
            }

            String description = f.get(19);
            LocalDate scheduledDate = parseDate(f.get(20), "scheduled_date");
            JobStatus status = parseEnum(f.get(21), JobStatus.class, "status");
            String rawCompleted = f.get(22).strip();
            LocalDate completedDate = rawCompleted.isEmpty() ? null : parseDate(rawCompleted, "completed_date");
            BigDecimal cost = parseBigDecimal(f.get(23), "cost");

            MaintenanceJob job = new MaintenanceJob(
                    jobId, imo, equipmentId, description, scheduledDate, status, completedDate, cost);
            jobRepo.save(job);
        } catch (InvalidImoNumberException | VesselNotFoundException
                | IllegalArgumentException | DateTimeParseException ex) {
            errors.add("Line %d: %s".formatted(line, ex.getMessage()));
        }
    }

    private static boolean sameEquipmentMetadata(Equipment a, Equipment b) {
        return a.getName().equals(b.getName())
                && a.getSerialNumber().equals(b.getSerialNumber())
                && a.getCategory().equals(b.getCategory())
                && a.getInstalledDate().equals(b.getInstalledDate());
    }

    private static String readNextDataLine(BufferedReader reader, LineCounter counter) throws IOException {
        String line;
        while ((line = reader.readLine()) != null) {
            counter.value++;
            if (!line.isBlank() && !line.stripLeading().startsWith("#")) {
                return line;
            }
        }
        return null;
    }

    static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == ',') {
                    fields.add(current.toString());
                    current.setLength(0);
                } else {
                    current.append(ch);
                }
            }
        }
        if (inQuotes) {
            throw new IllegalArgumentException("Unterminated quoted CSV field");
        }
        fields.add(current.toString());
        return fields;
    }

    private static <E extends Enum<E>> E parseEnum(String raw, Class<E> enumType, String fieldName) {
        String trimmed = raw.strip().toUpperCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        try {
            return Enum.valueOf(enumType, trimmed);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "invalid %s '%s'".formatted(fieldName, raw));
        }
    }

    private static double parseDouble(String raw, String fieldName) {
        String trimmed = raw.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        try {
            return Double.parseDouble(trimmed);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("invalid number for %s: '%s'".formatted(fieldName, raw));
        }
    }

    private static int parseInt(String raw, String fieldName) {
        String trimmed = raw.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("invalid integer for %s: '%s'".formatted(fieldName, raw));
        }
    }

    private static boolean parseBooleanStrict(String raw, String fieldName) {
        String trimmed = raw.strip().toLowerCase(Locale.ROOT);
        if ("true".equals(trimmed)) {
            return true;
        }
        if ("false".equals(trimmed)) {
            return false;
        }
        throw new IllegalArgumentException("invalid boolean for %s: '%s' (expected true or false)".formatted(fieldName, raw));
    }

    private static LocalDate parseDate(String raw, String fieldName) {
        String trimmed = raw.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        try {
            return LocalDate.parse(trimmed);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("invalid ISO date for %s: '%s'".formatted(fieldName, raw));
        }
    }

    private static UUID parseUuid(String raw, String fieldName) {
        String trimmed = raw.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        try {
            return UUID.fromString(trimmed);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("invalid UUID for %s: '%s'".formatted(fieldName, raw));
        }
    }

    private static BigDecimal parseBigDecimal(String raw, String fieldName) {
        String trimmed = raw.strip();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        try {
            return new BigDecimal(trimmed);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("invalid decimal for %s: '%s'".formatted(fieldName, raw));
        }
    }

    private record IndexedRow(int lineNumber, List<String> fields) {
    }

    private static final class LineCounter {
        int value;
    }
}
