package lcmc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.Option;
import org.apache.commons.cli.Options;
import org.apache.commons.cli.ParseException;
import org.apache.commons.cli.PosixParser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.domain.Cluster;
import lcmc.cluster.domain.Clusters;
import lcmc.common.domain.AccessMode;
import lcmc.common.domain.Application;
import lcmc.common.domain.UserConfig;
import lcmc.common.domain.util.Tools;
import lcmc.common.ui.Access;
import lcmc.common.ui.main.MainData;
import lcmc.common.ui.utils.SwingUtils;
import lcmc.host.domain.Host;
import lcmc.host.domain.HostFactory;
import lcmc.host.domain.Hosts;
import lcmc.robotest.StartTests;

@ExtendWith(MockitoExtension.class)
class ArgumentParserOptionsTest {
    @Mock
    private HostFactory hostFactory;
    @Mock
    private Hosts hosts;
    @Mock
    private Host host1;
    @Mock
    private Host host2;

    private final Clusters clusters = new Clusters();
    private final SwingUtils swingUtils = new SwingUtils();
    private final Access access = new Access(clusters);
    private final MainData mainData = new MainData(null);
    private Application application;
    private ArgumentParser argumentParser;

    @BeforeEach
    void setUp() {
        application = new Application(hosts, clusters, null);
        final UserConfig userConfig = new UserConfig(() -> hostFactory, ArgumentParserOptionsTest::newCluster,
                application, hosts, clusters);
        argumentParser = new ArgumentParser(userConfig, null, ArgumentParserOptionsTest::newCluster, application,
                swingUtils, access, mainData);
    }

    @Test
    void shouldUseDefaultsWithoutOptions() {
        final String home = System.getProperty("user.home");

        parse();

        assertThat(application.isUseTightvnc()).isTrue();
        assertThat(application.isUseUltravnc()).isEqualTo(!Tools.isLinux());
        assertThat(application.isUseRealvnc()).isFalse();
        assertThat(application.isUpgradeCheckEnabled()).isTrue();
        assertThat(application.getBigDRBDConf()).isFalse();
        assertThat(application.isHideLRM()).isFalse();
        assertThat(application.isCmdLog()).isFalse();
        assertThat(access.isAdvancedMode()).isFalse();
        assertThat(access.getAccessType()).isEqualTo(AccessMode.ADMIN);
        assertThat(application.getIdDSAPath()).isEqualTo(home + "/.ssh/id_dsa");
        assertThat(application.getIdRSAPath()).isEqualTo(home + "/.ssh/id_rsa");
        assertThat(application.getKnownHostPath()).isEqualTo(home + "/.ssh/known_hosts");
        assertThat(mainData.getAnimFPS()).isEqualTo(MainData.DEFAULT_ANIM_FPS);
        assertThat(swingUtils.isCheckSwing()).isFalse();
    }

    @Test
    void shouldUseOnlyExplicitlySelectedVncViewers() {
        parse("--ultravnc", "--realvnc");

        assertThat(application.isUseTightvnc()).isFalse();
        assertThat(application.isUseUltravnc()).isTrue();
        assertThat(application.isUseRealvnc()).isTrue();
    }

    @Test
    void shouldSetBooleanFlags() {
        parse("--no-upgrade-check", "--big-drbd-conf", "--staging-drbd", "--staging-pacemaker", "--nolrm",
              "--keep-helper", "--one-host-cluster", "--no-passphrase", "--cmd-log", "--advanced", "--check-swing");

        assertThat(application.isUpgradeCheckEnabled()).isFalse();
        assertThat(application.getBigDRBDConf()).isTrue();
        assertThat(application.isStagingDrbd()).isTrue();
        assertThat(application.isStagingPacemaker()).isTrue();
        assertThat(application.isHideLRM()).isTrue();
        assertThat(application.getKeepHelper()).isTrue();
        assertThat(application.isOneHostCluster()).isTrue();
        assertThat(application.isNoPassphrase()).isTrue();
        assertThat(application.isCmdLog()).isTrue();
        assertThat(access.isAdvancedMode()).isTrue();
        assertThat(swingUtils.isCheckSwing()).isTrue();
    }

    @Test
    void embedOptionShouldEnableEmbedding() {
        parse("--embed");

        assertThat(application.isEmbedApplet()).isTrue();
    }

    @Test
    void noEmbedOptionShouldWinOverEmbed() {
        parse("--embed", "--no-embed");

        assertThat(application.isEmbedApplet()).isFalse();
    }

    @Test
    void shouldSetSshKeyAndKnownHostsPaths() {
        parse("--id-dsa", "/keys/dsa", "--id-rsa=/keys/rsa", "--known-hosts", "/keys/known");

        assertThat(application.getIdDSAPath()).isEqualTo("/keys/dsa");
        assertThat(application.getIdRSAPath()).isEqualTo("/keys/rsa");
        assertThat(application.getKnownHostPath()).isEqualTo("/keys/known");
    }

    @Test
    void readOnlyOptionShouldLimitAccess() {
        parse("--ro");

        assertThat(access.getAccessType()).isEqualTo(AccessMode.RO);
        assertThat(access.getOperatingModes()).containsExactly(AccessMode.OP_MODES_MAP.get(AccessMode.RO));
    }

    @Test
    void operatorOpModeShouldLimitAccess() {
        parse("--op-mode", "op");

        assertThat(access.getAccessType()).isEqualTo(AccessMode.OP);
        assertThat(access.getOperatingModes()).containsExactly(AccessMode.OP_MODES_MAP.get(AccessMode.RO),
                                                               AccessMode.OP_MODES_MAP.get(AccessMode.OP));
    }

    @Test
    void adminOptionShouldSetAdminAccess() {
        access.setAccessType(AccessMode.RO);

        parse("--admin");

        assertThat(access.getAccessType()).isEqualTo(AccessMode.ADMIN);
    }

    @Test
    void unknownOpModeShouldKeepAccess() {
        parse("--op-mode", "superuser");

        assertThat(access.getAccessType()).isEqualTo(AccessMode.ADMIN);
    }

    @Test
    void slowOptionShouldHalveAnimationFps() {
        parse("--slow");

        assertThat(mainData.getAnimFPS()).isEqualTo(MainData.DEFAULT_ANIM_FPS / 2);
        assertThat(mainData.isSlow()).isTrue();
    }

    @Test
    void shouldSetNumericVncPortOffset() {
        parse("--vnc-port-offset", "100");

        assertThat(application.getVncPortOffset()).isEqualTo(100);
    }

    @Test
    void shouldIgnoreNonNumericVncPortOffset() {
        parse("--vnc-port-offset", "abc");

        assertThat(application.getVncPortOffset()).isZero();
    }

    @Test
    void shouldIgnoreUnparsableScale() {
        parse("--scale", "big");

        assertThat(application.getScale()).isEqualTo(100);
    }

    @Test
    void autoOptionShouldAssignOptionsToHostsClustersAndGlobal() {
        parse("--auto", "host:node1,hostopt:1,cluster:c1,clusteropt:2,global:x,globalopt:3");

        assertThat(application.getAutoHosts()).containsExactly("node1");
        assertThat(application.getAutoClusters()).containsExactly("c1");
        assertThat(application.getAutoOptionHost("hostopt")).isEqualTo("1");
        assertThat(application.getAutoOptionHost("clusteropt")).isNull();
        assertThat(application.getAutoOptionCluster("clusteropt")).isEqualTo("2");
        assertThat(application.getAutoOptionGlobal("globalopt")).isEqualTo("3");
    }

    @Test
    void autoOptionShouldStopAtOptionWithoutTarget() {
        parse("--auto", "orphan:1,host:node1,hostopt:2");

        assertThat(application.getAutoHosts()).isEmpty();
        assertThat(application.getAutoOptionGlobal("orphan")).isNull();
    }

    @Test
    void autoOptionShouldStopAtMalformedPair() {
        parse("--auto", "host:node1,broken,hostopt:2");

        assertThat(application.getAutoHosts()).containsExactly("node1");
        assertThat(application.getAutoOptionHost("hostopt")).isNull();
    }

    @Test
    void clusterOptionShouldCreateUnsavableClusterWithConfiguredHosts() {
        when(hostFactory.createInstance()).thenReturn(host1, host2);

        parse("--cluster", "c1", "--host", "10.0.0.1", "10.0.0.2", "--user", "admin", "--port", "2222", "--sudo");

        final Cluster cluster = clusters.getClusterSet().iterator().next();
        assertThat(clusters.getClusterSet()).hasSize(1);
        assertThat(cluster.getName()).isEqualTo("c1");
        assertThat(cluster.isSavable()).isFalse();
        assertThat(cluster.getHosts()).containsExactly(host1, host2);
        verify(host1).setHostname("10.0.0.1");
        verify(host1).setIpAddress("10.0.0.1");
        verify(host1).setUsername("admin");
        verify(host1).setSSHPort("2222");
        verify(host1).setUseSudo(true);
        verify(host1).setCluster(cluster);
        verify(host2).setHostname("10.0.0.2");
        verify(host2).setCluster(cluster);
        verify(hosts).addHost(host1);
        verify(hosts).addHost(host2);
    }

    @Test
    void hostWithPortShouldUseThatPortAndDefaultClusterName() {
        when(hostFactory.createInstance()).thenReturn(host1, host2);

        parse("--host", "10.0.0.1:2200", "10.0.0.2");

        final Cluster cluster = clusters.getClusterSet().iterator().next();
        assertThat(cluster.getName()).isEqualTo("default");
        verify(host1).setSSHPort("2200");
        verify(host1).setUsername(Host.ROOT_USER);
        verify(host1).setUseSudo(false);
        verify(host2).setSSHPort(Host.DEFAULT_SSH_PORT);
    }

    @Test
    void autoTestOptionsShouldBeParsedWithClusterOptions() throws ParseException {
        when(hostFactory.createInstance()).thenReturn(host1, host2);

        argumentParser.parseClusterOptionsAndCreateClusterButton(
                commandLine("--cluster", "c1", "--host", "10.0.0.1", "10.0.0.2", "--drbdtest", "3"));

        assertThat(application.getAutoTest().getType()).isEqualTo(StartTests.Type.DRBD);
        assertThat(application.getAutoTest().getIndex()).isEqualTo('3');
    }

    @Test
    void singleHostClusterShouldBeRejectedWithoutOneHostClusterOption() {
        assertThatThrownBy(() -> argumentParser.parseClusterOptionsAndCreateClusterButton(
                commandLine("--cluster", "c1", "--host", "10.0.0.1")))
                .isInstanceOf(ParseException.class)
                .hasMessage("not enough hosts for cluster: c1");
        assertThat(clusters.getClusterSet()).isEmpty();
    }

    @Test
    void singleHostClusterShouldBeAllowedWithOneHostClusterOption() throws ParseException {
        when(hostFactory.createInstance()).thenReturn(host1);
        application.setOneHostCluster(true);

        argumentParser.parseClusterOptionsAndCreateClusterButton(commandLine("--cluster", "c1", "--host", "10.0.0.1"));

        assertThat(clusters.getClusterSet()).extracting(Cluster::getName).containsExactly("c1");
    }

    @Test
    void clusterWithoutHostsShouldBeRejected() {
        assertThatThrownBy(() -> argumentParser.parseClusterOptionsAndCreateClusterButton(
                commandLine("--cluster", "c1")))
                .isInstanceOf(ParseException.class)
                .hasMessage("not enough hosts for cluster: c1");
    }

    @Test
    void userBeforeHostShouldBeRejected() {
        assertThatThrownBy(() -> argumentParser.parseClusterOptionsAndCreateClusterButton(
                commandLine("--cluster", "c1", "--user", "admin", "--host", "10.0.0.1", "10.0.0.2")))
                .isInstanceOf(ParseException.class)
                .hasMessage("user must be defined after host");
    }

    @Test
    void sudoBeforeHostShouldBeRejected() {
        assertThatThrownBy(() -> argumentParser.parseClusterOptionsAndCreateClusterButton(
                commandLine("--sudo", "--host", "10.0.0.1", "10.0.0.2")))
                .isInstanceOf(ParseException.class)
                .hasMessage("sudo must be defined after host");
    }

    @Test
    void portBeforeHostShouldBeRejected() {
        assertThatThrownBy(() -> argumentParser.parseClusterOptionsAndCreateClusterButton(
                commandLine("--port", "22", "--host", "10.0.0.1", "10.0.0.2")))
                .isInstanceOf(ParseException.class)
                .hasMessage("port must be defined after host");
    }

    @Test
    void nonNumericHostPortShouldBeRejected() {
        assertThatThrownBy(() -> argumentParser.parseClusterOptionsAndCreateClusterButton(
                commandLine("--host", "10.0.0.1:ssh", "10.0.0.2")))
                .isInstanceOf(ParseException.class)
                .hasMessage("could not parse host option");
    }

    @Test
    void hostsShouldBeAssignedToTheClusterDefinedBeforeThem() throws ParseException {
        when(hostFactory.createInstance()).thenReturn(host1, host2, mock(Host.class),
                                                      mock(Host.class));

        argumentParser.parseClusterOptionsAndCreateClusterButton(commandLine(
                "--cluster", "c1", "--host", "10.0.0.1", "10.0.0.2",
                "--cluster", "c2", "--host", "10.0.0.3", "10.0.0.4"));

        final List<Cluster> clusterList = List.copyOf(clusters.getClusterSet());
        assertThat(clusterList).extracting(Cluster::getName).containsExactly("c1", "c2");
        assertThat(clusterList.get(0).getHosts()).containsExactly(host1, host2);
        assertThat(clusterList.get(1).getHosts()).hasSize(2).doesNotContain(host1, host2);
    }

    private void parse(final String... args) {
        argumentParser.parseOptionsAndReturnAutoArguments(args);
    }

    private static CommandLine commandLine(final String... args) throws ParseException {
        final Options options = new Options();
        options.addOption("c", "cluster", true, "");
        final Option hostOption = new Option("h", "host", true, "");
        hostOption.setArgs(10000);
        options.addOption(hostOption);
        options.addOption(null, "sudo", false, "");
        options.addOption(null, "user", true, "");
        options.addOption(null, "port", true, "");
        options.addOption(null, "drbdtest", true, "");
        return new PosixParser().parse(options, args);
    }

    private static Cluster newCluster() {
        return new Cluster(null, null, null);
    }
}
