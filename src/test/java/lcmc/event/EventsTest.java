package lcmc.event;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.domain.Cluster;
import lcmc.cluster.domain.Network;
import lcmc.cluster.ui.resource.CommonBlockDevInfo;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.drbd.domain.BlockDevice;
import lcmc.drbd.domain.NetInterface;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
final class EventsTest {
    @Mock
    private Host host;
    @Mock
    private Cluster cluster;
    @Mock
    private BlockDevice blockDevice;

    @Test
    void blockDevicesChangedEventShouldCarryHostAndBlockDevices() {
        final List<BlockDevice> blockDevices = new ArrayList<>(List.of(blockDevice));

        final BlockDevicesChangedEvent event = new BlockDevicesChangedEvent(host, blockDevices);

        assertThat(event.getHost()).isSameAs(host);
        assertThat(event.getBlockDevices()).isSameAs(blockDevices);
    }

    @Test
    void hwBlockDevicesChangedEventShouldCarryHostAndBlockDevices() {
        final List<BlockDevice> blockDevices = new ArrayList<>(List.of(blockDevice));

        final HwBlockDevicesChangedEvent event = new HwBlockDevicesChangedEvent(host, blockDevices);

        assertThat(event.getHost()).isSameAs(host);
        assertThat(event.getBlockDevices()).isSameAs(blockDevices);
    }

    @Test
    void hwBlockDevicesDiskSpaceEventShouldCarryHostAndDiskSpaces() {
        final Map<String, String> diskSpaces = new HashMap<>(Map.of("/dev/sda1", "42"));

        final HwBlockDevicesDiskSpaceEvent event = new HwBlockDevicesDiskSpaceEvent(host, diskSpaces);

        assertThat(event.getHost()).isSameAs(host);
        assertThat(event.getDiskSpaces()).isSameAs(diskSpaces);
    }

    @Test
    void hwBridgesChangedEventShouldCarryHostAndBridges() {
        final List<Value> bridges = new ArrayList<>(List.of(new StringValue("br0")));

        final HwBridgesChangedEvent event = new HwBridgesChangedEvent(host, bridges);

        assertThat(event.getHost()).isSameAs(host);
        assertThat(event.getBridges()).isSameAs(bridges);
    }

    @Test
    void hwDrbdStatusChangedEventShouldCarryHostAndStatus() {
        final HwDrbdStatusChangedEvent okEvent = new HwDrbdStatusChangedEvent(host, true);
        final HwDrbdStatusChangedEvent failedEvent = new HwDrbdStatusChangedEvent(host, false);

        assertThat(okEvent.getHost()).isSameAs(host);
        assertThat(okEvent.isDrbdStatusOk()).isTrue();
        assertThat(failedEvent.isDrbdStatusOk()).isFalse();
    }

    @Test
    void fileSystemsChangedEventsShouldCarryHostAndFileSystems() {
        final Set<String> fileSystems = new TreeSet<>(Set.of("ext4", "xfs"));

        final FileSystemsChangedEvent event = new FileSystemsChangedEvent(host, fileSystems);
        final HwFileSystemsChangedEvent hwEvent = new HwFileSystemsChangedEvent(host, fileSystems);

        assertThat(event.getHost()).isSameAs(host);
        assertThat(event.getFileSystems()).isSameAs(fileSystems);
        assertThat(hwEvent.getHost()).isSameAs(host);
        assertThat(hwEvent.getFileSystems()).isSameAs(fileSystems);
    }

    @Test
    void hwMountPointsChangedEventShouldCarryHostAndMountPoints() {
        final Set<String> mountPoints = new TreeSet<>(Set.of("/mnt/a"));

        final HwMountPointsChangedEvent event = new HwMountPointsChangedEvent(host, mountPoints);

        assertThat(event.getHost()).isSameAs(host);
        assertThat(event.getMountPoints()).isSameAs(mountPoints);
    }

    @Test
    void netInterfacesChangedEventsShouldCarryHostAndInterfaces() {
        final List<NetInterface> netInterfaces = new ArrayList<>();

        final NetInterfacesChangedEvent event = new NetInterfacesChangedEvent(host, netInterfaces);
        final HwNetInterfacesChangedEvent hwEvent = new HwNetInterfacesChangedEvent(host, netInterfaces);

        assertThat(event.getHost()).isSameAs(host);
        assertThat(event.getNetInterfaces()).isSameAs(netInterfaces);
        assertThat(hwEvent.getHost()).isSameAs(host);
        assertThat(hwEvent.getNetInterfaces()).isSameAs(netInterfaces);
    }

    @Test
    void commonBlockDevicesChangedEventShouldCarryClusterAndViews() {
        final List<CommonBlockDevInfo> views = new ArrayList<>();

        final CommonBlockDevicesChangedEvent event = new CommonBlockDevicesChangedEvent(cluster, views);

        assertThat(event.getCluster()).isSameAs(cluster);
        assertThat(event.getCommonBlockDevViews()).isSameAs(views);
    }

    @Test
    void commonFileSystemsChangedEventShouldCarryClusterAndFileSystems() {
        final Set<String> fileSystems = new TreeSet<>(Set.of("ext3"));

        final CommonFileSystemsChangedEvent event = new CommonFileSystemsChangedEvent(cluster, fileSystems);

        assertThat(event.getCluster()).isSameAs(cluster);
        assertThat(event.getCommonFileSystems()).isSameAs(fileSystems);
    }

    @Test
    void commonMountPointsEventShouldCarryClusterAndMountPoints() {
        final Set<String> mountPoints = new TreeSet<>(Set.of("/srv"));

        final CommonMountPointsEvent event = new CommonMountPointsEvent(cluster, mountPoints);

        assertThat(event.getCluster()).isSameAs(cluster);
        assertThat(event.getCommonMountPoints()).isSameAs(mountPoints);
    }

    @Test
    void networkChangedEventShouldCarryClusterAndNetworks() {
        final List<Network> networks = new ArrayList<>();

        final NetworkChangedEvent event = new NetworkChangedEvent(cluster, networks);

        assertThat(event.getCluster()).isSameAs(cluster);
        assertThat(event.getCommonNetworks()).isSameAs(networks);
    }
}
