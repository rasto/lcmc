package lcmc.crm.domain;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import javax.inject.Provider;

import lcmc.cluster.domain.Cluster;
import lcmc.cluster.infrastructure.ssh.SshOutput;
import lcmc.cluster.ui.ClusterBrowser;
import lcmc.cluster.ui.ClusterViewPanel;
import lcmc.common.domain.Application;
import lcmc.common.ui.main.ProgressIndicator;
import lcmc.crm.ui.resource.ServicesInfo;
import lcmc.crm.ui.resource.update.ResourceUpdater;
import lcmc.host.domain.Host;
import lcmc.host.domain.parser.HostParser;
import lcmc.robotest.StartTests;

/**
 * Creates a CrmXml that went through init() with a mocked host, whose commands return the given resource agent list and
 * meta-data output. Waits until the background meta-data thread started by init() finishes.
 */
final class CrmXmlTestFixture {
    static final String HOST_NAME = "node1";

    private final ProgressIndicator progressIndicator = mock(ProgressIndicator.class);
    private final Application application = mock(Application.class);
    private final StartTests startTests = mock(StartTests.class);
    @SuppressWarnings("unchecked")
    private final Provider<ResourceUpdater> resourceUpdaterProvider = mock(Provider.class);
    private final Host host = mock(Host.class);
    private final HostParser hostParser = mock(HostParser.class);
    private final Cluster cluster = mock(Cluster.class);
    private final ServicesInfo servicesInfo = mock(ServicesInfo.class);
    private final ClusterBrowser clusterBrowser = mock(ClusterBrowser.class);
    private final ClusterViewPanel clusterViewPanel = mock(ClusterViewPanel.class);

    CrmXml createInitializedCrmXml(final String pacemakerVersion, final String heartbeatVersion,
            final SshOutput resourceAgentList, final SshOutput metaData) {
        when(host.getHostParser()).thenReturn(hostParser);
        when(host.getName()).thenReturn(HOST_NAME);
        when(host.getCluster()).thenReturn(cluster);
        when(cluster.getHostNames()).thenReturn(new String[]{"node1", "node2"});
        when(hostParser.getPacemakerVersion()).thenReturn(pacemakerVersion);
        when(hostParser.getHeartbeatVersion()).thenReturn(heartbeatVersion);
        when(host.captureCommandProgressIndicator(anyString(), any())).thenReturn(resourceAgentList);
        when(host.captureCommand(any())).thenReturn(metaData);
        when(servicesInfo.getBrowser()).thenReturn(clusterBrowser);
        when(clusterBrowser.getClusterViewPanel()).thenReturn(clusterViewPanel);

        final CrmXml crmXml = new CrmXml(progressIndicator, application, startTests, resourceUpdaterProvider);
        crmXml.init(host, servicesInfo);
        verify(application, timeout(10000)).getAutoTest();
        return crmXml;
    }

    ProgressIndicator getProgressIndicator() {
        return progressIndicator;
    }
}
