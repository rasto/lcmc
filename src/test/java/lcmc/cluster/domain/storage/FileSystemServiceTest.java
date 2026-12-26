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
import lcmc.event.CommonFileSystemsChangedEvent;
import lcmc.event.FileSystemsChangedEvent;
import lcmc.event.HwFileSystemsChangedEvent;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class FileSystemServiceTest {
    @Mock
    private Host host1;
    @Mock
    private Host host2;

    private final HwEventBus hwEventBus = new HwEventBus();
    private final ClusterEventBus clusterEventBus = new ClusterEventBus();
    private final List<Object> clusterEvents = new ArrayList<>();
    private FileSystemService fileSystemService;
    private Cluster cluster;

    @BeforeEach
    void setUp() {
        fileSystemService = new FileSystemService(hwEventBus, clusterEventBus);
        clusterEventBus.register(new Object() {
            @Subscribe
            public void record(final Object event) {
                clusterEvents.add(event);
            }
        });
        cluster = new Cluster(null, null, null);
    }

    @Test
    void fileSystemsChangedShouldStoreFileSystemsAndNotifyCluster() {
        final Set<String> fileSystems = sortedSet("ext4", "xfs");

        fileSystemService.onFileSystemsChanged(new HwFileSystemsChangedEvent(host1, fileSystems));

        assertThat(fileSystemService.getFileSystems(host1)).isEqualTo(fileSystems);
        final List<FileSystemsChangedEvent> events = eventsOfType(FileSystemsChangedEvent.class);
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getHost()).isSameAs(host1);
        assertThat(events.get(0).getFileSystems()).isEqualTo(fileSystems);
        assertThat(eventsOfType(CommonFileSystemsChangedEvent.class)).isEmpty();
    }

    @Test
    void commonFileSystemsShouldBeIntersectionOfClusterHosts() {
        givenClusterHosts();

        fileSystemService.onFileSystemsChanged(new HwFileSystemsChangedEvent(host1, sortedSet("ext4", "xfs", "btrfs")));
        fileSystemService.onFileSystemsChanged(new HwFileSystemsChangedEvent(host2, sortedSet("xfs", "ext4", "ocfs2")));

        assertThat(fileSystemService.getCommonFileSystems(cluster)).containsExactly("ext4", "xfs");
        final List<CommonFileSystemsChangedEvent> events = eventsOfType(CommonFileSystemsChangedEvent.class);
        assertThat(events).hasSize(2);
        assertThat(events.get(1).getCluster()).isSameAs(cluster);
        assertThat(events.get(1).getCommonFileSystems()).containsExactly("ext4", "xfs");
    }

    @Test
    void unchangedCommonFileSystemsShouldNotBePostedAgain() {
        givenClusterHosts();
        fileSystemService.onFileSystemsChanged(new HwFileSystemsChangedEvent(host1, sortedSet("ext4")));
        fileSystemService.onFileSystemsChanged(new HwFileSystemsChangedEvent(host2, sortedSet("ext4", "xfs")));

        fileSystemService.onFileSystemsChanged(new HwFileSystemsChangedEvent(host2, sortedSet("ext4", "btrfs")));

        assertThat(eventsOfType(CommonFileSystemsChangedEvent.class)).hasSize(1);
        assertThat(eventsOfType(FileSystemsChangedEvent.class)).hasSize(3);
    }

    @Test
    void queriesForUnknownHostAndClusterShouldReturnNoFileSystems() {
        assertThat(fileSystemService.getFileSystems(host1)).isNull();
        assertThat(fileSystemService.getCommonFileSystems(cluster)).isEmpty();
    }

    @Test
    void initShouldSubscribeToHardwareEvents() {
        fileSystemService.init();
        final Set<String> fileSystems = sortedSet("ext4");

        hwEventBus.post(new HwFileSystemsChangedEvent(host1, fileSystems));

        assertThat(fileSystemService.getFileSystems(host1)).isEqualTo(fileSystems);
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
