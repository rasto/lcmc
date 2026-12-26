package lcmc.cluster.domain;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.infrastructure.ssh.Ssh;
import lcmc.cluster.ui.ClusterTabFactory;
import lcmc.cluster.ui.ClustersPanel;
import lcmc.common.ui.utils.SwingUtils;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class ClusterStarterTest {
    @Mock
    private ClusterTabFactory clusterTabFactory;
    @Mock
    private SwingUtils swingUtils;
    @Mock
    private Host host;
    @Mock
    private Ssh ssh;

    private final Clusters allClusters = new Clusters();
    private ClusterStarter clusterStarter;

    @BeforeEach
    void setUp() {
        clusterStarter = new ClusterStarter(allClusters, clusterTabFactory, swingUtils,
                new ClustersPanel(null, null, null, null, null));
    }

    @Test
    void shouldCreateTabForClusterWithoutHostsWithoutConnecting() {
        runSwingImmediately();
        final Cluster cluster = addCluster("empty");

        clusterStarter.startClusters(null);

        verify(clusterTabFactory).createClusterTab(cluster);
    }

    @Test
    void shouldStartOnlySelectedClusters() {
        runSwingImmediately();
        final Cluster selected = addCluster("selected");
        final Cluster notSelected = addCluster("not-selected");

        clusterStarter.startClusters(List.of(selected));

        verify(clusterTabFactory).createClusterTab(selected);
        verify(clusterTabFactory, never()).createClusterTab(notSelected);
    }

    @Test
    void shouldConnectHostsAndWaitForThemToLoad() {
        runSwingImmediately();
        givenHostConnects(false);
        final Cluster cluster = addCluster("cluster");
        cluster.addHost(host);

        clusterStarter.startClusters(null);

        verify(clusterTabFactory).createClusterTab(cluster);
        verify(host).connect(null, true, 1);
        verify(host, timeout(5000)).waitOnLoading();
    }

    @Test
    void shouldNotWaitForHostsWhenConnectionIsCanceled() {
        runSwingImmediately();
        givenHostConnects(true);
        final Cluster cluster = addCluster("cluster");
        cluster.addHost(host);

        clusterStarter.startClusters(null);

        verify(host).connect(any(), anyBoolean(), anyInt());
        verify(host, never()).waitOnLoading();
    }

    private void givenHostConnects(final boolean canceled) {
        when(host.isConnected()).thenReturn(false);
        when(host.getSSH()).thenReturn(ssh);
        when(ssh.isConnectionCanceled()).thenReturn(canceled);
    }

    private Cluster addCluster(final String name) {
        final Cluster cluster = new Cluster(null, null, null);
        cluster.setName(name);
        allClusters.addCluster(cluster);
        return cluster;
    }

    private void runSwingImmediately() {
        doAnswer(invocation -> {
            invocation.<Runnable>getArgument(0).run();
            return null;
        }).when(swingUtils).invokeLater(any());
    }
}
