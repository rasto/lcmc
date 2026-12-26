package lcmc.cluster.domain.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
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
import lcmc.event.CommonMountPointsEvent;
import lcmc.event.HwMountPointsChangedEvent;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class MountPointServiceTest {
    @Mock
    private Host host1;
    @Mock
    private Host host2;

    private final HwEventBus hwEventBus = new HwEventBus();
    private final ClusterEventBus clusterEventBus = new ClusterEventBus();
    private final List<Object> clusterEvents = new ArrayList<>();
    private MountPointService mountPointService;
    private Cluster cluster;

    @BeforeEach
    void setUp() {
        mountPointService = new MountPointService(hwEventBus, clusterEventBus);
        clusterEventBus.register(new Object() {
            @Subscribe
            public void record(final Object event) {
                clusterEvents.add(event);
            }
        });
        cluster = new Cluster(null, null, null);
    }

    @Test
    void mountPointsOfHostOutsideClusterShouldNotBePosted() {
        mountPointService.mountPointsChanged(new HwMountPointsChangedEvent(host1, sortedSet("/mnt")));

        assertThat(clusterEvents).isEmpty();
    }

    @Test
    void commonMountPointsShouldBeIntersectionOfClusterHosts() {
        givenClusterHosts();

        mountPointService.mountPointsChanged(new HwMountPointsChangedEvent(host1, sortedSet("/mnt", "/srv", "/data")));
        mountPointService.mountPointsChanged(new HwMountPointsChangedEvent(host2, sortedSet("/srv", "/mnt", "/opt")));

        assertThat(mountPointService.getCommonMountPoints(cluster)).containsExactly("/mnt", "/srv");
        final List<CommonMountPointsEvent> events = eventsOfType(CommonMountPointsEvent.class);
        assertThat(events).hasSize(2);
        assertThat(events.get(1).getCluster()).isSameAs(cluster);
        assertThat(events.get(1).getCommonMountPoints()).containsExactly("/mnt", "/srv");
    }

    @Test
    void unchangedCommonMountPointsShouldNotBePostedAgain() {
        givenClusterHosts();
        mountPointService.mountPointsChanged(new HwMountPointsChangedEvent(host1, sortedSet("/mnt")));

        mountPointService.mountPointsChanged(new HwMountPointsChangedEvent(host2, sortedSet("/mnt", "/srv")));

        assertThat(eventsOfType(CommonMountPointsEvent.class)).hasSize(1);
        assertThat(mountPointService.getCommonMountPoints(cluster)).containsExactly("/mnt");
    }

    @Test
    void commonMountPointsShouldBePostedAgainWhenPreviousOnesWereEmpty() {
        givenClusterHosts();
        mountPointService.mountPointsChanged(new HwMountPointsChangedEvent(host1, sortedSet()));

        mountPointService.mountPointsChanged(new HwMountPointsChangedEvent(host2, sortedSet("/srv")));

        assertThat(eventsOfType(CommonMountPointsEvent.class)).hasSize(2);
        assertThat(mountPointService.getCommonMountPoints(cluster)).isEmpty();
    }

    @Test
    void commonMountPointsOfUnknownClusterShouldBeEmpty() {
        assertThat(mountPointService.getCommonMountPoints(cluster)).isEmpty();
    }

    @Test
    void initShouldSubscribeToHardwareEvents() {
        cluster.addHost(host1);
        when(host1.getCluster()).thenReturn(cluster);
        mountPointService.init();

        hwEventBus.post(new HwMountPointsChangedEvent(host1, sortedSet("/mnt")));

        assertThat(mountPointService.getCommonMountPoints(cluster)).containsExactly("/mnt");
    }

    private void givenClusterHosts() {
        cluster.addHost(host1);
        cluster.addHost(host2);
        when(host1.getCluster()).thenReturn(cluster);
        when(host2.getCluster()).thenReturn(cluster);
    }

    private static Set<String> sortedSet(final String... items) {
        return new TreeSet<>(List.of(items));
    }

    private <T> List<T> eventsOfType(final Class<T> type) {
        return clusterEvents.stream().filter(type::isInstance).map(type::cast).collect(Collectors.toList());
    }
}
