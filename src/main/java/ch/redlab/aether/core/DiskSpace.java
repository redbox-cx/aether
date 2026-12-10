package ch.redlab.aether.core;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Free space on the disk of a folder. Separate interface so {@link StorageCheck} can be tested
 * with a mock instead of a real, almost full disk.
 */
@FunctionalInterface
public interface DiskSpace {

    /** Asks the operating system. If the folder does not exist yet, its nearest existing parent is used. */
    DiskSpace SYSTEM = folder -> {
        Path existing = folder.toAbsolutePath();
        while (existing != null && !Files.exists(existing)) {
            existing = existing.getParent();
        }
        if (existing == null) {
            throw new IOException("No existing parent folder for " + folder);
        }
        return Files.getFileStore(existing).getUsableSpace();
    };

    /**
     * @return bytes that can still be written into the folder
     * @throws IOException if the folder or its disk cannot be read
     */
    long usableBytes(Path folder) throws IOException;
}
