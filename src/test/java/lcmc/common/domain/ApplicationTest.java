package lcmc.common.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;

import javax.inject.Provider;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.trilead.ssh2.KnownHosts;

import lcmc.cluster.domain.Cluster;
import lcmc.cluster.domain.Clusters;
import lcmc.common.domain.util.Tools;
import lcmc.common.ui.ConfirmDialog;
import lcmc.host.domain.Host;
import lcmc.host.domain.Hosts;

@ExtendWith(MockitoExtension.class)
final class ApplicationTest {
    private static final String RSA_HOST_KEY = "AAAAB3NzaC1yc2EAAAADAQABAAAAgQDAFm37FQ5vI7ddXAvEkS+jLaQKHQspWJ8fDXTVtkAIgFZ8Uby8lvv8hB9Mjb/0NU/H/"
                                               + "3jPm38o2XZqaincQVXRHeUOxeaokKj3ETgfxF5q109YRLktwJ7yBxLLEqfsTfiM9ekC3XKgfsoBB6SZk92tnGauVnT03rrQ"
                                               + "JiP7ybAGiQ==";
    @Mock
    private Hosts allHosts;
    @Mock
    private Provider<ConfirmDialog> confirmDialogProvider;
    @Mock
    private Host hostInCluster;
    @Mock
    private Host danglingHost;
    @Mock
    private Host otherDanglingHost;
    @Mock
    private Cluster cluster;

    private final Clusters allClusters = new Clusters();
    private Application application;

    @BeforeEach
    void setUp() {
        application = new Application(allHosts, allClusters, confirmDialogProvider);
    }

    @Test
    void runModeShouldBeRecognized() {
        assertThat(Application.isLive(Application.RunMode.LIVE)).isTrue();
        assertThat(Application.isLive(Application.RunMode.TEST)).isFalse();
        assertThat(Application.isTest(Application.RunMode.TEST)).isTrue();
        assertThat(Application.isTest(Application.RunMode.LIVE)).isFalse();
    }

    @Test
    void downloadLoginShouldDefaultToAppDefaults() {
        assertThat(application.getDownloadUser()).isEqualTo(Tools.getDefault("DownloadLogin.User"));
        assertThat(application.getDownloadPassword()).isEqualTo(Tools.getDefault("DownloadLogin.Password"));
        assertThat(application.getLoginSave()).isTrue();
    }

    @Test
    void savedDownloadLoginShouldBeReturned() {
        application.setDownloadLogin("user", "secret", true);

        assertThat(application.getDownloadUser()).isEqualTo("user");
        assertThat(application.getDownloadPassword()).isEqualTo("secret");
        assertThat(application.getLoginSave()).isTrue();
    }

    @Test
    void unsavedDownloadLoginShouldStillBeUsedInCurrentSession() {
        application.setDownloadLogin("user", "secret", false);

        assertThat(application.getDownloadUser()).isEqualTo("user");
        assertThat(application.getDownloadPassword()).isEqualTo("secret");
        assertThat(application.getLoginSave()).isFalse();
    }

    @Test
    void hostsThatAreNotInClusterShouldBeCountedAsDangling() {
        when(hostInCluster.isInCluster()).thenReturn(true);
        when(danglingHost.isInCluster()).thenReturn(false);
        when(otherDanglingHost.isInCluster()).thenReturn(false);
        when(allHosts.getHostSet()).thenReturn(new LinkedHashSet<>(List.of(hostInCluster, danglingHost, otherDanglingHost)));

        assertThat(application.danglingHostsCount()).isEqualTo(2);
    }

    @Test
    void hostOperationsShouldBeDelegatedToAllHosts() {
        when(allHosts.isHostInHosts(danglingHost)).thenReturn(true);

        application.addHostToHosts(danglingHost);
        application.removeHostFromHosts(hostInCluster);
        application.disconnectAllHosts();

        assertThat(application.existsHost(danglingHost)).isTrue();
        verify(allHosts).addHost(danglingHost);
        verify(allHosts).removeHost(hostInCluster);
        verify(allHosts).disconnectAllHosts();
    }

    @Test
    void clusterShouldBeAddedAndRemoved() {
        application.addClusterToClusters(cluster);
        assertThat(application.existsCluster(cluster)).isTrue();

        application.removeClusterFromClusters(cluster);
        assertThat(application.existsCluster(cluster)).isFalse();
    }

    @Test
    void removedClusterShouldReleaseItsHosts() {
        when(cluster.getHosts()).thenReturn(new LinkedHashSet<>(List.of(hostInCluster, danglingHost)));
        application.addClusterToClusters(cluster);

        application.removeClusters(List.of(cluster));

        assertThat(application.existsCluster(cluster)).isFalse();
        verify(hostInCluster).removeFromCluster();
        verify(danglingHost).removeFromCluster();
    }

    @Test
    void autoOptionsShouldBeTakenFromFirstAutoHost() {
        application.addAutoHost("host1");
        application.addAutoHost("host2");
        application.addAutoOption("host1", "user", "root");
        application.addAutoOption("host2", "user", "admin");

        assertThat(application.getAutoHosts()).containsExactly("host1", "host2");
        assertThat(application.getAutoOptionHost("user")).isEqualTo("root");
        assertThat(application.getAutoOption("host2", "user")).isEqualTo("admin");

        application.removeAutoHost();
        assertThat(application.getAutoOptionHost("user")).isEqualTo("admin");

        application.removeAutoHost();
        application.removeAutoHost();
        assertThat(application.getAutoHosts()).isEmpty();
        assertThat(application.getAutoOptionHost("user")).isNull();
    }

    @Test
    void autoOptionsShouldBeTakenFromFirstAutoCluster() {
        application.addAutoCluster("cluster1");
        application.addAutoCluster("cluster2");
        application.addAutoOption("cluster1", "dialog", "finish");
        application.addAutoOption("cluster2", "dialog", "cancel");

        assertThat(application.getAutoClusters()).containsExactly("cluster1", "cluster2");
        assertThat(application.getAutoOptionCluster("dialog")).isEqualTo("finish");

        application.removeAutoCluster();
        assertThat(application.getAutoOptionCluster("dialog")).isEqualTo("cancel");

        application.removeAutoCluster();
        application.removeAutoCluster();
        assertThat(application.getAutoClusters()).isEmpty();
        assertThat(application.getAutoOptionCluster("dialog")).isNull();
    }

    @Test
    void globalAutoOptionShouldBeStoredUnderGlobalKey() {
        application.addAutoOption("global", "autotest", "x1");

        assertThat(application.getAutoOptionGlobal("autotest")).isEqualTo("x1");
        assertThat(application.getAutoOptionGlobal("missing")).isNull();
        assertThat(application.getAutoOptionHost("autotest")).isNull();
    }

    @Test
    void sizesShouldBeScaledInPercent() {
        assertThat(application.scaled(37)).isEqualTo(37);

        application.setScale(150);

        assertThat(application.getScale()).isEqualTo(150);
        assertThat(application.scaled(10)).isEqualTo(15);
        assertThat(application.scaled(3)).isEqualTo(4);
    }

    @Test
    void defaultSizesShouldBeScaled() {
        application.setScale(200);

        assertThat(application.getServiceLabelWidth()).isEqualTo(2 * Tools.getDefaultInt("ClusterBrowser.ServiceLabelWidth"));
        assertThat(application.getServiceFieldWidth()).isEqualTo(2 * Tools.getDefaultInt("ClusterBrowser.ServiceFieldWidth"));
    }

    @Test
    void skippedNetInterfacesShouldBeRemembered() {
        application.addSkipNetInterface("virbr0");

        assertThat(application.isSkipNetInterface("virbr0")).isTrue();
        assertThat(application.isSkipNetInterface("eth0")).isFalse();
    }

    @Test
    void vncViewerShouldNotStartWithoutHostOrPort() {
        application.startRealVncViewer(null, 5900);
        application.startTightVncViewer(danglingHost, -1);
        application.startUltraVncViewer(danglingHost, -1);

        verifyNoInteractions(danglingHost);
    }

    @Test
    void missingKnownHostsFileShouldOnlyStorePath(@TempDir final Path tempDir) throws IOException {
        final String path = tempDir.resolve("missing_known_hosts").toString();

        application.setKnownHostPath(path);

        assertThat(application.getKnownHostPath()).isEqualTo(path);
        assertThat(verifyKey("myhost")).isEqualTo(KnownHosts.HOSTKEY_IS_NEW);
    }

    @Test
    void knownHostsShouldBeLoadedFromFile(@TempDir final Path tempDir) throws IOException {
        final Path knownHostsFile = tempDir.resolve("known_hosts");
        Files.writeString(knownHostsFile, "myhost,10.0.0.1 ssh-rsa " + RSA_HOST_KEY + '\n', StandardCharsets.UTF_8);

        application.setKnownHostPath(knownHostsFile.toString());

        assertThat(verifyKey("myhost")).isEqualTo(KnownHosts.HOSTKEY_IS_OK);
        assertThat(verifyKey("10.0.0.1")).isEqualTo(KnownHosts.HOSTKEY_IS_OK);
        assertThat(verifyKey("otherhost")).isEqualTo(KnownHosts.HOSTKEY_IS_NEW);
    }

    @Test
    void lastEnteredHostSettingsShouldBeRemembered() {
        assertThat(application.getLastEnteredUser()).isNull();
        assertThat(application.getLastEnteredUseSudo()).isNull();

        application.setLastEnteredUser("admin");
        application.setLastEnteredUseSudo(true);
        application.setLastEnteredSSHPort("2222");

        assertThat(application.getLastEnteredUser()).isEqualTo("admin");
        assertThat(application.getLastEnteredUseSudo()).isTrue();
        assertThat(application.getLastEnteredSSHPort()).isEqualTo("2222");
    }

    private int verifyKey(final String hostname) throws IOException {
        return application.getKnownHosts().verifyHostkey(hostname, "ssh-rsa", Base64.getDecoder().decode(RSA_HOST_KEY));
    }
}
