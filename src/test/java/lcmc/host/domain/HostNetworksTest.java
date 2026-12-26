package lcmc.host.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.UnknownHostException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.drbd.domain.NetInterface;

@ExtendWith(MockitoExtension.class)
class HostNetworksTest {
    private HostNetworks hostNetworks;
    private NetInterface eth0;
    private NetInterface eth1;
    private NetInterface eth2;
    private NetInterface lo;

    @BeforeEach
    void setUp() throws UnknownHostException {
        hostNetworks = new HostNetworks();
        eth0 = new NetInterface("eth0 ipv4 192.168.1.10 24");
        eth1 = new NetInterface("eth1 ipv4 10.0.0.5 8");
        eth2 = new NetInterface("eth2 ipv4 192.168.1.11 24");
        lo = new NetInterface("lo ipv4 127.0.0.1 8");
        hostNetworks.setNetworkIntefaces(List.of(eth0, eth1, eth2, lo));
    }

    @Test
    void netInterfacesShouldBeReturned() {
        assertThat(hostNetworks.getNetInterfaces()).containsExactly(eth0, eth1, eth2, lo);
        assertThat(hostNetworks.getNetInterfacesWithBridges()).containsExactly(eth0, eth1, eth2, lo);
    }

    @Test
    void networksWithoutOtherHostShouldBeAllNetworks() {
        final Optional<Map<String, Integer>> networks = hostNetworks.getNetworksIntersection(Optional.empty());

        assertThat(networks.get()).containsExactly(Map.entry("192.168.1.0", 24), Map.entry("10.0.0.0", 8),
                Map.entry("127.0.0.0", 8));
    }

    @Test
    void networksIntersectionShouldSkipLocalhostAndUnknownNetworks() {
        final Map<String, Integer> otherNetworks = Map.of("192.168.1.0", 24, "127.0.0.0", 8, "172.16.0.0", 12);

        final Optional<Map<String, Integer>> networks = hostNetworks.getNetworksIntersection(Optional.of(otherNetworks));

        assertThat(networks.get()).containsExactly(Map.entry("192.168.1.0", 24));
    }

    @Test
    void ipsShouldBeFilteredByNetwork() {
        assertThat(hostNetworks.getIpsFromNetwork("192.168.1.0")).containsExactly("192.168.1.10", "192.168.1.11");
        assertThat(hostNetworks.getIpsFromNetwork("172.16.0.0")).isEmpty();
    }

    @Test
    void bridgesShouldBeReturnedAsCopy() {
        hostNetworks.setBridges(List.of(new StringValue("br0")));

        final List<Value> bridges = hostNetworks.getBridges();
        bridges.clear();

        assertThat(hostNetworks.getBridges()).containsExactly(new StringValue("br0"));
    }
}
