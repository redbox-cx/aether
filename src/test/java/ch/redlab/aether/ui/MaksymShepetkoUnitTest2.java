package ch.redlab.aether.ui;

import ch.redlab.aether.model.Direction;
import ch.redlab.aether.model.FileInfo;
import ch.redlab.aether.model.Transfer;
import ch.redlab.aether.model.TransferStatus;
import ch.redlab.aether.protocol.Message;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M450 AB3, Aufgabe 3 – Maksym Shepetko.
 * Unit-Tests für {@link TransferText} (Texte im Progress-Tab und in der Statusleiste).
 * Die Übertragung ({@link Transfer}) wird mit Mockito gemockt: So lässt sich jeder Zustand und jeder
 * Fortschritt direkt einstellen, ohne eine echte Übertragung durchlaufen zu müssen.
 */
class MaksymShepetkoUnitTest2 {

    private static final long MIB = 1024L * 1024;

    // ---------- title ----------

    @Test
    @DisplayName("Normalfall: Titel zeigt Richtung und Gegenseite")
    void titleShowsDirection() {
        assertEquals("To PC-Henry", TransferText.title(transfer(Direction.OUTGOING, TransferStatus.REQUESTED)));
        assertEquals("From PC-Henry", TransferText.title(transfer(Direction.INCOMING, TransferStatus.REQUESTED)));
    }

    @Test
    @DisplayName("Titel braucht den Status nicht")
    void titleDoesNotReadStatus() {
        Transfer transfer = transfer(Direction.OUTGOING, TransferStatus.RUNNING);

        TransferText.title(transfer);

        verify(transfer, never()).getStatus();
    }

    // ---------- detail ----------

    @Test
    @DisplayName("Normalfall: laufende Übertragung zeigt Prozent, Menge und Tempo")
    void runningTransfer() {
        Transfer transfer = transfer(Direction.OUTGOING, TransferStatus.RUNNING);
        when(transfer.getProgress()).thenReturn(0.25);
        when(transfer.getBytesTransferred()).thenReturn(MIB);

        assertEquals("25 % · 1.0 MiB of 4.0 MiB · 2.5 MiB/s", TransferText.detail(transfer, 2.5 * MIB));
    }

    @Test
    @DisplayName("Grenzwerte: Fortschritt 0 % und 100 %")
    void progressBoundaries() {
        Transfer start = transfer(Direction.INCOMING, TransferStatus.RUNNING);
        when(start.getProgress()).thenReturn(0.0);
        when(start.getBytesTransferred()).thenReturn(0L);
        assertEquals("0 % · 0 B of 4.0 MiB · 0 B/s", TransferText.detail(start, 0));

        Transfer end = transfer(Direction.INCOMING, TransferStatus.RUNNING);
        when(end.getProgress()).thenReturn(1.0);
        when(end.getBytesTransferred()).thenReturn(4 * MIB);
        assertEquals("100 % · 4.0 MiB of 4.0 MiB · 0 B/s", TransferText.detail(end, 0));
    }

    @Test
    @DisplayName("Ablehnung: Timeout nach 300 s und Ablehnung durch den Benutzer")
    void rejectedTexts() {
        Transfer timeout = transfer(Direction.OUTGOING, TransferStatus.REJECTED);
        when(timeout.getMessage()).thenReturn(Message.TransferReject.TIMEOUT);
        assertEquals("No answer in time", TransferText.detail(timeout, 0));

        Transfer declined = transfer(Direction.OUTGOING, TransferStatus.REJECTED);
        when(declined.getMessage()).thenReturn(Message.TransferReject.USER);
        assertEquals("PC-Henry declined", TransferText.detail(declined, 0));
    }

    @Test
    @DisplayName("Fehlerfall: Fehlercode wird angezeigt, ohne Code nur «Failed»")
    void failedTexts() {
        Transfer withCode = transfer(Direction.OUTGOING, TransferStatus.FAILED);
        when(withCode.getMessage()).thenReturn("DECRYPT_FAILED");
        assertEquals("Failed (DECRYPT_FAILED)", TransferText.detail(withCode, 0));

        Transfer withoutCode = transfer(Direction.OUTGOING, TransferStatus.FAILED);
        when(withoutCode.getMessage()).thenReturn(null);
        assertEquals("Failed", TransferText.detail(withoutCode, 0));
    }

    @Test
    @DisplayName("Abschluss: gesendet bzw. empfangen mit Dateigrösse")
    void completedTexts() {
        assertEquals("Sent · 4.0 MiB",
                TransferText.detail(transfer(Direction.OUTGOING, TransferStatus.COMPLETED), 0));
        assertEquals("Received · 4.0 MiB",
                TransferText.detail(transfer(Direction.INCOMING, TransferStatus.COMPLETED), 0));
    }

    // ---------- size ----------

    @ParameterizedTest(name = "{0} B → «{1}»")
    @CsvSource({
            "0,                   0 B",
            "1023,                1023 B",
            "1024,                1.0 KiB",
            "1536,                1.5 KiB",
            "1048575,             1.0 MiB",      // war vor der Korrektur «1024.0 KiB»
            "1048576,             1.0 MiB",
            "52428800,            50.0 MiB",     // Testdatei aus AB1
            "4294967297,          4.0 GiB",      // grösser als int
            "1099511627776,       1.0 TiB",
            "9223372036854775807, 8388608.0 TiB" // Long.MAX_VALUE: grösste Einheit bleibt TiB
    })
    @DisplayName("Grenzwerte der Grössenanzeige")
    void sizeBoundaries(long bytes, String expected) {
        assertEquals(expected, TransferText.size(bytes));
    }

    // ---------- speed ----------

    @ParameterizedTest(name = "{0} B/s → «{1}»")
    @CsvSource({
            "-100,    0 B/s",     // Fehlerwert: negatives Tempo wird als 0 angezeigt
            "0,       0 B/s",
            "850,     850 B/s",
            "1023.6,  1.0 KiB/s", // wird auf 1024 B gerundet
            "3250585.6, 3.1 MiB/s"
    })
    @DisplayName("Grenz- und Fehlerwerte der Geschwindigkeit")
    void speedValues(double bytesPerSecond, String expected) {
        assertEquals(expected, TransferText.speed(bytesPerSecond));
    }

    // ---------- activeSummary ----------

    @ParameterizedTest(name = "{0} → «{1}»")
    @CsvSource({
            "0,  No active transfers",
            "1,  1 active transfer",
            "2,  2 active transfers",
            "20, 20 active transfers" // Lasttest TF-08
    })
    @DisplayName("Statusleiste: Einzahl, Mehrzahl und keine Übertragung")
    void activeSummary(int active, String expected) {
        assertEquals(expected, TransferText.activeSummary(active));
    }

    /** Gemockte Übertragung von 4 MiB an bzw. von «PC-Henry». */
    private static Transfer transfer(Direction direction, TransferStatus status) {
        Transfer transfer = mock(Transfer.class);
        when(transfer.getDirection()).thenReturn(direction);
        when(transfer.getStatus()).thenReturn(status);
        when(transfer.getPeerName()).thenReturn("PC-Henry");
        when(transfer.getFile()).thenReturn(new FileInfo("bericht.pdf", 4 * MIB, new byte[32]));
        return transfer;
    }
}
