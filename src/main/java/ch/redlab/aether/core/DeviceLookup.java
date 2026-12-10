package ch.redlab.aether.core;

import ch.redlab.aether.model.Device;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Read-only queries on the {@link DeviceRegistry} for the UI: find a device by id, filter the list
 * by name and get the current entry of a selected device before sending (its IP may have changed,
 * or it may have disappeared after 10 s without HELLO). Every call works on one snapshot.
 */
public class DeviceLookup {

    private final DeviceRegistry registry;

    public DeviceLookup(DeviceRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    /**
     * @return the device with this id, or empty if it is not (or no longer) in the list
     * @throws IllegalArgumentException if the id is null or blank
     */
    public Optional<Device> findById(String deviceId) {
        if (deviceId == null || deviceId.isBlank()) {
            throw new IllegalArgumentException("deviceId must not be blank");
        }
        return registry.snapshot().stream()
                .filter(d -> d.id().equals(deviceId))
                .findFirst();
    }

    /**
     * Devices whose name contains the query, ignoring case and surrounding spaces.
     *
     * @return all devices if the query is null or blank, sorted by name like the registry
     */
    public List<Device> search(String query) {
        List<Device> all = registry.snapshot();
        if (query == null || query.isBlank()) {
            return all;
        }
        String needle = query.strip().toLowerCase(Locale.ROOT);
        return all.stream()
                .filter(d -> d.name().toLowerCase(Locale.ROOT).contains(needle))
                .toList();
    }

    /**
     * Current entry of a device the user selected earlier, matched by id.
     *
     * @return the up-to-date device (e.g. with a new IP address), or empty if it is gone
     */
    public Optional<Device> refresh(Device selected) {
        Objects.requireNonNull(selected, "selected");
        return findById(selected.id());
    }
}
