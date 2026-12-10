package ch.redlab.aether.core;

import ch.redlab.aether.model.FileInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * M450 AB3, Aufgabe 3 – Noel Kohn.
 * Unit-Tests für {@link StorageCheck}. Die Festplatte ({@link DiskSpace}) wird mit Mockito gemockt,
 * damit «Disk voll» oder «Disk nicht lesbar» ohne echte volle Festplatte getestet werden kann.
 */
class NoelKohnUnitTest2 {

    private static final long MIB = 1024L * 1024;
    private static final long RESERVE = StorageCheck.RESERVE_BYTES;
    private static final Path FOLDER = Path.of("Documents", "Aether");

    private DiskSpace disk;
    private StorageCheck check;

    @BeforeEach
    void setUp() {
        disk = mock(DiskSpace.class);
        check = new StorageCheck(disk);
    }

    // ---------- Normalfall ----------

    @Test
    @DisplayName("Normalfall: 50-MB-Datei bei 1 GiB freiem Platz passt")
    void normalFileFits() throws IOException {
        when(disk.usableBytes(FOLDER)).thenReturn(1024 * MIB);

        assertTrue(check.hasRoomFor(FOLDER, 50 * MIB));
        assertEquals(0, check.missingBytes(FOLDER, 50 * MIB));
        verify(disk, times(2)).usableBytes(FOLDER);
    }

    // ---------- Grenzwerte ----------

    @ParameterizedTest(name = "frei = Reserve + {0} B, Datei = {1} B → fehlen {2} B")
    @CsvSource({
            // über der Reserve frei, Dateigrösse, fehlende Bytes
            "52428800, 52428800, 0",  // genau passend
            "52428799, 52428800, 1",  // 1 Byte zu wenig
            "0,        0,        0",  // leere Datei, genau die Reserve frei
            "-1,       0,        1",  // leere Datei, Reserve um 1 Byte unterschritten
    })
    @DisplayName("Grenzwerte um die Reserve")
    void boundariesAroundReserve(long freeAboveReserve, long fileSize, long expectedMissing) throws IOException {
        when(disk.usableBytes(FOLDER)).thenReturn(RESERVE + freeAboveReserve);

        assertEquals(expectedMissing, check.missingBytes(FOLDER, fileSize));
        assertEquals(expectedMissing == 0, check.hasRoomFor(FOLDER, fileSize));
    }

    @Test
    @DisplayName("Grenzwert: Disk komplett voll → es fehlt die ganze Reserve")
    void fullDisk() throws IOException {
        when(disk.usableBytes(FOLDER)).thenReturn(0L);

        assertEquals(RESERVE, check.missingBytes(FOLDER, 0));
    }

    @Test
    @DisplayName("Grenzwert: Long.MAX_VALUE als Dateigrösse läuft nicht über")
    void hugeFileDoesNotOverflow() throws IOException {
        when(disk.usableBytes(FOLDER)).thenReturn(0L);

        assertEquals(Long.MAX_VALUE, check.missingBytes(FOLDER, Long.MAX_VALUE));
        assertFalse(check.hasRoomFor(FOLDER, Long.MAX_VALUE));
    }

    @Test
    @DisplayName("Grenzwert: Datei über 4 GiB (grösser als int) wird korrekt gerechnet")
    void fileLargerThanInt() throws IOException {
        long fourGiBPlusOne = 4L * 1024 * MIB + 1;
        when(disk.usableBytes(FOLDER)).thenReturn(RESERVE + 4L * 1024 * MIB);

        assertEquals(1, check.missingBytes(FOLDER, fourGiBPlusOne));
    }

    // ---------- Fehlerwerte ----------

    @Test
    @DisplayName("Fehlerwert: negative Dateigrösse → IllegalArgumentException, Disk wird nicht gefragt")
    void negativeSizeIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> check.missingBytes(FOLDER, -1));
        verifyNoInteractions(disk);
    }

    @Test
    @DisplayName("Fehlerwert: Ordner null → NullPointerException, Disk wird nicht gefragt")
    void nullFolderIsRejected() {
        assertThrows(NullPointerException.class, () -> check.hasRoomFor(null, 10));
        verifyNoInteractions(disk);
    }

    @Test
    @DisplayName("Fehlerwert: Disk meldet negativen Platz → IOException")
    void negativeFreeSpaceIsAnError() throws IOException {
        when(disk.usableBytes(FOLDER)).thenReturn(-5L);

        assertThrows(IOException.class, () -> check.missingBytes(FOLDER, 10));
    }

    @Test
    @DisplayName("Ausnahme: Disk nicht lesbar → IOException wird weitergegeben")
    void diskErrorIsPassedOn() throws IOException {
        when(disk.usableBytes(FOLDER)).thenThrow(new IOException("USB-Stick entfernt"));

        IOException e = assertThrows(IOException.class, () -> check.hasRoomFor(FOLDER, 10));
        assertEquals("USB-Stick entfernt", e.getMessage());
    }

    // ---------- rejectReason ----------

    @Test
    @DisplayName("rejectReason: genug Platz → keine Ablehnung, Disk nur einmal gefragt")
    void acceptsWhenEnoughSpace() throws IOException {
        when(disk.usableBytes(FOLDER)).thenReturn(1024 * MIB);

        assertEquals(Optional.empty(), check.rejectReason(FOLDER, file(50 * MIB)));
        verify(disk, times(1)).usableBytes(FOLDER);
    }

    @Test
    @DisplayName("rejectReason: zu wenig Platz → NO_SPACE")
    void rejectsWhenTooSmall() throws IOException {
        when(disk.usableBytes(FOLDER)).thenReturn(RESERVE + 10 * MIB);

        assertEquals(Optional.of(StorageCheck.NO_SPACE), check.rejectReason(FOLDER, file(50 * MIB)));
    }

    @Test
    @DisplayName("rejectReason: Disk-Fehler → FOLDER_UNAVAILABLE statt Absturz")
    void rejectsWhenDiskFails() throws IOException {
        when(disk.usableBytes(FOLDER)).thenThrow(new IOException("Zugriff verweigert"));

        assertEquals(Optional.of(StorageCheck.FOLDER_UNAVAILABLE), check.rejectReason(FOLDER, file(1)));
    }

    @Test
    @DisplayName("Konstruktor: ohne DiskSpace → NullPointerException")
    void constructorNeedsDisk() {
        assertThrows(NullPointerException.class, () -> new StorageCheck(null));
    }

    private static FileInfo file(long size) {
        return new FileInfo("testdatei.bin", size, new byte[32]);
    }
}
