package lcmc.drbd.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.domain.storage.BlockDeviceService;
import lcmc.cluster.infrastructure.ssh.ExecCommandConfig;
import lcmc.cluster.infrastructure.ssh.Ssh;
import lcmc.cluster.infrastructure.ssh.SshOutput;
import lcmc.common.domain.Application;
import lcmc.common.domain.ExecCallback;
import lcmc.common.ui.main.MainData;
import lcmc.common.ui.main.ProgressIndicator;
import lcmc.common.ui.utils.SwingUtils;
import lcmc.drbd.domain.DrbdHost;
import lcmc.host.domain.Host;
import lcmc.host.domain.Hosts;
import lcmc.host.domain.parser.DistributionDetector;
import lcmc.host.domain.parser.HostParser;
import lcmc.host.ui.HostBrowser;
import lcmc.host.ui.TerminalPanel;
import lcmc.robotest.RoboTest;

@ExtendWith(MockitoExtension.class)
class DRBDCommandTest {
    private static final Application.RunMode LIVE = Application.RunMode.LIVE;
    private static final Application.RunMode TEST = Application.RunMode.TEST;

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
    private ExecCallback execCallback;
    @Captor
    private ArgumentCaptor<ExecCommandConfig> execCommandConfig;

    private final DrbdHost drbdHost = new DrbdHost();
    private Host host;

    @BeforeEach
    void setUp() {
        host = new Host(drbdHost, terminalPanel, mainData, progressIndicator, ssh, hostBrowser, hosts, application, roboTest,
                blockDeviceService, swingUtils);
        final DistributionDetector distributionDetector = new DistributionDetector(host);
        distributionDetector.detect(List.of("Linux", "x86_64", "3.16.0-4-amd64", "8.6", "debian", "debian", "8.6"));
        host.setHostParser(new HostParser(host, drbdHost, null, null, null, null, application, distributionDetector));
        drbdHost.setDrbdUtilVersion("8.4.11");
        DRBD.getDRBDtest();
    }

    private void givenCommandOutput(final String output, final int exitCode) {
        given(ssh.captureCommand(execCommandConfig.capture())).willReturn(new SshOutput(output, exitCode));
    }

    private String executedCommand() {
        return execCommandConfig.getValue().host(host).getCommand();
    }

    private static Stream<Arguments> liveCommands() {
        return Stream.of(
                Arguments.of((Consumer<Host>) h -> DRBD.attach(h, "r0", "0", LIVE), "echo|@DMCSUDO@/sbin/drbdadm  attach r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.detach(h, "r0", "0", LIVE), "echo|@DMCSUDO@/sbin/drbdadm  detach r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.connect(h, "r0", "0", LIVE),
                        "echo|@DMCSUDO@/sbin/drbdadm  connect r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.disconnect(h, "r0", "0", LIVE),
                        "echo|@DMCSUDO@/sbin/drbdadm  disconnect r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.pauseSync(h, "r0", "0", LIVE),
                        "echo|@DMCSUDO@/sbin/drbdadm  pause-sync r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.resumeSync(h, "r0", "0", LIVE),
                        "echo|@DMCSUDO@/sbin/drbdadm  resume-sync r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.setPrimary(h, "r0", "0", LIVE),
                        "echo|@DMCSUDO@/sbin/drbdadm  primary r0"),
                Arguments.of((Consumer<Host>) h -> DRBD.setSecondary(h, "r0", "0", LIVE),
                        "echo|@DMCSUDO@/sbin/drbdadm  secondary r0"),
                Arguments.of((Consumer<Host>) h -> DRBD.invalidate(h, "r0", "0", LIVE),
                        "@DMCSUDO@/sbin/drbdadm  invalidate r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.discardData(h, "r0", "0", LIVE),
                        "echo|@DMCSUDO@/sbin/drbdadm  -- --discard-my-data connect r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.resize(h, "r0", "0", LIVE), "echo|@DMCSUDO@/sbin/drbdadm  resize r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.verify(h, "r0", "0", LIVE), "echo|@DMCSUDO@/sbin/drbdadm  verify r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.down(h, "r0", "0", LIVE), "echo|@DMCSUDO@/sbin/drbdadm  down r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.up(h, "r0", "0", LIVE), "echo|@DMCSUDO@/sbin/drbdadm  up r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.start(h, LIVE), "@DMCSUDO@/etc/init.d/drbd start"),
                Arguments.of((Consumer<Host>) h -> DRBD.load(h, LIVE), "@DMCSUDO@/sbin/modprobe drbd"),
                Arguments.of((Consumer<Host>) h -> DRBD.stopProxy(h, LIVE), "@DMCSUDO@/etc/init.d/drbdproxy stop"),
                Arguments.of((Consumer<Host>) h -> DRBD.proxyUp(h, "r0", "0", null, LIVE),
                        "@DMCSUDO@/sbin/drbdadm  proxy-up r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.proxyDown(h, "r0", "0", null, LIVE),
                        "@DMCSUDO@/sbin/drbdadm  proxy-down r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.delMinor(h, "/dev/drbd0", LIVE),
                        "@DMCSUDO@/sbin/drbdsetup  /dev/drbd0 del-minor"),
                Arguments.of((Consumer<Host>) h -> DRBD.delConnection(h, "r0", LIVE),
                        "@DMCSUDO@/sbin/drbdsetup  r0 del-resource"),
                Arguments.of((Consumer<Host>) h -> DRBD.createMD(h, "r0", "0", "/dev/sdb1", null, LIVE),
                        "echo -e \"yes\\nyes\"|@DMCSUDO@/sbin/drbdadm  -- --force create-md r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.createMDDestroyData(h, "r0", "0", "/dev/sdb1", null, LIVE),
                        "@DMCSUDO@dd if=/dev/zero of=/dev/sdb1 bs=1024 count=8;"
                        + " echo -e \"yes\\nyes\"|@DMCSUDO@/sbin/drbdadm  -- --force create-md r0/0"),
                Arguments.of((Consumer<Host>) h -> DRBD.adjustApply(h, "r0", "0", null, LIVE),
                        "if [ -e /proc/drbd ]; then echo|@DMCSUDO@/sbin/drbdadm   adjust r0/0; fi"));
    }

    @ParameterizedTest
    @MethodSource("liveCommands")
    void liveCommandShouldBeBuiltWithoutDryRun(final Consumer<Host> drbdAction, final String expectedCommand) {
        givenCommandOutput("", 0);

        drbdAction.accept(host);

        assertThat(executedCommand()).isEqualTo(expectedCommand);
    }

    @Test
    void volumeShouldBeOmittedForDrbdWithoutVolumes() {
        drbdHost.setDrbdUtilVersion("8.3.13");
        givenCommandOutput("", 0);

        DRBD.attach(host, "r0", "0", LIVE);

        assertThat(executedCommand()).isEqualTo("echo|@DMCSUDO@/sbin/drbdadm  attach r0");
    }

    @Test
    void volumeShouldBeOmittedWhenNotSpecified() {
        givenCommandOutput("", 0);

        DRBD.connect(host, "r0", null, LIVE);

        assertThat(executedCommand()).isEqualTo("echo|@DMCSUDO@/sbin/drbdadm  connect r0");
    }

    @ParameterizedTest
    @CsvSource({"0, true", "1, false", "10, false"})
    void commandResultShouldDependOnExitCode(final int exitCode, final boolean expected) {
        givenCommandOutput("", exitCode);

        assertThat(DRBD.attach(host, "r0", "0", LIVE)).isEqualTo(expected);
    }

    @Test
    void liveCommandShouldRunWithProgressIndicatorAndCallback() {
        givenCommandOutput("", 0);

        DRBD.attach(host, "r0", "0", execCallback, LIVE);

        final String progressText = "Executing DRBD command... echo| /sbin/drbdadm  attach r0/0...";
        verify(progressIndicator).startProgressIndicator("unknown", progressText);
        verify(progressIndicator).stopProgressIndicator("unknown", progressText);
        assertThat(execCommandConfig.getValue().getExecCallback()).isSameAs(execCallback);
        assertThat(execCommandConfig.getValue().isCommandVisible()).isTrue();
        assertThat(execCommandConfig.getValue().isOutputVisible()).isTrue();
    }

    @Test
    void adjustApplyShouldNotShowOutput() {
        givenCommandOutput("", 0);

        DRBD.adjustApply(host, "r0", "0", null, LIVE);

        assertThat(execCommandConfig.getValue().isCommandVisible()).isFalse();
        assertThat(execCommandConfig.getValue().isOutputVisible()).isFalse();
    }

    @Test
    void adjustApplyShouldReturnFailureCodeFromOutput() {
        givenCommandOutput("r0: Failure: (102) Local address(port) already in use.\nadditional info", 10);

        assertThat(DRBD.adjustApply(host, "r0", "0", null, LIVE)).isEqualTo(102);
    }

    @Test
    void adjustApplyShouldReturnExitCodeWithoutFailureInOutput() {
        givenCommandOutput("everything fine", 3);

        assertThat(DRBD.adjustApply(host, "r0", "0", null, LIVE)).isEqualTo(3);
    }

    @ParameterizedTest
    @CsvSource({"jfs, jfs -q", "reiserfs, reiserfs -q", "ext4, ext4"})
    void makeFilesystemShouldAddQuietFlagForSomeFilesystems(final String filesystem, final String mkfsSuffix) {
        givenCommandOutput("", 0);

        DRBD.makeFilesystem(host, "/dev/drbd0", filesystem, LIVE);

        assertThat(executedCommand()).startsWith("@DMCSUDO@/sbin/mkfs." + mkfsSuffix + " /dev/drbd0 ");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "8.3.7|echo|@DMCSUDO@/sbin/drbdadm  -- --overwrite-data-of-peer primary r0",
            "8.3.13|echo|@DMCSUDO@/sbin/drbdadm  -- --force primary r0",
            "8.4.11|echo|@DMCSUDO@/sbin/drbdadm  primary r0 --force"})
    void forcePrimaryCommandShouldDependOnDrbdVersion(final String drbdVersion, final String expectedPrefix,
            final String expectedRest) {
        drbdHost.setDrbdUtilVersion(drbdVersion);
        givenCommandOutput("", 0);

        DRBD.forcePrimary(host, "r0", "0", LIVE);

        assertThat(executedCommand()).isEqualTo(expectedPrefix + '|' + expectedRest);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "8.3.13|echo|@DMCSUDO@/sbin/drbdadm  -- --clear-bitmap new-current-uuid r0",
            "8.4.11|echo|@DMCSUDO@/sbin/drbdadm  new-current-uuid r0/0 --clear-bitmap"})
    void skipInitialFullSyncCommandShouldDependOnDrbdVersion(final String drbdVersion, final String expectedPrefix,
            final String expectedRest) {
        drbdHost.setDrbdUtilVersion(drbdVersion);
        givenCommandOutput("", 0);

        DRBD.skipInitialFullSync(host, "r0", "0", LIVE);

        assertThat(executedCommand()).isEqualTo(expectedPrefix + '|' + expectedRest);
    }

    @Test
    void versionDependentCommandsShouldNotRunWithUnknownDrbdVersion() {
        drbdHost.setDrbdUtilVersion(null);

        DRBD.forcePrimary(host, "r0", "0", LIVE);
        DRBD.skipInitialFullSync(host, "r0", "0", LIVE);

        verifyNoInteractions(ssh);
    }

    @Test
    void getGiShouldReturnOutputOnSuccess() {
        givenCommandOutput("ABCD:1234:1:1:1:0:1:0:0:0", 0);

        assertThat(DRBD.getGI(host, "r0", "0", LIVE)).isEqualTo("ABCD:1234:1:1:1:0:1:0:0:0");
        assertThat(executedCommand()).isEqualTo("echo|@DMCSUDO@/sbin/drbdadm  get-gi r0/0");
    }

    @Test
    void getGiShouldReturnNullOnFailure() {
        givenCommandOutput("No valid meta data found", 1);

        assertThat(DRBD.getGI(host, "r0", "0", LIVE)).isNull();
    }

    @Test
    void testModeShouldRunDryRunAndCollectOutput() {
        given(ssh.captureCommand(execCommandConfig.capture())).willReturn(new SshOutput("attach output\n", 0),
                new SshOutput("detach output\n", 0));

        DRBD.attach(host, "r0", "0", TEST);
        assertThat(executedCommand()).isEqualTo("echo|@DMCSUDO@/sbin/drbdadm -d attach r0/0");
        DRBD.detach(host, "r0", "0", TEST);

        assertThat(DRBD.getDRBDtest()).isEqualTo("attach output\ndetach output\n");
        assertThat(DRBD.getDRBDtest()).isNull();
        verifyNoInteractions(progressIndicator);
    }

    @Test
    void testModeShouldUseTestConfigForAdjust() {
        givenCommandOutput("", 0);

        DRBD.adjustApply(host, "r0", "0", null, TEST);

        assertThat(executedCommand()).isEqualTo(
                "if [ -e /proc/drbd ]; then echo|@DMCSUDO@/sbin/drbdadm -d -c /var/lib/drbd/drbd.conf-lcmc-test adjust r0/0; fi");
    }

    @Test
    void commandWithoutDryRunSupportShouldNotRunInTestMode() {
        DRBD.stopProxy(host, TEST);

        verifyNoInteractions(ssh);
        assertThat(DRBD.getDRBDtest()).isNull();
    }

    @Test
    void distCommandShouldReplacePlaceholdersButKeepDryRunMarker() {
        assertThat(DRBD.getDistCommand("DRBD.proxyUp", host, "r0", "1")).isEqualTo(
                "@DMCSUDO@/sbin/drbdadm @DRYRUN@ proxy-up r0/1");
        assertThat(DRBD.getDistCommand("DRBD.proxyUp", host, DRBD.ALL_DRBD_RESOURCES, null)).isEqualTo(
                "@DMCSUDO@/sbin/drbdadm @DRYRUN@ proxy-up all");
    }
}
