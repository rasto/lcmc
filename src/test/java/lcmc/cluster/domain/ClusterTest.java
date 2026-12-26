package lcmc.cluster.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.domain.storage.BlockDeviceService;
import lcmc.cluster.infrastructure.ssh.Ssh;
import lcmc.cluster.ui.ClusterBrowser;
import lcmc.cluster.ui.ClustersPanel;
import lcmc.common.domain.util.Tools;
import lcmc.common.ui.main.MainData;
import lcmc.common.ui.utils.SwingUtils;
import lcmc.drbd.domain.BlockDevice;
import lcmc.host.domain.Host;
import lcmc.host.domain.parser.HostParser;

@ExtendWith(MockitoExtension.class)
class ClusterTest {
    @Mock
    private MainData mainData;
    @Mock
    private SwingUtils swingUtils;
    @Mock
    private BlockDeviceService blockDeviceService;
    @Mock
    private Host host1;
    @Mock
    private Host host2;
    @Mock
    private Ssh ssh1;
    @Mock
    private Ssh ssh2;

    private Cluster cluster;

    @BeforeEach
    void setUp() {
        cluster = new Cluster(mainData, swingUtils, blockDeviceService);
    }

    @Test
    void addHostShouldAssignPositionsAndDefaultColorsInOrder() {
        cluster.addHost(host1);
        cluster.addHost(host2);

        verify(host1).setPositionInTheCluster(0);
        verify(host1).setColor(new Color(228, 228, 32));
        verify(host2).setPositionInTheCluster(1);
        verify(host2).setColor(new Color(102, 204, 255));
        assertThat(cluster.hostsCount()).isEqualTo(2);
        assertThat(cluster.getHostsArray()).containsExactly(host1, host2);
    }

    @Test
    void addHostShouldNotSetColorWhenDefaultColorsAreExhausted() {
        for (int i = 0; i < 5; i++) {
            cluster.addHost(mock(Host.class));
        }

        cluster.addHost(host1);

        verify(host1).setPositionInTheCluster(5);
        verify(host1, never()).setColor(any());
    }

    @Test
    void addHostShouldAlsoAddItAsProxyHost() {
        cluster.addHost(host1);

        assertThat(cluster.getProxyHosts()).containsExactly(host1);
    }

    @Test
    void addProxyHostShouldNotAddClusterHostButAssignClusterToHost() {
        cluster.addProxyHost(host1);

        assertThat(cluster.getProxyHosts()).containsExactly(host1);
        assertThat(cluster.getHosts()).isEmpty();
        verify(host1).setCluster(cluster);
    }

    @Test
    void getHostNamesShouldReturnNamesInInsertionOrder() {
        when(host1.getName()).thenReturn("node-b");
        when(host2.getName()).thenReturn("node-a");
        cluster.addHost(host1);
        cluster.addHost(host2);

        assertThat(cluster.getHostNames()).containsExactly("node-b", "node-a");
    }

    @Test
    void containsShouldMatchHostNameExactly() {
        when(host1.getName()).thenReturn("node1");
        cluster.addHost(host1);

        assertThat(cluster.contains("node1")).isTrue();
        assertThat(cluster.contains("NODE1")).isFalse();
        assertThat(cluster.contains(null)).isFalse();
    }

    @Test
    void getHostByNameShouldReturnMatchingHostOrNull() {
        when(host1.getName()).thenReturn("node1");
        when(host2.getName()).thenReturn("node2");
        cluster.addHost(host1);
        cluster.addHost(host2);

        assertThat(cluster.getHostByName("node2")).isSameAs(host2);
        assertThat(cluster.getHostByName("node3")).isNull();
    }

    @Test
    void getProxyHostByNameShouldSearchProxyHosts() {
        when(host1.getName()).thenReturn("proxy1");
        cluster.addProxyHost(host1);

        assertThat(cluster.getProxyHostByName("proxy1")).isSameAs(host1);
        assertThat(cluster.getProxyHostByName("proxy2")).isNull();
        assertThat(cluster.getHostByName("proxy1")).isNull();
    }

    @Test
    void removeAllHostsShouldEmptyTheCluster() {
        cluster.addHost(host1);
        cluster.addHost(host2);

        cluster.removeAllHosts();

        assertThat(cluster.hostsCount()).isZero();
        assertThat(cluster.getHostNames()).isEmpty();
    }

    @Test
    void getHostBlockDevicesShouldCollectDevicesFoundOnHosts() {
        final BlockDevice blockDevice = new BlockDevice(host1, "/dev/sdb");
        when(blockDeviceService.getBlockDeviceByName(host1, "/dev/sdb")).thenReturn(Optional.of(blockDevice));
        when(blockDeviceService.getBlockDeviceByName(host2, "/dev/sdb")).thenReturn(Optional.empty());
        cluster.addHost(host1);
        cluster.addHost(host2);

        assertThat(cluster.getHostBlockDevices("/dev/sdb")).containsExactly(blockDevice);
    }

    @Test
    void getHostColorsInGraphsShouldReturnStoppedColorWithoutNodes() {
        final Color stoppedColor = Tools.getDefaultColor("CRMGraph.FillPaintStopped");

        assertThat(cluster.getHostColorsInGraphs(null)).containsExactly(stoppedColor);
        assertThat(cluster.getHostColorsInGraphs(Collections.emptyList())).containsExactly(stoppedColor);
    }

    @Test
    void getHostColorsInGraphsShouldReturnFirstPmColorOfMatchingHostsIgnoringCase() {
        when(host1.getName()).thenReturn("node1");
        when(host2.getName()).thenReturn("node2");
        when(host1.getPmColors()).thenReturn(new Color[]{Color.RED, Color.BLACK});
        when(host2.getPmColors()).thenReturn(new Color[]{Color.BLUE});
        cluster.addHost(host1);
        cluster.addHost(host2);

        assertThat(cluster.getHostColorsInGraphs(Arrays.asList("NODE2", "node1"))).containsExactly(Color.BLUE, Color.RED);
    }

    @Test
    void getHostColorsInGraphsShouldReturnWhiteWhenNoHostMatches() {
        when(host1.getName()).thenReturn("node1");
        cluster.addHost(host1);

        assertThat(cluster.getHostColorsInGraphs(List.of("unknown"))).containsExactly(Color.WHITE);
    }

    @Test
    void getMinLibvirtVersionShouldReturnLowestInstalledVersion() {
        final Host host3 = mock(Host.class);
        givenLibvirtVersion(host1, "1.2.10");
        givenLibvirtVersion(host2, null);
        givenLibvirtVersion(host3, "1.2.9");
        cluster.addHost(host1);
        cluster.addHost(host2);
        cluster.addHost(host3);

        assertThat(cluster.getMinLibvirtVersion()).isEqualTo("1.2.9");
    }

    @Test
    void getMinLibvirtVersionShouldReturnNullWhenLibvirtIsNotInstalled() {
        givenLibvirtVersion(host1, null);
        cluster.addHost(host1);

        assertThat(cluster.getMinLibvirtVersion()).isNull();
    }

    @Test
    void getMinLibvirtVersionShouldIgnoreUnparsableVersion() {
        givenLibvirtVersion(host1, "1.0.0");
        givenLibvirtVersion(host2, "x.y");
        cluster.addHost(host1);
        cluster.addHost(host2);

        assertThat(cluster.getMinLibvirtVersion()).isEqualTo("1.0.0");
    }

    @Test
    void compareToShouldOrderNamesNaturallyIgnoringCase() {
        final Cluster cluster2 = newCluster("cluster2");
        final Cluster cluster10 = newCluster("Cluster10");
        final Cluster otherCase = newCluster("CLUSTER2");

        assertThat(cluster2.compareTo(cluster10)).isNegative();
        assertThat(cluster10.compareTo(cluster2)).isPositive();
        assertThat(cluster2.compareTo(otherCase)).isZero();
    }

    @Test
    void removeClusterShouldStopAllStatusThreadsOfBrowser() {
        final ClusterBrowser clusterBrowser = mock(ClusterBrowser.class);
        cluster.setBrowser(clusterBrowser);

        cluster.removeCluster();

        verify(clusterBrowser).stopServerStatus();
        verify(clusterBrowser).stopDrbdStatusOnAllHosts();
        verify(clusterBrowser).stopCrmStatus();
    }

    @Test
    void removeClusterAndDisconnectShouldDisconnectHostsAndRemoveTab() {
        when(mainData.getClustersPanel()).thenReturn(new ClustersPanel(null, null, null, null, null));
        cluster.addHost(host1);
        cluster.addHost(host2);

        cluster.removeClusterAndDisconnect();

        verify(host1).disconnect();
        verify(host2).disconnect();
        final ArgumentCaptor<Runnable> runnable = ArgumentCaptor.forClass(Runnable.class);
        verify(swingUtils).invokeLater(runnable.capture());
        runnable.getValue().run();
        verify(mainData).getClustersPanel();
    }

    @Test
    void connectShouldReuseCredentialsOfFirstHostForOtherHosts() {
        when(host1.isConnected()).thenReturn(false, true);
        when(host1.getSSH()).thenReturn(ssh1);
        when(ssh1.getLastSuccessfulDsaKey()).thenReturn("dsa");
        when(ssh1.getLastSuccessfulRsaKey()).thenReturn("rsa");
        when(ssh1.getLastSuccessfulPassword()).thenReturn("pwd");
        when(host2.isConnected()).thenReturn(false);
        when(host2.getSSH()).thenReturn(ssh2);
        cluster.addHost(host1);
        cluster.addHost(host2);

        final boolean connected = cluster.connect(null, true, 3);

        assertThat(connected).isTrue();
        verify(host1).setIsLoading();
        verify(host1).connect(null, true, 3);
        verify(ssh1, never()).setPasswords(any(), any(), any());
        verify(ssh2).setPasswords("dsa", "rsa", "pwd");
        verify(host2).connect(null, true, 3);
        verify(ssh2).waitForConnection();
    }

    @Test
    void connectShouldStopWhenFirstConnectionIsCanceled() {
        when(host1.isConnected()).thenReturn(false);
        when(host1.getSSH()).thenReturn(ssh1);
        when(ssh1.isConnectionCanceled()).thenReturn(true);
        cluster.addHost(host1);
        cluster.addHost(host2);

        final boolean connected = cluster.connect(null, false, 1);

        assertThat(connected).isFalse();
        verify(host2, never()).setIsLoading();
        verify(host2, never()).connect(any(), anyBoolean(), anyInt());
    }

    @Test
    void connectShouldSkipAlreadyConnectedHostAndTreatNextHostAsFirst() {
        when(host1.isConnected()).thenReturn(true);
        when(host2.isConnected()).thenReturn(false);
        when(host2.getSSH()).thenReturn(ssh2);
        cluster.addHost(host1);
        cluster.addHost(host2);

        final boolean connected = cluster.connect(null, false, 1);

        assertThat(connected).isTrue();
        verify(host1).setLoadingDone();
        verify(host1, never()).connect(any(), anyBoolean(), anyInt());
        verify(ssh2, never()).setPasswords(any(), any(), any());
        verify(host2).connect(null, false, 1);
    }

    private static Cluster newCluster(final String name) {
        final Cluster newCluster = new Cluster(null, null, null);
        newCluster.setName(name);
        return newCluster;
    }

    private static void givenLibvirtVersion(final Host host, final String version) {
        final HostParser hostParser = mock(HostParser.class);
        when(host.getHostParser()).thenReturn(hostParser);
        when(hostParser.getLibvirtVersion()).thenReturn(version);
    }
}
