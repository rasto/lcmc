package lcmc.host.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.drbd.domain.BlockDevice;

@ExtendWith(MockitoExtension.class)
class HostBlockDevicesTest {
    @Mock
    private Host host;

    private HostBlockDevices hostBlockDevices;
    private BlockDevice sda;
    private BlockDevice sdb;
    private BlockDevice drbd0;

    @BeforeEach
    void setUp() {
        hostBlockDevices = new HostBlockDevices();
        sda = new BlockDevice(host, "/dev/sda");
        sdb = new BlockDevice(host, "/dev/sdb");
        drbd0 = new BlockDevice(host, "/dev/drbd0");
        drbd0.setDrbd(true);
    }

    @Test
    void blockDevicesShouldBeStoredInOrder() {
        hostBlockDevices.setBlockDevices(List.of(sda, sdb));

        assertThat(hostBlockDevices.getBlockDevices()).containsExactly(sda, sdb);
        assertThat(hostBlockDevices.getBlockDeviceByName("/dev/sdb")).contains(sdb);
        assertThat(hostBlockDevices.getBlockDeviceByName("/dev/sdc")).isEmpty();
    }

    @Test
    void missingBlockDevicesShouldBeRemoved() {
        hostBlockDevices.setBlockDevices(List.of(sda, sdb));

        hostBlockDevices.setBlockDevices(List.of(sdb));

        assertThat(hostBlockDevices.getBlockDevices()).containsExactly(sdb);
        assertThat(hostBlockDevices.getBlockDeviceByName("/dev/sda")).isEmpty();
    }

    @Test
    void returnedBlockDevicesShouldBeACopy() {
        hostBlockDevices.setBlockDevices(List.of(sda));

        hostBlockDevices.getBlockDevices().clear();

        assertThat(hostBlockDevices.getBlockDevices()).containsExactly(sda);
    }

    @Test
    void blockDeviceNamesShouldExcludeDrbdAndCrmDevices() {
        sdb.setUsedByCRM(true);
        hostBlockDevices.setBlockDevices(List.of(sda, sdb, drbd0));

        assertThat(hostBlockDevices.getBlockDevicesNames()).containsExactly("/dev/sda");
    }

    @Test
    void intersectionWithoutOtherDevicesShouldBeAllNames() {
        hostBlockDevices.setBlockDevices(List.of(sda, drbd0));

        assertThat(hostBlockDevices.getBlockDevicesNamesIntersection(Optional.empty())).contains(List.of("/dev/sda"));
    }

    @Test
    void intersectionShouldKeepOtherNonDrbdDevicesPresentHere() {
        hostBlockDevices.setBlockDevices(List.of(sda, sdb, drbd0));

        assertThat(hostBlockDevices.getBlockDevicesNamesIntersection(
                Optional.of(List.of("/dev/sdb", "/dev/drbd0", "/dev/sdx")))).contains(List.of("/dev/sdb"));
    }

    @Test
    void drbdStateShouldBeResetOnlyWhenDrbdStatusFailed() {
        drbd0.setConnectionState("Connected");
        hostBlockDevices.setBlockDevices(List.of(drbd0));

        hostBlockDevices.resetDrbdOnBlockDevices(true);
        assertThat(drbd0.getConnectionState()).isEqualTo("Connected");

        hostBlockDevices.resetDrbdOnBlockDevices(false);
        assertThat(drbd0.getConnectionState()).isNull();
    }

    @Test
    void diskSpaceShouldBeSetOnKnownDevices() {
        hostBlockDevices.setBlockDevices(List.of(sda));

        hostBlockDevices.setDiskSpace(Map.of("/dev/sda", "75", "/dev/unknown", "10"));

        assertThat(sda.getUsed()).isEqualTo(75);
    }
}
