package lcmc.cluster.domain.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.google.common.eventbus.Subscribe;

import lcmc.ClusterEventBus;
import lcmc.HwEventBus;
import lcmc.cluster.domain.Cluster;
import lcmc.cluster.ui.resource.ClusterViewFactory;
import lcmc.cluster.ui.resource.CommonBlockDevInfo;
import lcmc.drbd.domain.BlockDevice;
import lcmc.event.BlockDevicesChangedEvent;
import lcmc.event.CommonBlockDevicesChangedEvent;
import lcmc.event.HwBlockDevicesChangedEvent;
import lcmc.event.HwBlockDevicesDiskSpaceEvent;
import lcmc.event.HwDrbdStatusChangedEvent;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class BlockDeviceServiceTest {
    @Mock
    private ClusterViewFactory clusterViewFactory;
    @Mock
    private Host host1;
    @Mock
    private Host host2;

    private final HwEventBus hwEventBus = new HwEventBus();
    private final ClusterEventBus clusterEventBus = new ClusterEventBus();
    private final List<Object> clusterEvents = new ArrayList<>();
    private BlockDeviceService blockDeviceService;
    private Cluster cluster;

    @BeforeEach
    void setUp() {
        blockDeviceService = new BlockDeviceService(hwEventBus, clusterEventBus, clusterViewFactory);
        clusterEventBus.register(new Object() {
            @Subscribe
            public void record(final Object event) {
                clusterEvents.add(event);
            }
        });
        cluster = new Cluster(null, null, null);
    }

    @Test
    void blockDevicesChangedShouldStoreDevicesAndNotifyCluster() {
        final BlockDevice sda = new BlockDevice(host1, "/dev/sda");
        final BlockDevice sdb = new BlockDevice(host1, "/dev/sdb");

        blockDeviceService.blockDevicesChanged(new HwBlockDevicesChangedEvent(host1, List.of(sda, sdb)));

        assertThat(blockDeviceService.getBlockDevices(host1)).containsExactly(sda, sdb);
        assertThat(blockDeviceService.getBlockDeviceByName(host1, "/dev/sdb")).containsSame(sdb);
        assertThat(blockDeviceService.getBlockDeviceByName(host1, "/dev/sdx")).isEmpty();
        final List<BlockDevicesChangedEvent> events = eventsOfType(BlockDevicesChangedEvent.class);
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getHost()).isSameAs(host1);
        assertThat(events.get(0).getBlockDevices()).containsExactly(sda, sdb);
        assertThat(eventsOfType(CommonBlockDevicesChangedEvent.class)).isEmpty();
        verifyNoInteractions(clusterViewFactory);
    }

    @Test
    void blockDevicesChangedShouldDropDevicesThatDisappeared() {
        final BlockDevice sda = new BlockDevice(host1, "/dev/sda");
        final BlockDevice sdb = new BlockDevice(host1, "/dev/sdb");
        blockDeviceService.blockDevicesChanged(new HwBlockDevicesChangedEvent(host1, List.of(sda, sdb)));

        blockDeviceService.blockDevicesChanged(new HwBlockDevicesChangedEvent(host1, List.of(sdb)));

        assertThat(blockDeviceService.getBlockDevices(host1)).containsExactly(sdb);
        assertThat(blockDeviceService.getBlockDeviceByName(host1, "/dev/sda")).isEmpty();
    }

    @Test
    void queriesForUnknownHostShouldReturnEmptyResults() {
        assertThat(blockDeviceService.getBlockDevices(host1)).isEmpty();
        assertThat(blockDeviceService.getBlockDeviceByName(host1, "/dev/sda")).isEmpty();
    }

    @Test
    void commonBlockDevicesShouldExcludeDevicesMissingOrUsedByDrbdOnAnyHost() {
        givenClusterHosts();
        when(clusterViewFactory.createCommonBlockDevView(eq(cluster), anyString()))
                .thenAnswer(invocation -> mock(CommonBlockDevInfo.class));
        final BlockDevice host1Drbd = new BlockDevice(host1, "/dev/sdc");
        host1Drbd.setDrbd(true);
        final BlockDevice host2Drbd = new BlockDevice(host2, "/dev/sdb");
        host2Drbd.setDrbd(true);
        final BlockDevice host1UsedByCrm = new BlockDevice(host1, "/dev/sdd");
        host1UsedByCrm.setUsedByCRM(true);

        blockDeviceService.blockDevicesChanged(new HwBlockDevicesChangedEvent(host1, List.of(
                new BlockDevice(host1, "/dev/sda"), new BlockDevice(host1, "/dev/sdb"), host1Drbd, host1UsedByCrm,
                new BlockDevice(host1, "/dev/sde"))));
        blockDeviceService.blockDevicesChanged(new HwBlockDevicesChangedEvent(host2, List.of(
                new BlockDevice(host2, "/dev/sda"), host2Drbd, new BlockDevice(host2, "/dev/sdc"),
                new BlockDevice(host2, "/dev/sdd"))));

        verify(clusterViewFactory, times(2)).createCommonBlockDevView(cluster, "/dev/sda");
        verify(clusterViewFactory).createCommonBlockDevView(cluster, "/dev/sdb");
        verify(clusterViewFactory).createCommonBlockDevView(cluster, "/dev/sde");
        assertThat(blockDeviceService.getCommonBlockDevViews()).hasSize(1);
        final List<CommonBlockDevicesChangedEvent> events = eventsOfType(CommonBlockDevicesChangedEvent.class);
        assertThat(events).hasSize(2);
        assertThat(events.get(1).getCluster()).isSameAs(cluster);
        assertThat(events.get(1).getCommonBlockDevViews())
                .containsExactlyElementsOf(blockDeviceService.getCommonBlockDevViews());
    }

    @Test
    void unchangedCommonBlockDevicesShouldNotRecreateViews() {
        givenClusterHosts();
        when(clusterViewFactory.createCommonBlockDevView(eq(cluster), anyString()))
                .thenAnswer(invocation -> mock(CommonBlockDevInfo.class));
        blockDeviceService.blockDevicesChanged(new HwBlockDevicesChangedEvent(host1, List.of(
                new BlockDevice(host1, "/dev/sda"))));
        blockDeviceService.blockDevicesChanged(new HwBlockDevicesChangedEvent(host2, List.of(
                new BlockDevice(host2, "/dev/sda"))));

        blockDeviceService.blockDevicesChanged(new HwBlockDevicesChangedEvent(host2, List.of(
                new BlockDevice(host2, "/dev/sda"))));

        verify(clusterViewFactory, times(1)).createCommonBlockDevView(cluster, "/dev/sda");
        assertThat(eventsOfType(CommonBlockDevicesChangedEvent.class)).hasSize(1);
    }

    @Test
    void failedDrbdStatusShouldResetDrbdStateOfDevices() {
        final BlockDevice sda = new BlockDevice(host1, "/dev/sda");
        sda.setNodeState("Primary");
        blockDeviceService.blockDevicesChanged(new HwBlockDevicesChangedEvent(host1, List.of(sda)));
        clusterEvents.clear();

        blockDeviceService.drbdStatusChanged(new HwDrbdStatusChangedEvent(host1, false));

        assertThat(sda.getNodeState()).isNull();
        assertThat(eventsOfType(BlockDevicesChangedEvent.class)).hasSize(1);
    }

    @Test
    void successfulDrbdStatusShouldKeepDrbdStateOfDevices() {
        final BlockDevice sda = new BlockDevice(host1, "/dev/sda");
        sda.setNodeState("Primary");
        blockDeviceService.blockDevicesChanged(new HwBlockDevicesChangedEvent(host1, List.of(sda)));
        clusterEvents.clear();

        blockDeviceService.drbdStatusChanged(new HwDrbdStatusChangedEvent(host1, true));

        assertThat(sda.getNodeState()).isEqualTo("Primary");
        assertThat(eventsOfType(BlockDevicesChangedEvent.class)).hasSize(1);
    }

    @Test
    void drbdStatusOfUnknownHostShouldBeIgnored() {
        blockDeviceService.drbdStatusChanged(new HwDrbdStatusChangedEvent(host1, false));

        assertThat(clusterEvents).isEmpty();
    }

    @Test
    void diskSpaceEventShouldSetUsedSpaceOfKnownDevices() {
        final BlockDevice sda = new BlockDevice(host1, "/dev/sda");
        blockDeviceService.blockDevicesChanged(new HwBlockDevicesChangedEvent(host1, List.of(sda)));
        clusterEvents.clear();

        blockDeviceService.blockDevicesDiskSpaceEvent(new HwBlockDevicesDiskSpaceEvent(host1,
                Map.of("/dev/sda", "42", "/dev/unknown", "7")));

        assertThat(sda.getUsed()).isEqualTo(42);
        assertThat(eventsOfType(BlockDevicesChangedEvent.class)).hasSize(1);
    }

    @Test
    void diskSpaceEventOfUnknownHostShouldBeIgnored() {
        blockDeviceService.blockDevicesDiskSpaceEvent(new HwBlockDevicesDiskSpaceEvent(host1, Map.of("/dev/sda", "1")));

        assertThat(clusterEvents).isEmpty();
    }

    @Test
    void initShouldSubscribeToHardwareEvents() {
        blockDeviceService.init();
        final BlockDevice sda = new BlockDevice(host1, "/dev/sda");

        hwEventBus.post(new HwBlockDevicesChangedEvent(host1, List.of(sda)));

        assertThat(blockDeviceService.getBlockDevices(host1)).containsExactly(sda);
    }

    private void givenClusterHosts() {
        cluster.addHost(host1);
        cluster.addHost(host2);
        when(host1.getCluster()).thenReturn(cluster);
        when(host2.getCluster()).thenReturn(cluster);
    }

    private <T> List<T> eventsOfType(final Class<T> type) {
        return clusterEvents.stream().filter(type::isInstance).map(type::cast).collect(Collectors.toList());
    }
}
