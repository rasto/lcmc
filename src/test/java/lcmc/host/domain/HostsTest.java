package lcmc.host.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.domain.Cluster;

@ExtendWith(MockitoExtension.class)
class HostsTest {
    @Mock
    private Host host1;
    @Mock
    private Host host2;
    @Mock
    private Cluster cluster;
    @Mock
    private Cluster otherCluster;

    private Hosts hosts;

    @BeforeEach
    void setUp() {
        hosts = new Hosts();
    }

    @Test
    void hostsShouldBeAddedOnceInOrder() {
        hosts.addHost(host1);
        hosts.addHost(host2);
        hosts.addHost(host1);

        assertThat(hosts.size()).isEqualTo(2);
        assertThat(hosts.getHostsArray()).containsExactly(host1, host2);
        assertThat(hosts.getHostSet()).containsExactly(host1, host2);
        assertThat(hosts.isHostInHosts(host2)).isTrue();
    }

    @Test
    void removedHostShouldNotBeInHosts() {
        hosts.addHost(host1);

        hosts.removeHost(host1);

        assertThat(hosts.isHostInHosts(host1)).isFalse();
        assertThat(hosts.size()).isZero();
    }

    @Test
    void allHostsShouldBeDisconnected() {
        hosts.addHost(host1);
        hosts.addHost(host2);

        hosts.disconnectAllHosts();

        verify(host1).disconnect();
        verify(host2).disconnect();
    }

    @Test
    void onlyHostsOfGivenClusterShouldBeRemovedFromCluster() {
        given(cluster.getName()).willReturn("cluster");
        given(host1.getCluster()).willReturn(cluster);
        given(host2.getCluster()).willReturn(otherCluster);
        hosts.addHost(host1);
        hosts.addHost(host2);

        hosts.removeHostsFromCluster(cluster);

        verify(host1).removeFromCluster();
        verify(host2, never()).removeFromCluster();
    }
}
