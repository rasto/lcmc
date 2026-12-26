package lcmc.host.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.awt.Color;
import java.awt.geom.Point2D;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.Exceptions;
import lcmc.cluster.domain.Cluster;
import lcmc.cluster.domain.storage.BlockDeviceService;
import lcmc.cluster.infrastructure.ssh.ExecCommandConfig;
import lcmc.cluster.infrastructure.ssh.Ssh;
import lcmc.cluster.infrastructure.ssh.SshOutput;
import lcmc.common.domain.Application;
import lcmc.common.ui.main.MainData;
import lcmc.common.ui.main.ProgressIndicator;
import lcmc.common.ui.utils.SwingUtils;
import lcmc.drbd.domain.DrbdHost;
import lcmc.host.domain.parser.HostParser;
import lcmc.host.ui.HostBrowser;
import lcmc.host.ui.TerminalPanel;
import lcmc.robotest.RoboTest;

@ExtendWith(MockitoExtension.class)
class HostTest {
    @Mock
    private TerminalPanel terminalPanel;
    @Mock
    private MainData mainData;
    @Mock
    private ProgressIndicator progressIndicator;
    @Mock
    private Ssh ssh;
    @Mock
    private HostBrowser hostBrowser;
    @Mock
    private Hosts hosts;
    @Mock
    private Application application;
    @Mock
    private RoboTest roboTest;
    @Mock
    private BlockDeviceService blockDeviceService;
    @Mock
    private SwingUtils swingUtils;
    @Mock
    private HostParser hostParser;
    @Mock
    private Cluster cluster;
    @Mock
    private Cluster otherCluster;

    private final DrbdHost drbdHost = new DrbdHost();
    private Host host;

    @BeforeEach
    void setUp() {
        host = createHost();
        host.setHostParser(hostParser);
    }

    private Host createHost() {
        return new Host(drbdHost, terminalPanel, mainData, progressIndicator, ssh, hostBrowser, hosts, application, roboTest,
                blockDeviceService, swingUtils);
    }

    @Test
    void nameShouldDefaultToUnknownHostname() {
        assertThat(host.getName()).isEqualTo(Host.DEFAULT_HOSTNAME);
        assertThat(host.toString()).isEqualTo(Host.DEFAULT_HOSTNAME);
        assertThat(host.getValueForGui()).isEqualTo(Host.DEFAULT_HOSTNAME);
        assertThat(host.getValueForConfig()).isEqualTo(Host.DEFAULT_HOSTNAME);
        assertThat(host.getValueForConfigWithUnit()).isEqualTo(Host.DEFAULT_HOSTNAME);
        assertThat(host.isNothingSelected()).isFalse();
        assertThat(host.getUnit()).isNull();
    }

    @Test
    void nameShouldBeLastHopOfHostname() {
        host.setHostname("gateway,node1");

        assertThat(host.getName()).isEqualTo("node1");
    }

    @Test
    void nameShouldFallBackToEnteredHostAndThenIp() {
        host.setHostname(null);
        host.setEnteredHostOrIp("gw,node2");
        assertThat(host.getName()).isEqualTo("node2");

        host.setEnteredHostOrIp("node3");
        assertThat(host.getName()).isEqualTo("node3");

        host.setEnteredHostOrIp(null);
        host.setIpAddress("10.0.0.3");
        assertThat(host.getName()).isEqualTo("10.0.0.3");
    }

    @Test
    void explicitNameShouldWin() {
        host.setHostname("node1");
        host.setName("custom");

        assertThat(host.getName()).isEqualTo("custom");
    }

    @Test
    void changedEnteredHostShouldResetNameIpAndHostname() {
        host.setEnteredHostOrIp("node1");
        host.setName("custom");
        host.setIpAddress("10.0.0.1");
        host.setHostname("node1.example.com");

        host.setEnteredHostOrIp("node2");

        assertThat(host.getEnteredHostOrIp()).isEqualTo("node2");
        assertThat(host.getIpAddress()).isNull();
        assertThat(host.getHostname()).isNull();
        assertThat(host.getName()).isEqualTo("node2");
        verify(ssh).disconnect();
    }

    @Test
    void sameEnteredHostShouldKeepName() {
        host.setEnteredHostOrIp("node1");
        host.setName("custom");

        host.setEnteredHostOrIp("node1");

        assertThat(host.getName()).isEqualTo("custom");
    }

    @Test
    void changingIpAddressShouldDisconnect() {
        host.setIpAddress("10.0.0.1");
        verify(ssh, never()).disconnect();

        host.setIpAddress("10.0.0.1");
        verify(ssh, never()).disconnect();

        host.setIpAddress("10.0.0.2");
        verify(ssh).disconnect();
    }

    @Test
    void clearingIpAddressShouldDisconnect() {
        host.setIpAddress("10.0.0.1");

        host.setIpAddress(null);

        verify(ssh).disconnect();
        assertThat(host.getIpAddress()).isNull();
    }

    @Test
    void changingUsernameShouldDisconnect() {
        host.setUsername("root");
        host.setUsername("root");
        verify(ssh, never()).disconnect();

        host.setUsername("admin");
        verify(ssh).disconnect();
    }

    @Test
    void changingSshPortShouldDisconnect() {
        host.setSSHPort("22");
        host.setSSHPort("22");
        verify(ssh, never()).disconnect();

        host.setSSHPort("2222");

        verify(ssh).disconnect();
        assertThat(host.getSSHPort()).isEqualTo("2222");
        assertThat(host.getSSHPortInt()).isEqualTo(2222);
    }

    @Test
    void ipsShouldBeSplitByHop() {
        assertThat(host.getIp(0)).isNull();
        assertThat(host.getFirstIp()).isNull();

        host.setIpAddress("10.0.0.1,192.168.0.2");

        assertThat(host.getFirstIp()).isEqualTo("10.0.0.1");
        assertThat(host.getIp(0)).isEqualTo("10.0.0.1");
        assertThat(host.getIp(1)).isEqualTo("192.168.0.2");
        assertThat(host.getIp(2)).isNull();
    }

    @Test
    void ipsForHopShouldBeStored() {
        host.setIps(1, new String[]{"10.0.0.1", "10.0.0.2"});

        assertThat(host.getIps(1)).containsExactly("10.0.0.1", "10.0.0.2");
        assertThat(host.getIps(0)).isNull();
    }

    @Test
    void usernameHelpersShouldUseFirstHop() {
        host.setUsername("root,admin");
        host.setHostname("node1");

        assertThat(host.getFirstUsername()).isEqualTo("root");
        assertThat(host.getUserAtHost()).isEqualTo("root,admin@node1");
        assertThat(host.isRoot()).isFalse();

        host.setUsername(Host.ROOT_USER);
        assertThat(host.isRoot()).isTrue();
    }

    @Test
    void sudoCommandWithoutSudoShouldReplacePlaceholderWithSpace() {
        assertThat(host.getSudoCommand("@DMCSUDO@ls", false)).isEqualTo(" ls");

        host.setUseSudo(false);
        assertThat(host.getSudoCommand("@DMCSUDO@ls", false)).isEqualTo(" ls");
    }

    @Test
    void sudoCommandWithSudoShouldUsePrompt() {
        host.setUseSudo(true);

        assertThat(host.isUseSudo()).isTrue();
        assertThat(host.getSudoCommand("@DMCSUDO@ls", false)).isEqualTo("sudo -E -p 'DRBD MC sudo pwd: ' ls");
        assertThat(host.getSudoCommand("@DMCSUDO@ls", true)).isEqualTo("sudo -E -n ls");
    }

    @Test
    void singleHopCommandShouldBeUnchanged() {
        host.setIpAddress("10.0.0.1");
        host.setUsername("root");

        assertThat(host.getHoppedCommand("echo \"hi\"")).isEqualTo("echo \"hi\"");
    }

    @Test
    void multiHopCommandShouldBeWrappedInEscapedSsh() {
        host.setIpAddress("10.0.0.1,10.0.0.2,10.0.0.3");
        host.setUsername("root,admin");

        final String command = host.getHoppedCommand("echo \"hi\"");

        assertThat(command).startsWith("SSH_AGENT_PID=");
        assertThat(command).endsWith("ssh -q -A -tt -o 'StrictHostKeyChecking no' -o 'ForwardAgent yes' -l admin 10.0.0.2 \""
                                     + "ssh -q -A -tt -o 'StrictHostKeyChecking no' -o 'ForwardAgent yes' -l root 10.0.0.3 \\\""
                                     + "echo \\\\\\\"hi\\\\\\\"\\\"\"");
    }

    @Test
    void disconnectShouldForceDisconnectWhenConnectedAndClearVmInfo() {
        given(ssh.isConnected()).willReturn(true);
        host.setVMInfoMD5("md5");

        host.disconnect();

        verify(ssh).forceDisconnect();
        assertThat(host.getVMInfoMD5()).isNull();
    }

    @Test
    void disconnectShouldNotForceDisconnectWhenNotConnected() {
        host.disconnect();

        verify(ssh, never()).forceDisconnect();
    }

    @Test
    void captureCommandWithProgressIndicatorShouldStartAndStopIndicator() {
        final ExecCommandConfig execCommandConfig = new ExecCommandConfig().command("ls");
        final SshOutput sshOutput = new SshOutput("out", 0);
        given(ssh.captureCommand(execCommandConfig)).willReturn(sshOutput);

        assertThat(host.captureCommandProgressIndicator("Listing", execCommandConfig)).isSameAs(sshOutput);

        verify(progressIndicator).startProgressIndicator(Host.DEFAULT_HOSTNAME, "Listing");
        verify(progressIndicator).stopProgressIndicator(Host.DEFAULT_HOSTNAME, "Listing");
    }

    @Test
    void progressIndicatorShouldBeStoppedWhenCommandFails() {
        final ExecCommandConfig execCommandConfig = new ExecCommandConfig().command("ls");
        given(ssh.captureCommand(execCommandConfig)).willThrow(new IllegalStateException("broken"));

        assertThatThrownBy(() -> host.captureCommandProgressIndicator("Listing", execCommandConfig)).isInstanceOf(
                IllegalStateException.class);

        verify(progressIndicator).stopProgressIndicator(Host.DEFAULT_HOSTNAME, "Listing");
    }

    @Test
    void clusterMembershipShouldBeTracked() {
        assertThat(host.isInCluster()).isFalse();

        host.setCluster(cluster);

        assertThat(host.getCluster()).isSameAs(cluster);
        assertThat(host.isInCluster()).isTrue();
        assertThat(host.isInCluster(cluster)).isFalse();
        assertThat(host.isInCluster(otherCluster)).isTrue();

        host.removeFromCluster();

        assertThat(host.isInCluster()).isFalse();
        assertThat(host.isInCluster(otherCluster)).isFalse();
    }

    @Test
    void defaultColorShouldNotBeSaved() {
        assertThat(host.getColor()).isNull();

        host.setColor(Color.BLUE);

        assertThat(host.getColor()).isNull();
        verify(terminalPanel).resetPromptColor();
    }

    @Test
    void savedColorShouldBeReturnedAsRgb() {
        host.setColor(Color.BLUE);

        host.setSavedColor(Integer.toString(Color.RED.getRGB()));

        assertThat(host.getColor()).isEqualTo(Integer.toString(Color.RED.getRGB()));
    }

    @Test
    void invalidSavedColorShouldBeIgnored() {
        host.setSavedHostColorInGraphs(Color.RED);

        host.setSavedColor("not a color");

        assertThat(host.getColor()).isEqualTo(Integer.toString(Color.RED.getRGB()));
    }

    @Test
    void drbdColorsOfDisconnectedHostShouldIncludeErrorColor() {
        assertThat(host.getDrbdColors()).containsExactly(Color.GREEN, Color.RED);
    }

    @Test
    void drbdColorsOfHealthyHostShouldBeOnlyHostColor() {
        given(ssh.isConnected()).willReturn(true);
        given(hostParser.isDrbdStatusOk()).willReturn(true);
        drbdHost.setDrbdLoaded(true);
        host.setSavedHostColorInGraphs(Color.BLUE);

        assertThat(host.getDrbdColors()).containsExactly(Color.BLUE);
    }

    @Test
    void drbdColorsWithoutDrbdStatusShouldIncludeNoStatusColor() {
        given(ssh.isConnected()).willReturn(true);
        given(hostParser.isDrbdStatusOk()).willReturn(false);

        assertThat(host.getDrbdColors()).containsExactly(Color.GREEN, Color.LIGHT_GRAY);
    }

    @Test
    void pacemakerColorsShouldDependOnCrmStatus() {
        assertThat(host.getPmColors()).containsExactly(Color.GREEN, Color.RED);

        given(ssh.isConnected()).willReturn(true);
        assertThat(host.getPmColors()).containsExactly(Color.GREEN, Color.LIGHT_GRAY);

        host.setCrmStatusOk(true);
        assertThat(host.getPmColors()).containsExactly(Color.GREEN);
    }

    @Test
    void crmStatusShouldRequireConnection() {
        host.setCrmStatusOk(true);

        assertThat(host.isCrmStatusOk()).isFalse();
    }

    @Test
    void drbdInfoShouldShowMissingInstallation() {
        assertThat(host.getDrbdInfoAboutInstallation()).isEqualTo("\nDRBD not installed (not loaded)");
        assertThat(host.hasDrbd()).isFalse();
    }

    @Test
    void drbdInfoShouldShowModuleVersionWhenDifferent() {
        drbdHost.setDrbdUtilVersion("8.4.11");
        drbdHost.setDrbdModuleVersion("8.4.10");
        drbdHost.setDrbdLoaded(true);

        assertThat(host.getDrbdInfoAboutInstallation()).isEqualTo("\nDRBD 8.4.11\nDRBD module 8.4.10 (running)");
        assertThat(host.hasDrbd()).isTrue();
        assertThat(host.isDrbdLoaded()).isTrue();
    }

    @Test
    void drbdInfoShouldNotRepeatSameModuleVersion() {
        drbdHost.setDrbdUtilVersion("8.4.11");
        drbdHost.setDrbdModuleVersion("8.4.11");

        assertThat(host.getDrbdInfoAboutInstallation()).isEqualTo("\nDRBD 8.4.11 (not loaded)");
    }

    @Test
    void compatibleDrbdVersionsShouldHaveNoWarning() {
        drbdHost.setDrbdUtilVersion("8.4.11");
        drbdHost.setDrbdModuleVersion("8.4.10");

        assertThat(host.isDrbdUtilCompatibleWithDrbdModule()).isNull();
    }

    @Test
    void incompatibleDrbdVersionsShouldHaveWarning() {
        drbdHost.setDrbdUtilVersion("8.4.11");
        drbdHost.setDrbdModuleVersion("8.3.16");

        assertThat(host.isDrbdUtilCompatibleWithDrbdModule()).isEqualTo(
                "DRBD util and module versions are not compatible: 8.4.11 / 8.3.16");
    }

    @ParameterizedTest
    @CsvSource({"8.4.0, true, false, false", "8.4.11, true, false, true", "9.0.1, false, true, true"})
    void drbdVersionComparisonsShouldUseUtilVersion(final String compareTo, final boolean higherOrEqual,
            final boolean smaller, final boolean smallerOrEqual) throws Exceptions.IllegalVersionException {
        drbdHost.setDrbdUtilVersion("8.4.11");

        assertThat(host.drbdVersionHigherOrEqual(compareTo)).isEqualTo(higherOrEqual);
        assertThat(host.drbdVersionSmaller(compareTo)).isEqualTo(smaller);
        assertThat(host.drbdVersionSmallerOrEqual(compareTo)).isEqualTo(smallerOrEqual);
    }

    @Test
    void unknownDrbdVersionShouldNotBeComparable() {
        assertThatThrownBy(() -> host.drbdVersionHigherOrEqual("8.4")).isInstanceOf(Exceptions.IllegalVersionException.class);
    }

    @Test
    void pacemakerInfoShouldShowHeartbeatOnlyWithoutPacemaker() {
        given(hostParser.getHeartbeatVersion()).willReturn("3.0.6");
        given(hostParser.isHeartbeatRunning()).willReturn(true);

        assertThat(host.getPacemakerInfo()).isEqualTo(" \nHeartbeat 3.0.6 (running/no rc.d)");
    }

    @Test
    void pacemakerInfoShouldBeEmptyWithoutClusterStack() {
        assertThat(host.getPacemakerInfo()).isEmpty();
    }

    @Test
    void pacemakerInfoShouldShowRunningPacemakerAndCorosync() {
        given(ssh.isConnected()).willReturn(true);
        host.setCrmStatusOk(true);
        given(hostParser.getPacemakerVersion()).willReturn("1.1.24");
        given(hostParser.getCorosyncVersion()).willReturn("2.4.5");
        given(hostParser.isCorosyncRunning()).willReturn(true);
        given(hostParser.isCorosyncInRc()).willReturn(true);

        assertThat(host.getPacemakerInfo()).isEqualTo(" \nPacemaker 1.1.24 (running) \nCorosync 2.4.5 (running/rc.d)");
    }

    @Test
    void pacemakerInfoShouldShowStoppedOpenaisAndHeartbeat() {
        given(hostParser.getPacemakerVersion()).willReturn("1.0.9");
        given(hostParser.getHeartbeatVersion()).willReturn("2.1.4");
        given(hostParser.isHeartbeatInRc()).willReturn(true);
        given(hostParser.getOpenaisVersion()).willReturn("0.80");

        assertThat(host.getPacemakerInfo()).isEqualTo(
                " \nPacemaker 1.0.9 (not running) \nOpenais 0.80 (not running) \nHeartbeat 2.1.4 (not running/rc.d)");
    }

    @Test
    void pacemakerInfoShouldShowRunningHeartbeatBeforeCorosync() {
        given(hostParser.getPacemakerVersion()).willReturn("1.1.24");
        given(hostParser.getHeartbeatVersion()).willReturn("3.0.6");
        given(hostParser.isHeartbeatRunning()).willReturn(true);
        given(hostParser.isHeartbeatInRc()).willReturn(true);
        given(hostParser.getCorosyncVersion()).willReturn("2.4.5");
        given(hostParser.isCorosyncRunning()).willReturn(true);

        assertThat(host.getPacemakerInfo()).isEqualTo(
                " \nPacemaker 1.1.24 (not running) \nHeartbeat 3.0.6 (running/rc.d) \nCorosync 2.4.5 (running/no rc.d)");
    }

    @Test
    void graphPositionsShouldBeSavedWithNegativeCoordinatesClamped() {
        final Map<String, Point2D> positions = new LinkedHashMap<>();
        positions.put("hb=ip1", new Point2D.Double(-3, 5));
        positions.put("dr=dev", new Point2D.Double(7.5, -1));

        host.saveGraphPositions(positions);

        verify(ssh).createConfig("hb=ip1;x=0.0;y=5.0\ndr=dev;x=7.5;y=0.0\n", "drbdgui.cf", "/var/lib/heartbeat/", "0600", false,
                null, null);
    }

    @Test
    void hostsShouldBeComparedByName() {
        final Host otherHost = createHost();
        host.setName("alpha");
        otherHost.setName("beta");

        assertThat(host.compareTo(otherHost)).isNegative();
        assertThat(otherHost.compareTo(host)).isPositive();
        otherHost.setName("alpha");
        assertThat(host.compareTo(otherHost)).isZero();
    }
}
