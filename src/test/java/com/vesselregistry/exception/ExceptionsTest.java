package com.vesselregistry.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.vesselregistry.domain.ImoNumber;
import com.vesselregistry.io.FleetCsvImporter;
import com.vesselregistry.io.FleetData;
import com.vesselregistry.report.FleetReportService;
import java.io.IOException;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ExceptionsTest {

    @Test
    void invalidImoNumberExceptionIsCheckedAndExposesOffendingValue() throws InvalidImoNumberException {
        ImoNumber valid = ImoNumber.parse("IMO 9074729");
        assertEquals("9074729", valid.value());

        InvalidImoNumberException ex = assertThrows(
                InvalidImoNumberException.class,
                () -> ImoNumber.parse("9800010"));

        assertEquals("9800010", ex.getInvalidValue());
        assertTrue(ex.getMessage().contains("check-digit"));
        assertFalse(RuntimeException.class.isAssignableFrom(InvalidImoNumberException.class));
    }

    @Test
    void vesselNotFoundExceptionIsUncheckedAndThrownForMissingVessel() throws IOException {
        FleetData fleetData = new FleetCsvImporter().importFromClasspath("/fleet-data.csv");
        FleetReportService reports = new FleetReportService(fleetData);
        ImoNumber missing = new ImoNumber("9074729");

        assertTrue(RuntimeException.class.isAssignableFrom(VesselNotFoundException.class));

        VesselNotFoundException lookupEx = assertThrows(
                VesselNotFoundException.class,
                () -> reports.requireVessel(missing));
        assertEquals(missing, lookupEx.getImoNumber());

        VesselNotFoundException overdueEx = assertThrows(
                VesselNotFoundException.class,
                () -> reports.overdueJobsForVessel(missing, LocalDate.of(2026, 12, 22)));
        assertEquals(missing, overdueEx.getImoNumber());
    }
}
