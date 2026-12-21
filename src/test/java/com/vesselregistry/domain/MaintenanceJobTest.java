package com.vesselregistry.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MaintenanceJobTest {

    private static final ImoNumber VESSEL_IMO = new ImoNumber("9134270");
    private static final UUID EQUIPMENT_ID = UUID.randomUUID();

    @Test
    void completesFullValidLifecycle() {
        LocalDate scheduled = LocalDate.of(2026, 3, 1);
        LocalDate completed = LocalDate.of(2026, 3, 5);
        MaintenanceJob job = new MaintenanceJob(VESSEL_IMO, EQUIPMENT_ID, "Inspect main engine turbocharger", scheduled);

        assertEquals(JobStatus.SCHEDULED, job.getStatus());
        assertFalse(job.getStatus().isTerminal());
        assertTrue(job.getCompletedDate().isEmpty());

        job.start();
        assertEquals(JobStatus.IN_PROGRESS, job.getStatus());

        job.complete(completed);
        assertEquals(JobStatus.COMPLETED, job.getStatus());
        assertTrue(job.getStatus().isTerminal());
        assertEquals(completed, job.getCompletedDate().orElseThrow());
    }

    @Test
    void rejectsInvalidTransitions() {
        MaintenanceJob job = new MaintenanceJob(
                VESSEL_IMO, EQUIPMENT_ID, "Replace ballast valve", LocalDate.of(2026, 4, 10));

        assertThrows(IllegalStateException.class, () -> job.complete(LocalDate.of(2026, 4, 11)));

        job.cancel();
        assertEquals(JobStatus.CANCELLED, job.getStatus());
        assertTrue(job.getStatus().isTerminal());
        assertThrows(IllegalStateException.class, job::start);
    }

    @Test
    void enforcesCompletedDateConsistencyInConstructor() {
        UUID id = UUID.randomUUID();
        LocalDate date = LocalDate.of(2026, 5, 1);

        assertThrows(IllegalArgumentException.class, () -> new MaintenanceJob(
                id, VESSEL_IMO, EQUIPMENT_ID, "Overhaul pump", date, JobStatus.COMPLETED, null));

        assertThrows(IllegalArgumentException.class, () -> new MaintenanceJob(
                id, VESSEL_IMO, EQUIPMENT_ID, "Overhaul pump", date, JobStatus.SCHEDULED, date));
    }
}
