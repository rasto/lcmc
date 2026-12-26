package lcmc.common.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.inject.Provider;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.w3c.dom.Node;

import lcmc.cluster.domain.Cluster;
import lcmc.cluster.domain.Clusters;
import lcmc.host.domain.Host;
import lcmc.host.domain.HostFactory;
import lcmc.host.domain.Hosts;
import lcmc.logger.LoggerFactory;

@ExtendWith(MockitoExtension.class)
final class UserConfigTest {
    @Mock
    private Provider<HostFactory> hostFactoryProvider;
    @Mock
    private HostFactory hostFactory;
    @Mock
    private Provider<Cluster> clusterProvider;
    @Mock
    private Application application;
    @Mock
    private Hosts allHosts;
    @Mock
    private Host host1;
    @Mock
    private Host host2;
    @Mock
    private Cluster cluster;

    private final Clusters allClusters = new Clusters();
    private UserConfig userConfig;
    private boolean originalShowAppError;

    @BeforeEach
    void setUp() {
        originalShowAppError = LoggerFactory.getShowAppError();
        LoggerFactory.setShowAppError(false);
        userConfig = new UserConfig(hostFactoryProvider, clusterProvider, application, allHosts, allClusters);
    }

    @AfterEach
    void tearDown() {
        LoggerFactory.setShowAppError(originalShowAppError);
    }

    @Test
    void emptyOrInvalidXmlShouldBeIgnored() {
        userConfig.loadXML(null);
        userConfig.loadXML("");
        userConfig.loadXML("<drbdgui><hosts></drbdgui>");

        verifyNoInteractions(application, hostFactoryProvider, clusterProvider);
    }

    @Test
    void downloadLoginShouldBeLoaded() {
        userConfig.loadXML("<drbdgui dwuser=\"user\" dwpasswd=\"secret\"/>");

        verify(application).setDownloadLogin("user", "secret", true);
    }

    @Test
    void downloadLoginWithoutPasswordShouldBeIgnored() {
        userConfig.loadXML("<drbdgui dwuser=\"user\"/>");

        verify(application, never()).setDownloadLogin(any(), any(), Mockito.anyBoolean());
    }

    @Test
    void hostsAndClusterShouldBeLoaded() {
        givenCreatedHosts();
        when(clusterProvider.get()).thenReturn(cluster);

        userConfig.loadXML("<drbdgui><hosts>"
                           + "<host name=\"node1\" ssh=\"2222\" color=\"#ff0000\" sudo=\"true\"><ip>10.0.0.1</ip><user>admin</user></host>"
                           + "<host name=\"node2\"><user>root</user></host>"
                           + "</hosts><clusters>"
                           + "<cluster name=\"cluster-a\"><host>node1</host><proxy-host>node2</proxy-host></cluster>"
                           + "</clusters></drbdgui>");

        verify(host1).setHostname("node1");
        verify(host1).setSSHPort("2222");
        verify(host1).setSavedColor("#ff0000");
        verify(host1).setUseSudo(true);
        verify(host1).setIpAddress("10.0.0.1");
        verify(host1).setUsername("admin");
        verify(host1).setSavable(true);
        verify(host2).setHostname("node2");
        verify(host2).setSSHPort("22");
        verify(host2, never()).setSavedColor(any());
        verify(host2).setUseSudo(false);
        verify(host2).setIpAddress(null);
        verify(application).addHostToHosts(host1);
        verify(application).addHostToHosts(host2);

        verify(cluster).setName("cluster-a");
        verify(application).addClusterToClusters(cluster);
        verify(host1).setCluster(cluster);
        verify(cluster).addHost(host1);
        verify(host2).setCluster(cluster);
        verify(cluster).addProxyHost(host2);
    }

    @Test
    void hostShouldRememberLastEnteredSettings() {
        givenCreatedHosts();

        userConfig.setHost(new HashMap<>(), "admin", "node1", "10.0.0.1", null, null, true, false);

        verify(application).setLastEnteredUser("admin");
        verify(application).setLastEnteredSSHPort("22");
        verify(application).setLastEnteredUseSudo(true);
        verify(host1).setSavable(false);
    }

    @Test
    void hostWithoutUserAndWithSudoShouldUseCurrentUser() {
        givenCreatedHosts();

        userConfig.setHost(new HashMap<>(), null, "node1", null, "22", null, true, true);

        verify(host1).setUsername(System.getProperty("user.name"));
    }

    @Test
    void hostWithoutUserAndWithoutSudoShouldUseRoot() {
        givenCreatedHosts();

        userConfig.setHost(new HashMap<>(), null, "node1", null, "22", null, false, true);

        verify(host1).setUsername(Host.ROOT_USER);
    }

    @Test
    void hostsWithSameNameShouldBeAssignedToClustersInOrder() {
        givenCreatedHosts();
        final Map<String, List<Host>> hostMap = new HashMap<>();
        userConfig.setHost(hostMap, "root", "node", null, "22", null, false, true);
        userConfig.setHost(hostMap, "root", "node", null, "22", null, false, true);
        final Cluster otherCluster = Mockito.mock(Cluster.class);

        userConfig.setHostCluster(hostMap, cluster, "node", false);
        userConfig.setHostCluster(hostMap, otherCluster, "node", true);
        userConfig.setHostCluster(hostMap, cluster, "node", false);

        verify(cluster).addHost(host1);
        verify(otherCluster).addProxyHost(host2);
        assertThat(hostMap.get("node")).isEmpty();
    }

    @Test
    void hostAlreadyInClusterShouldNotBeAddedAgain() {
        final Map<String, List<Host>> hostMap = new HashMap<>();
        hostMap.put("node1", new ArrayList<>(List.of(host1)));
        when(host1.isInCluster()).thenReturn(true);

        userConfig.setHostCluster(hostMap, cluster, "node1", false);

        verify(host1, never()).setCluster(any());
        verifyNoInteractions(cluster);
    }

    @Test
    void unknownHostShouldNotBeAddedToCluster() {
        userConfig.setHostCluster(new HashMap<>(), cluster, "unknown", false);

        verifyNoInteractions(cluster);
    }

    @Test
    void savableHostsAndClustersShouldBeSaved(@TempDir final Path tempDir) throws IOException {
        when(application.getLoginSave()).thenReturn(true);
        when(application.getDownloadUser()).thenReturn("user");
        when(application.getDownloadPassword()).thenReturn("secret");
        when(host1.isSavable()).thenReturn(true);
        when(host1.getHostname()).thenReturn("node1");
        when(host1.getIpAddress()).thenReturn("10.0.0.1");
        when(host1.getUsername()).thenReturn("admin");
        when(host1.getSSHPort()).thenReturn("2222");
        when(host1.isUseSudo()).thenReturn(true);
        when(host1.getColor()).thenReturn("#00ff00");
        when(host2.isSavable()).thenReturn(false);
        when(host2.getHostname()).thenReturn("proxy");
        when(allHosts.getHostSet()).thenReturn(new LinkedHashSet<>(List.of(host1, host2)));
        when(cluster.isSavable()).thenReturn(true);
        when(cluster.getName()).thenReturn("cluster-a");
        when(cluster.getHosts()).thenReturn(Set.of(host1));
        when(cluster.getProxyHosts()).thenReturn(new LinkedHashSet<>(List.of(host1, host2)));
        allClusters.addCluster(cluster);
        final Path file = tempDir.resolve("lcmc.lcmc");

        userConfig.saveConfig(file.toString(), false);

        final Node root = XMLTools.getChildNode(XMLTools.getXMLDocument(Files.readString(file, StandardCharsets.UTF_8)), "drbdgui");
        assertThat(XMLTools.getAttribute(root, "dwuser")).isEqualTo("user");
        assertThat(XMLTools.getAttribute(root, "dwpasswd")).isEqualTo("secret");
        final Node hosts = XMLTools.getChildNode(root, "hosts");
        final Node savedHost = XMLTools.getChildNode(hosts, "host");
        assertThat(XMLTools.getAttribute(savedHost, "name")).isEqualTo("node1");
        assertThat(XMLTools.getAttribute(savedHost, "ssh")).isEqualTo("2222");
        assertThat(XMLTools.getAttribute(savedHost, "color")).isEqualTo("#00ff00");
        assertThat(XMLTools.getAttribute(savedHost, "sudo")).isEqualTo("true");
        assertThat(XMLTools.getText(XMLTools.getChildNode(savedHost, "ip"))).isEqualTo("10.0.0.1");
        assertThat(XMLTools.getText(XMLTools.getChildNode(savedHost, "user"))).isEqualTo("admin");
        assertThat(XMLTools.getChildNode(hosts, "host", 1)).isNull();
        final Node savedCluster = XMLTools.getChildNode(XMLTools.getChildNode(root, "clusters"), "cluster");
        assertThat(XMLTools.getAttribute(savedCluster, "name")).isEqualTo("cluster-a");
        assertThat(XMLTools.getText(XMLTools.getChildNode(savedCluster, "host"))).isEqualTo("node1");
        assertThat(XMLTools.getChildNode(savedCluster, "host", 1)).isNull();
        assertThat(XMLTools.getText(XMLTools.getChildNode(savedCluster, "proxy-host"))).isEqualTo("proxy");
        assertThat(XMLTools.getChildNode(savedCluster, "proxy-host", 1)).isNull();
        verify(host1).setSavable(true);
        verify(host2, never()).setSavable(true);
        verify(cluster).setSavable(true);
    }

    @Test
    void saveAllShouldSaveHostsAndClustersThatAreNotSavable(@TempDir final Path tempDir) throws IOException {
        when(application.getLoginSave()).thenReturn(false);
        when(host1.getHostname()).thenReturn("node1");
        when(host1.getSSHPort()).thenReturn("22");
        when(allHosts.getHostSet()).thenReturn(new LinkedHashSet<>(List.of(host1)));
        when(cluster.getName()).thenReturn("cluster-a");
        when(cluster.getHosts()).thenReturn(Set.of());
        when(cluster.getProxyHosts()).thenReturn(Set.of());
        allClusters.addCluster(cluster);
        final Path file = tempDir.resolve("lcmc.lcmc");

        userConfig.saveConfig(file.toString(), true);

        final Node root = XMLTools.getChildNode(XMLTools.getXMLDocument(Files.readString(file, StandardCharsets.UTF_8)), "drbdgui");
        assertThat(XMLTools.getAttribute(root, "dwuser")).isNull();
        final Node savedHost = XMLTools.getChildNode(XMLTools.getChildNode(root, "hosts"), "host");
        assertThat(XMLTools.getAttribute(savedHost, "name")).isEqualTo("node1");
        assertThat(XMLTools.getAttribute(savedHost, "sudo")).isNull();
        assertThat(XMLTools.getAttribute(savedHost, "color")).isNull();
        assertThat(XMLTools.getChildNode(savedHost, "ip")).isNull();
        assertThat(XMLTools.getChildNode(savedHost, "user")).isNull();
        assertThat(XMLTools.getAttribute(XMLTools.getChildNode(XMLTools.getChildNode(root, "clusters"), "cluster"), "name"))
                .isEqualTo("cluster-a");
        verify(host1).setSavable(true);
        verify(cluster).setSavable(true);
        final InOrder inOrder = Mockito.inOrder(cluster);
        inOrder.verify(cluster).setSavable(true);
        inOrder.verify(cluster).getBrowser();
    }

    private void givenCreatedHosts() {
        when(hostFactoryProvider.get()).thenReturn(hostFactory);
        when(hostFactory.createInstance()).thenReturn(host1, host2);
    }
}
