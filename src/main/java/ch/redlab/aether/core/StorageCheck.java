package ch.redlab.aether.core;

import ch.redlab.aether.model.FileInfo;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * Checks before an incoming transfer is accepted whether the download folder has enough free space
 * (Testkonzept AB1, error case "Zielordner hat zu wenig Speicherplatz"). A reserve always stays free,
 * so Aether never fills the disk up completely.
 */
public class StorageCheck {

    /** Kept free on the disk in any case. */
    public static final long RESERVE_BYTES = 16L * 1024 * 1024;

    /** Reject reason: the file does not fit. */
    public static final String NO_SPACE = "NO_SPACE";

    /** Reject reason: the free space of the folder could not be read. */
    public static final String FOLDER_UNAVAILABLE = "FOLDER_UNAVAILABLE";

    private final DiskSpace disk;

    public StorageCheck(DiskSpace disk) {
        this.disk = Objects.requireNonNull(disk, "disk");
    }

    /**
     * @return true if a file of {@code fileSize} bytes fits into the folder and the reserve stays free
     * @throws IllegalArgumentException if fileSize is negative
     * @throws IOException              if the free space cannot be read
     */
    public boolean hasRoomFor(Path folder, long fileSize) throws IOException {
        return missingBytes(folder, fileSize) == 0;
    }

    /**
     * @return how many bytes would have to be freed for the file to fit; 0 if it fits.
     *         Never negative, at most {@link Long#MAX_VALUE}.
     * @throws IllegalArgumentException if fileSize is negative
     * @throws IOException              if the free space cannot be read or is reported as negative
     */
    public long missingBytes(Path folder, long fileSize) throws IOException {
        Objects.requireNonNull(folder, "folder");
        if (fileSize < 0) {
            throw new IllegalArgumentException("fileSize must not be negative: " + fileSize);
        }
        long usable = disk.usableBytes(folder);
        if (usable < 0) {
            throw new IOException("Negative free space reported for " + folder);
        }
        long available = usable - RESERVE_BYTES; // negative if even the reserve is not free
        if (fileSize <= available) {
            return 0;
        }
        long missing = fileSize - available;
        // fileSize close to Long.MAX_VALUE minus a negative value overflows; cap it instead.
        return missing < 0 ? Long.MAX_VALUE : missing;
    }

    /**
     * Decides about an incoming request, asks the disk only once.
     *
     * @return empty if the file can be accepted, otherwise {@link #NO_SPACE} or {@link #FOLDER_UNAVAILABLE}
     */
    public Optional<String> rejectReason(Path folder, FileInfo file) {
        Objects.requireNonNull(file, "file");
        try {
            return hasRoomFor(folder, file.size()) ? Optional.empty() : Optional.of(NO_SPACE);
        } catch (IOException e) {
            return Optional.of(FOLDER_UNAVAILABLE);
        }
    }
}
