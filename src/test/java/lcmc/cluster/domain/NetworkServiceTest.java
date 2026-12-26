package lcmc.cluster.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.net.UnknownHostException;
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
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.drbd.domain.NetInterface;
import lcmc.event.HwBridgesChangedEvent;
import lcmc.event.HwNetInterfacesChangedEvent;
import lcmc.event.NetInterfacesChangedEvent;
import lcmc.event.NetworkChangedEvent;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class NetworkServiceTest {
    @Mock
    private Host host1;
    @Mock
    private Host host2;

    private final HwEventBus hwEventBus = new HwEventBus();
    private final ClusterEventBus clusterEventBus = new ClusterEventBus();
    private final List<Object> clusterEvents = new ArrayList<>();
    private NetworkService networkService;
    private Cluster cluster;

    @BeforeEach
    void setUp() {
        networkService = new NetworkService(hwEventBus, clusterEventBus);
        clusterEventBus.register(new EventRecorder(clusterEvents));
        cluster = new Cluster(null, null, null);
    }

    @Test
    void netInterfacesChangedShouldStoreInterfacesAndNotifyCluster() throws UnknownHostException {
        final List<NetInterface> netInterfaces = List.of(netInterface("eth0 ipv4 192.168.1.10 24"));

        networkService.onNetInterfacesChanged(new HwNetInterfacesChangedEvent(host1, netInterfaces));

        assertThat(networkService.getNetInterfacesWithBridges(host1)).containsExactlyElementsOf(netInterfaces);
        final List<NetInterfacesChangedEvent> events = eventsOfType(NetInterfacesChangedEvent.class);
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getHost()).isSameAs(host1);
        assertThat(events.get(0).getNetInterfaces()).isEqualTo(netInterfaces);
        assertThat(eventsOfType(NetworkChangedEvent.class)).isEmpty();
    }

    @Test
    void commonNetworksShouldBeNetworksPresentOnAllClusterHosts() throws UnknownHostException {
        givenClusterHosts();

        networkService.onNetInterfacesChanged(new HwNetInterfacesChangedEvent(host1, List.of(
                netInterface("eth0 ipv4 192.168.1.10 24"),
                netInterface("eth1 ipv4 10.0.0.1 16"))));
        networkService.onNetInterfacesChanged(new HwNetInterfacesChangedEvent(host2, List.of(
                netInterface("eth0 ipv4 192.168.1.11 24"),
                netInterface("eth1 ipv4 172.16.0.1 16"))));

        final List<Network> commonNetworks = networkService.getCommonNetworks(cluster);
        assertThat(commonNetworks).hasSize(1);
        assertThat(commonNetworks.get(0).getName()).isEqualTo("192.168.1.0");
        assertThat(commonNetworks.get(0).getCidr()).isEqualTo(24);
        assertThat(commonNetworks.get(0).getAllIPs()).isEqualTo("192.168.1.10, 192.168.1.11");
        final List<NetworkChangedEvent> networkEvents = eventsOfType(NetworkChangedEvent.class);
        assertThat(networkEvents).hasSize(2);
        assertThat(networkEvents.get(1).getCluster()).isSameAs(cluster);
        assertThat(networkEvents.get(1).getCommonNetworks()).isEqualTo(commonNetworks);
    }

    @Test
    void unchangedCommonNetworksShouldNotBePostedAgain() throws UnknownHostException {
        givenClusterHosts();
        final List<NetInterface> host1Interfaces = List.of(netInterface("eth0 ipv4 192.168.1.10 24"));
        final List<NetInterface> host2Interfaces = List.of(netInterface("eth0 ipv4 192.168.1.11 24"));
        networkService.onNetInterfacesChanged(new HwNetInterfacesChangedEvent(host1, host1Interfaces));
        networkService.onNetInterfacesChanged(new HwNetInterfacesChangedEvent(host2, host2Interfaces));
        final int postedNetworkEvents = eventsOfType(NetworkChangedEvent.class).size();

        networkService.onNetInterfacesChanged(new HwNetInterfacesChangedEvent(host1, host1Interfaces));

        assertThat(eventsOfType(NetworkChangedEvent.class)).hasSize(postedNetworkEvents);
    }

    @Test
    void getCommonNetworkShouldFindStoredNetworkByName() throws UnknownHostException {
        givenClusterHosts();
        networkService.onNetInterfacesChanged(new HwNetInterfacesChangedEvent(host1, List.of(
                netInterface("eth0 ipv4 192.168.1.10 24"))));
        networkService.onNetInterfacesChanged(new HwNetInterfacesChangedEvent(host2, List.of(
                netInterface("eth0 ipv4 192.168.1.11 24"))));

        final Network found = networkService.getCommonNetwork(cluster, new Network("192.168.1.0", null, null))
                                            .orElseThrow();

        assertThat(found.getCidr()).isEqualTo(24);
        assertThat(networkService.getCommonNetwork(cluster, new Network("10.0.0.0", null, null))).isEmpty();
    }

    @Test
    void getCommonNetworksShouldBeEmptyForUnknownCluster() {
        assertThat(networkService.getCommonNetworks(cluster)).isEmpty();
        assertThat(networkService.getCommonNetwork(cluster, new Network("10.0.0.0", null, null))).isEmpty();
    }

    @Test
    void getNetworksIntersectionShouldIgnoreHostsWithoutInterfaces() throws UnknownHostException {
        networkService.onNetInterfacesChanged(new HwNetInterfacesChangedEvent(host1, List.of(
                netInterface("eth0 ipv4 192.168.1.10 24"))));

        final Map<String, Integer> intersection = networkService.getNetworksIntersection(List.of(host1, host2));

        assertThat(intersection).containsOnly(Map.entry("192.168.1.0", 24));
        assertThat(networkService.getNetworksIntersection(List.of(host2))).isEmpty();
    }

    @Test
    void getIpsFromNetworkShouldReturnHostIpsInThatNetwork() throws UnknownHostException {
        networkService.onNetInterfacesChanged(new HwNetInterfacesChangedEvent(host1, List.of(
                netInterface("eth0 ipv4 192.168.1.10 24"),
                netInterface("eth1 ipv4 192.168.1.20 24"),
                netInterface("eth2 ipv4 10.0.0.1 8"))));

        assertThat(networkService.getIpsFromNetwork(host1, "192.168.1.0")).containsExactly("192.168.1.10",
                                                                                          "192.168.1.20");
        assertThat(networkService.getIpsFromNetwork(host2, "192.168.1.0")).isEmpty();
    }

    @Test
    void queriesForUnknownHostShouldReturnEmptyResults() {
        assertThat(networkService.getBridges(host1)).isEmpty();
        assertThat(networkService.getNetInterfacesWithBridges(host1)).isEmpty();
    }

    @Test
    void bridgesChangedShouldBeIgnoredForUnknownHost() {
        networkService.onBridgesChanged(new HwBridgesChangedEvent(host1, List.of(new StringValue("br0"))));

        assertThat(networkService.getBridges(host1)).isEmpty();
        assertThat(clusterEvents).isEmpty();
    }

    @Test
    void bridgesChangedShouldUpdateKnownHostAndNotifyCluster() throws UnknownHostException {
        final List<NetInterface> netInterfaces = List.of(netInterface("eth0 ipv4 192.168.1.10 24"));
        networkService.onNetInterfacesChanged(new HwNetInterfacesChangedEvent(host1, netInterfaces));
        clusterEvents.clear();
        final List<Value> bridges = List.of(new StringValue("br0"), new StringValue("br1"));

        networkService.onBridgesChanged(new HwBridgesChangedEvent(host1, bridges));

        assertThat(networkService.getBridges(host1)).containsExactlyElementsOf(bridges);
        final List<NetInterfacesChangedEvent> events = eventsOfType(NetInterfacesChangedEvent.class);
        assertThat(events).hasSize(1);
        assertThat(events.get(0).getNetInterfaces()).isEqualTo(netInterfaces);
    }

    @Test
    void initShouldSubscribeToHardwareEvents() throws UnknownHostException {
        networkService.init();
        final List<NetInterface> netInterfaces = List.of(netInterface("eth0 ipv4 192.168.1.10 24"));

        hwEventBus.post(new HwNetInterfacesChangedEvent(host1, netInterfaces));

        assertThat(networkService.getNetInterfacesWithBridges(host1)).containsExactlyElementsOf(netInterfaces);
    }

    private void givenClusterHosts() {
        cluster.addHost(host1);
        cluster.addHost(host2);
        when(host1.getCluster()).thenReturn(cluster);
        when(host2.getCluster()).thenReturn(cluster);
    }

    private static NetInterface netInterface(final String line) throws UnknownHostException {
        return new NetInterface(line);
    }

    private <T> List<T> eventsOfType(final Class<T> type) {
        return clusterEvents.stream().filter(type::isInstance).map(type::cast).collect(Collectors.toList());
    }

    private static final class EventRecorder {
        private final List<Object> events;

        EventRecorder(final List<Object> events) {
            this.events = events;
        }

        @Subscribe
        public void record(final Object event) {
            events.add(event);
        }
    }
}
