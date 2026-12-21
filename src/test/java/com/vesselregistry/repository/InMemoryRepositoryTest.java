package com.vesselregistry.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.vesselregistry.domain.BulkCarrier;
import com.vesselregistry.domain.Equipment;
import com.vesselregistry.domain.ImoNumber;
import com.vesselregistry.domain.MaintenanceJob;
import com.vesselregistry.domain.Tanker;
import com.vesselregistry.domain.Vessel;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InMemoryRepositoryTest {

    @Test
    void storesAndRetrievesVesselsByImoNumber() {
        Repository<Vessel, ImoNumber> vesselRepo = new InMemoryRepository<>(Vessel::getImoNumber);
        Tanker tanker = new Tanker(
                new ImoNumber("9074729"), "MV Horizon", 115000.0, 2021, 128500.0, true, "Crude Oil");
        BulkCarrier carrier = new BulkCarrier(
                new ImoNumber("9319466"), "MV Atlas", 82000.0, 2019, 7, 97200.0, true);

        vesselRepo.save(tanker);
        vesselRepo.save(carrier);

        assertEquals(2L, vesselRepo.count());
        assertTrue(vesselRepo.existsById(tanker.getImoNumber()));
        assertEquals(tanker, vesselRepo.findById(tanker.getImoNumber()).orElseThrow());
        assertTrue(vesselRepo.findById(new ImoNumber("9337626")).isEmpty());

        List<Vessel> all = vesselRepo.findAll();
        assertEquals(2, all.size());
        assertThrows(UnsupportedOperationException.class, all::clear);

        assertTrue(vesselRepo.deleteById(carrier.getImoNumber()));
        assertFalse(vesselRepo.deleteById(carrier.getImoNumber()));
        assertEquals(1L, vesselRepo.count());
    }

    @Test
    void updatesExistingEntityWhenSavedWithSameId() {
        Repository<Vessel, ImoNumber> vesselRepo = new InMemoryRepository<>(Vessel::getImoNumber);
        ImoNumber imo = new ImoNumber("9074729");
        Tanker original = new Tanker(imo, "MV Horizon", 115000.0, 2021, 128500.0, true, "Crude Oil");
        Tanker updated = new Tanker(imo, "MV Horizon Star", 115000.0, 2021, 128500.0, true, "Crude Oil");

        vesselRepo.save(original);
        vesselRepo.save(updated);

        assertEquals(1L, vesselRepo.count());
        assertEquals("MV Horizon Star", vesselRepo.findById(imo).orElseThrow().getName());
    }

    @Test
    void worksWithEquipmentAndMaintenanceJobs() {
        Repository<Equipment, UUID> equipmentRepo = new InMemoryRepository<>(Equipment::getId);
        Repository<MaintenanceJob, UUID> jobRepo = new InMemoryRepository<>(MaintenanceJob::getId);

        Equipment pump = new Equipment("Cargo Pump", "CP-204", "Cargo Handling", LocalDate.of(2022, 1, 15));
        equipmentRepo.save(pump);

        MaintenanceJob job = new MaintenanceJob(
                new ImoNumber("9134270"), pump.getId(), "Annual pressure test", LocalDate.of(2026, 6, 1));
        jobRepo.save(job);

        assertEquals(pump, equipmentRepo.findById(pump.getId()).orElseThrow());
        assertEquals(job, jobRepo.findById(job.getId()).orElseThrow());
    }

    @Test
    void rejectsNullArguments() {
        assertThrows(NullPointerException.class, () -> new InMemoryRepository<Vessel, ImoNumber>(null));

        Repository<Vessel, ImoNumber> repo = new InMemoryRepository<>(Vessel::getImoNumber);
        assertThrows(NullPointerException.class, () -> repo.save(null));
        assertThrows(NullPointerException.class, () -> repo.findById(null));
        assertThrows(NullPointerException.class, () -> repo.existsById(null));
        assertThrows(NullPointerException.class, () -> repo.deleteById(null));
    }
}
