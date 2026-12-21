package com.vesselregistry.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VesselTest {

    private static final ImoNumber TANKER_IMO = new ImoNumber("9074729");
    private static final ImoNumber BULK_IMO = new ImoNumber("9319466");

    @Test
    void tankerSetsTypeAndCargoSpecification() {
        Tanker tanker = new Tanker(TANKER_IMO, "MV Horizon", 115000.0, 2021, 128500.0, true, "Crude Oil");

        assertEquals(VesselType.TANKER, tanker.getVesselType());
        assertEquals(128500.0, tanker.getCargoVolumeCubicMeters());
        assertTrue(tanker.isDoubleHull());
        assertEquals("Crude Oil", tanker.getCargoGrade());
        assertTrue(tanker.getCargoSpecification().contains("double-hull tanker"));
        assertTrue(tanker.getCargoSpecification().contains("Crude Oil"));
    }

    @Test
    void bulkCarrierSetsTypeAndCargoSpecification() {
        BulkCarrier carrier = new BulkCarrier(BULK_IMO, "MV Atlas", 82000.0, 2019, 7, 97200.0, true);

        assertEquals(VesselType.BULK_CARRIER, carrier.getVesselType());
        assertEquals(97200.0, carrier.getCargoVolumeCubicMeters());
        assertEquals(7, carrier.getCargoHoldCount());
        assertTrue(carrier.isGeared());
        assertTrue(carrier.getCargoSpecification().contains("geared bulk carrier"));
        assertTrue(carrier.getCargoSpecification().contains("7 holds"));
    }

    @Test
    void polymorphismWorksAcrossVesselSubclasses() {
        List<Vessel> fleet = List.of(
                new Tanker(TANKER_IMO, "MV Horizon", 115000.0, 2021, 128500.0, true, "Refined Products"),
                new BulkCarrier(BULK_IMO, "MV Atlas", 82000.0, 2019, 7, 97200.0, false));

        double totalVolume = fleet.stream()
                .mapToDouble(Vessel::getCargoVolumeCubicMeters)
                .sum();

        assertEquals(225700.0, totalVolume, 0.001);
        assertEquals(VesselType.TANKER, fleet.get(0).getVesselType());
        assertEquals(VesselType.BULK_CARRIER, fleet.get(1).getVesselType());
    }

    @Test
    void managesEquipmentWithoutExposingMutableList() {
        Tanker tanker = new Tanker(TANKER_IMO, "MV Horizon", 115000.0, 2021, 128500.0, true, "Crude Oil");
        Equipment radar = new Equipment("X-Band Radar", "RAD-1001", "Navigation", LocalDate.of(2021, 5, 10));

        tanker.addEquipment(radar);

        assertEquals(1, tanker.getEquipment().size());
        assertTrue(tanker.findEquipmentById(radar.getId()).isPresent());
        assertThrows(UnsupportedOperationException.class, () -> tanker.getEquipment().clear());
        assertThrows(IllegalArgumentException.class, () -> tanker.addEquipment(radar));

        assertTrue(tanker.removeEquipment(radar.getId()));
        assertFalse(tanker.removeEquipment(UUID.randomUUID()));
        assertTrue(tanker.getEquipment().isEmpty());
    }

    @Test
    void equalityIsBasedOnImoNumber() {
        Vessel first = new Tanker(TANKER_IMO, "MV Horizon", 115000.0, 2021, 128500.0, true, "Crude Oil");
        Vessel second = new Tanker(TANKER_IMO, "MV Horizon II", 115000.0, 2021, 128500.0, true, "Crude Oil");

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @Test
    void rejectsInvalidVesselParameters() {
        assertThrows(IllegalArgumentException.class,
                () -> new Tanker(TANKER_IMO, "   ", 115000.0, 2021, 128500.0, true, "Crude Oil"));
        assertThrows(IllegalArgumentException.class,
                () -> new Tanker(TANKER_IMO, "MV Horizon", -1.0, 2021, 128500.0, true, "Crude Oil"));
        assertThrows(IllegalArgumentException.class,
                () -> new Tanker(TANKER_IMO, "MV Horizon", 115000.0, 1700, 128500.0, true, "Crude Oil"));
        assertThrows(IllegalArgumentException.class,
                () -> new BulkCarrier(BULK_IMO, "MV Atlas", 82000.0, 2019, 0, 97200.0, true));
    }

    @Test
    void renameUpdatesVesselName() {
        BulkCarrier carrier = new BulkCarrier(BULK_IMO, "MV Atlas", 82000.0, 2019, 7, 97200.0, true);
        carrier.rename("  MV Orion  ");
        assertEquals("MV Orion", carrier.getName());
        assertThrows(IllegalArgumentException.class, () -> carrier.rename(""));
    }
}
