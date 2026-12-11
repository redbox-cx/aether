package ch.redlab.aether.core;

import ch.redlab.aether.model.Device;
import ch.redlab.aether.network.UdpBroadcaster;
import ch.redlab.aether.protocol.Message;
import ch.redlab.aether.protocol.ProtocolConstants;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Device list (F-01): adding devices, 10 s timeout, ignoring the own HELLO. */
class DeviceRegistryTest {

    private static final InetAddress ADDRESS = InetAddress.getLoopbackAddress();

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-11T10:00:00Z"));
    private final DeviceRegistry registry = new DeviceRegistry(clock);

    @Test
    void addsNewDevice() {
        List<List<Device>> events = new ArrayList<>();
        registry.addListener(events::add);

        assertTrue(registry.seen(new Message.Hello("id-1", "Laptop", 47801), ADDRESS));

        List<Device> devices = registry.snapshot();
        assertEquals(1, devices.size());
        assertEquals("id-1", devices.getFirst().id());
        assertEquals("Laptop", devices.getFirst().name());
        assertEquals(ADDRESS, devices.getFirst().address());
        assertEquals(47801, devices.getFirst().tcpPort());
        assertEquals(clock.instant(), devices.getFirst().lastSeen());
        assertEquals(1, events.size());
    }

    @Test
    void repeatedHelloIsNotANewDevice() {
        List<List<Device>> events = new ArrayList<>();
        registry.addListener(events::add);
        Message.Hello hello = new Message.Hello("id-1", "Laptop", 47801);

        registry.seen(hello, ADDRESS);
        clock.advance(Duration.ofSeconds(2));

        assertFalse(registry.seen(hello, ADDRESS));
        assertEquals(1, registry.snapshot().size());
        assertEquals(1, events.size());
    }

    @Test
    void removesDeviceAfterTimeout() {
        registry.seen(new Message.Hello("id-1", "Laptop", 47801), ADDRESS);
        List<List<Device>> events = new ArrayList<>();
        registry.addListener(events::add);

        clock.advance(ProtocolConstants.DEVICE_TIMEOUT.minusMillis(1));
        registry.removeExpired();
        assertEquals(1, registry.snapshot().size());
        assertTrue(events.isEmpty());

        clock.advance(Duration.ofMillis(1));
        registry.removeExpired();
        assertTrue(registry.snapshot().isEmpty());
        assertEquals(List.of(List.of()), events);
    }

    @Test
    void helloResetsTimeout() {
        Message.Hello hello = new Message.Hello("id-1", "Laptop", 47801);
        registry.seen(hello, ADDRESS);

        clock.advance(Duration.ofSeconds(8));
        registry.seen(hello, ADDRESS);
        clock.advance(Duration.ofSeconds(8));
        registry.removeExpired();

        assertEquals(1, registry.snapshot().size());
    }

    @Test
    void sortsByNameIgnoringCase() {
        registry.seen(new Message.Hello("id-1", "desktop", 47801), ADDRESS);
        registry.seen(new Message.Hello("id-2", "Arbeitslaptop", 47801), ADDRESS);
        registry.seen(new Message.Hello("id-3", "Büro", 47801), ADDRESS);

        assertEquals(List.of("Arbeitslaptop", "Büro", "desktop"),
                registry.snapshot().stream().map(Device::name).toList());
    }

    @Test
    void ignoresOwnDevice() {
        Settings settings = new Settings("own-id", "Mein PC", Path.of("."));
        DiscoveryService discovery = new DiscoveryService(settings, new UdpBroadcaster(0), registry);

        discovery.handleHello(new Message.Hello("own-id", "Mein PC", 47801), new InetSocketAddress(ADDRESS, 47800));

        assertTrue(registry.snapshot().isEmpty());
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
