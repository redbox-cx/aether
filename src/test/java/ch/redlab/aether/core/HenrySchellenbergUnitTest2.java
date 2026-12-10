package ch.redlab.aether.core;

import ch.redlab.aether.model.Device;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * M450 AB3, Aufgabe 3 – Henry R. Schellenberg.
 * Unit-Tests für {@link DeviceLookup}. Die {@link DeviceRegistry} wird mit Mockito gemockt, damit die
 * Geräteliste ohne Netzwerk und ohne HELLO-Nachrichten genau vorgegeben werden kann.
 */
class HenrySchellenbergUnitTest2 {

    private static final Instant NOW = Instant.parse("2026-12-10T13:30:00Z");

    private DeviceRegistry registry;
    private DeviceLookup lookup;

    private Device pcHenry;
    private Device laptopNoel;
    private Device bueroPc;

    @BeforeEach
    void setUp() throws UnknownHostException {
        registry = mock(DeviceRegistry.class);
        lookup = new DeviceLookup(registry);

        bueroPc = device("id-3", "Büro-PC", "192.168.1.30");
        laptopNoel = device("id-1", "Laptop-Noel", "192.168.1.21");
        pcHenry = device("id-2", "PC-Henry", "192.168.1.22");
        // Die echte Registry liefert die Liste nach Name sortiert, der Mock ebenso.
        when(registry.snapshot()).thenReturn(List.of(bueroPc, laptopNoel, pcHenry));
    }

    // ---------- findById ----------

    @Test
    @DisplayName("Normalfall: Gerät per ID finden")
    void findsDeviceById() {
        assertEquals(Optional.of(pcHenry), lookup.findById("id-2"));
    }

    @Test
    @DisplayName("Grenzfall: unbekannte ID → leer")
    void unknownIdIsEmpty() {
        assertEquals(Optional.empty(), lookup.findById("id-99"));
    }

    @Test
    @DisplayName("Grenzfall: leere Geräteliste («Keine Geräte gefunden») → leer")
    void emptyRegistry() {
        when(registry.snapshot()).thenReturn(List.of());

        assertEquals(Optional.empty(), lookup.findById("id-2"));
        assertTrue(lookup.search("pc").isEmpty());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    @DisplayName("Fehlerwert: ID null/leer → IllegalArgumentException, Registry wird nicht gefragt")
    void blankIdIsRejected(String id) {
        assertThrows(IllegalArgumentException.class, () -> lookup.findById(id));
        verifyNoInteractions(registry);
    }

    // ---------- search ----------

    @Test
    @DisplayName("Normalfall: Suche ignoriert Gross-/Kleinschreibung")
    void searchIgnoresCase() {
        assertEquals(List.of(bueroPc, pcHenry), lookup.search("pc"));
    }

    @Test
    @DisplayName("Grenzfall: Leerzeichen um den Suchbegriff werden entfernt")
    void searchStripsSpaces() {
        assertEquals(List.of(laptopNoel), lookup.search("  laptop  "));
    }

    @Test
    @DisplayName("Grenzfall: Umlaute werden gefunden (BÜRO findet Büro-PC)")
    void searchWithUmlaut() {
        assertEquals(List.of(bueroPc), lookup.search("BÜRO"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    @DisplayName("Grenzfall: leerer Suchbegriff → alle Geräte in Reihenfolge der Registry")
    void blankQueryReturnsAll(String query) {
        assertEquals(List.of(bueroPc, laptopNoel, pcHenry), lookup.search(query));
    }

    @Test
    @DisplayName("Kein Treffer → leere Liste, nicht null")
    void searchWithoutMatch() {
        assertEquals(List.of(), lookup.search("Drucker"));
    }

    @Test
    @DisplayName("Jede Suche arbeitet mit genau einem Snapshot und verändert die Registry nicht")
    void searchUsesOneSnapshotAndIsReadOnly() {
        lookup.search("pc");

        verify(registry, times(1)).snapshot();
        verify(registry, never()).seen(any(), any());
        verify(registry, never()).removeExpired();
    }

    // ---------- refresh ----------

    @Test
    @DisplayName("Normalfall: IP hat sich geändert (DHCP) → refresh liefert die neue Adresse")
    void refreshReturnsNewAddress() throws UnknownHostException {
        Device selectedEarlier = device("id-2", "PC-Henry", "192.168.1.22");
        Device moved = device("id-2", "PC-Henry", "192.168.1.50");
        when(registry.snapshot()).thenReturn(List.of(laptopNoel, moved));

        Optional<Device> current = lookup.refresh(selectedEarlier);

        assertEquals("192.168.1.50", current.orElseThrow().address().getHostAddress());
    }

    @Test
    @DisplayName("Ausnahme: Gerät ist nach 10 s ohne HELLO verschwunden → leer")
    void refreshOfVanishedDevice() {
        when(registry.snapshot()).thenReturn(List.of(laptopNoel));

        assertEquals(Optional.empty(), lookup.refresh(pcHenry));
    }

    @Test
    @DisplayName("Fehlerwert: refresh(null) → NullPointerException")
    void refreshNull() {
        assertThrows(NullPointerException.class, () -> lookup.refresh(null));
        verifyNoInteractions(registry);
    }

    private static Device device(String id, String name, String ip) throws UnknownHostException {
        return new Device(id, name, InetAddress.getByName(ip), 47801, NOW);
    }
}
