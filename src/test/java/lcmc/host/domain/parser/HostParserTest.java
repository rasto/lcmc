package lcmc.host.domain.parser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.awt.geom.Point2D;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.google.common.collect.Lists;

import lcmc.HwEventBus;
import lcmc.cluster.domain.Cluster;
import lcmc.common.domain.Application;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.util.Tools;
import lcmc.drbd.domain.BlockDevice;
import lcmc.drbd.domain.DrbdHost;
import lcmc.drbd.domain.NetInterface;
import lcmc.event.HwBlockDevicesChangedEvent;
import lcmc.event.HwBlockDevicesDiskSpaceEvent;
import lcmc.event.HwBridgesChangedEvent;
import lcmc.event.HwDrbdStatusChangedEvent;
import lcmc.event.HwFileSystemsChangedEvent;
import lcmc.event.HwMountPointsChangedEvent;
import lcmc.event.HwNetInterfacesChangedEvent;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class HostParserTest {
    private static final String DEBIAN_VERSION_INFO =
            "version-info\nLinux\nx86_64\n3.16.0-4-amd64\n8.6\ndebian\ndebian\n8.6";

    @Mock
    private Host host;
    @Mock
    private Host otherHost;
    @Mock
    private Cluster cluster;
    @Mock
    private HwEventBus hwEventBus;
    @Mock
    private Application application;

    private final DrbdHost drbdHost = new DrbdHost();
    private HostParser hostParser;

    @BeforeEach
    void setUp() {
        hostParser = new HostParser(host, drbdHost, hwEventBus, null, null, null, application, new DistributionDetector(host));
    }

    private <T> T postedEvent(final Class<T> eventClass) {
        final ArgumentCaptor<Object> events = ArgumentCaptor.forClass(Object.class);
        verify(hwEventBus, atLeastOnce()).post(events.capture());
        return events.getAllValues().stream().filter(eventClass::isInstance).map(eventClass::cast).findFirst().orElseThrow();
    }

    private static List<String> names(final Iterable<BlockDevice> blockDevices) {
        return Lists.newArrayList(blockDevices).stream().map(BlockDevice::getName).collect(Collectors.toList());
    }

    @Test
    void netInterfacesWithIpShouldBePosted() {
        given(application.isSkipNetInterface("eth0")).willReturn(false);
        given(application.isSkipNetInterface("virbr0")).willReturn(true);

        hostParser.parseHostInfo("net-info\neth0 ipv4 192.168.1.10 24\nvirbr0 ipv4 10.0.0.1 24 bridge\neth9\n");

        final HwNetInterfacesChangedEvent event = postedEvent(HwNetInterfacesChangedEvent.class);
        assertThat(event.getHost()).isSameAs(host);
        assertThat(event.getNetInterfaces()).extracting(NetInterface::getName).containsExactly("eth0");
        assertThat(event.getNetInterfaces().get(0).getNetworkIp()).isEqualTo("192.168.1.0");
    }

    @Test
    void bridgesShouldBePosted() {
        hostParser.parseHostInfo("bridge-info\nbr0\nvirbr0");

        assertThat(postedEvent(HwBridgesChangedEvent.class).getBridges()).containsExactly(new StringValue("br0"),
                new StringValue("virbr0"));
    }

    @Test
    void blockDevicesShouldBeParsed() {
        hostParser.parseHostInfo("disk-info\n"
                                 + "/dev/sda size:1000\n"
                                 + "/dev/sda1 size:500 uuid:u1 mp:/boot fs:ext4 disk-id:ata-1 disk-id:wwn-1\n"
                                 + "/dev/sdb pv:vg0\n"
                                 + "/dev/vg0/lv0 vg:vg0 lv:lv0\n"
                                 + "/dev/drbd0 size:100\n"
                                 + "broken\n");

        final List<BlockDevice> blockDevices = Lists.newArrayList(postedEvent(HwBlockDevicesChangedEvent.class).getBlockDevices());
        assertThat(names(blockDevices)).containsExactly("/dev/sda1", "/dev/sdb", "/dev/vg0/lv0");
        final BlockDevice sda1 = blockDevices.get(0);
        assertThat(sda1.getBlockSize()).isEqualTo("500");
        assertThat(sda1.getDiskUuid()).isEqualTo("u1");
        assertThat(sda1.getMountedOn()).isEqualTo("/boot");
        assertThat(sda1.getFsType()).isEqualTo("ext4");
        assertThat(sda1.getDiskIds()).containsExactlyInAnyOrder("ata-1", "wwn-1");
        assertThat(hostParser.getDrbdBlockDevice("/dev/drbd0").getBlockSize()).isEqualTo("100");
        assertThat(names(hostParser.getDrbdBlockDevices())).containsExactly("/dev/drbd0");
        assertThat(names(hostParser.getPhysicalVolumes())).containsExactly("/dev/sdb");
        assertThat(names(hostParser.getPhysicalVolumes("vg0"))).containsExactly("/dev/sdb");
        assertThat(names(hostParser.getPhysicalVolumes("vg1"))).isEmpty();
        assertThat(names(hostParser.getPhysicalVolumes(null))).isEmpty();
        assertThat(hostParser.getLogicalVolumesFromVolumeGroup("vg0")).containsExactly("lv0");
    }

    @Test
    void volumeGroupsShouldBeParsed() {
        hostParser.parseHostInfo("disk-info\n/dev/vg0/lv0 vg:vg0 lv:lv0\n/dev/vg0/lv1 vg:vg0 lv:lv1\n"
                                 + "vg-info\nvg0 1024\nvg1 2048\nbroken line here");

        assertThat(hostParser.getVolumeGroupNames()).containsExactly("vg0", "vg1");
        assertThat(hostParser.getFreeInVolumeGroup("vg1")).isEqualTo(2048);
        assertThat(hostParser.getFreeInVolumeGroup("unknown")).isZero();
        assertThat(hostParser.getAllLogicalVolumes()).containsExactlyInAnyOrder("lv0", "lv1");
    }

    @Test
    void volumeGroupsOnlyChangeShouldPostBlockDevicesEvent() {
        hostParser.parseHostInfo("vg-info\nvg0 1024");

        assertThat(postedEvent(HwBlockDevicesChangedEvent.class).getBlockDevices()).isEmpty();
    }

    @Test
    void diskSpaceShouldBePosted() {
        hostParser.parseHostInfo("disk-space\n/dev/sda1 42\nnot a number");

        assertThat(postedEvent(HwBlockDevicesDiskSpaceEvent.class).getDiskSpaces()).containsOnlyKeys("/dev/sda1")
                                                                                   .containsEntry("/dev/sda1", "42");
    }

    @Test
    void fileSystemsAndMountPointsShouldBePosted() {
        hostParser.parseHostInfo("filesystems-info\next4\nxfs\nmount-points-info\n/mnt/data");

        assertThat(postedEvent(HwFileSystemsChangedEvent.class).getFileSystems()).containsExactly("ext4", "xfs");
        assertThat(postedEvent(HwMountPointsChangedEvent.class).getMountPoints()).containsExactly("/mnt/", "/mnt/data");
    }

    @Test
    void cryptoKeymapsAndCpuInfoShouldBeStored() {
        hostParser.parseHostInfo("crypto-info\nsha1\nmd5\nqemu-keymaps-info\nen-us\ncpu-map-model-info\nqemu64\n"
                                 + "cpu-map-vendor-info\nIntel");

        assertThat(hostParser.getAvailableCryptoModules()).containsExactly("md5", "sha1");
        assertThat(hostParser.getAvailableQemuKeymaps()).containsExactly(new StringValue("en-us"));
        assertThat(hostParser.getCPUMapModels()).containsExactly(new StringValue("qemu64"));
        assertThat(hostParser.getCPUMapVendors()).containsExactly(new StringValue("Intel"));
        verify(hwEventBus, never()).post(any(HwBlockDevicesChangedEvent.class));
    }

    @Test
    void parsingShouldStopAtErrorAndSkipWarnings() {
        hostParser.parseHostInfo("crypto-info\nWARNING: something\nsha1\nERROR: failed\nmd5");

        assertThat(hostParser.getAvailableCryptoModules()).containsExactly("sha1");
    }

    @Test
    void guiInfoShouldStoreGraphPositions() {
        hostParser.parseHostInfo("gui-info\nhb=ip1;x=10.5;y=20\ndr=dev;x=1\nbroken");

        assertThat(hostParser.getGraphPosition("hb=ip1")).isEqualTo(new Point2D.Double(10.5, 20));
        assertThat(hostParser.getGraphPosition("dr=dev")).isNull();

        hostParser.resetGraphPosition("hb=ip1");

        assertThat(hostParser.getGraphPosition("hb=ip1")).isNull();
    }

    @Test
    void guiOptionsShouldBeGroupedByName() {
        hostParser.parseHostInfo("gui-options-info\nignored\no:vm.boot\nhd\ncdrom\no:empty");

        assertThat(hostParser.getGuiOptions("vm.boot")).containsExactly("hd", "cdrom");
        assertThat(hostParser.getGuiOptions("empty")).isEmpty();
        assertThat(hostParser.getGuiOptions("unknown")).isEmpty();
    }

    @Test
    void installationInfoShouldBeParsed() {
        given(host.getHostname()).willReturn("node1");

        hostParser.parseHostInfo("installation-info\npm:1.1.24\ncs:2.4.5\nais:wrapper\nhb:3.0.6\nhb-lib-path:/opt/hb\n"
                                 + "drbd:8.4.11\ndrbd-mod:8.4.10\ndrbd-loaded:on\ndrbdp-running:on\ncs-running:on\n"
                                 + "cs-rc:on\ncs-init:on\ncs-ais-conf:on\nais-rc:on\nais-init:on\nhb-init:on\nhb-rc:on\n"
                                 + "hb-conf:on\nhb-running:off\npcmk-rc:on\npcmk-running:on\npcmk-init:on\npcmk-svc-ver:0\n"
                                 + "hn:node1");

        assertThat(hostParser.getPacemakerVersion()).isEqualTo("1.1.24");
        assertThat(hostParser.getCorosyncVersion()).isEqualTo("2.4.5");
        assertThat(hostParser.isCorosyncInstalled()).isTrue();
        assertThat(hostParser.isOpenaisWrapper()).isTrue();
        assertThat(hostParser.getHeartbeatVersion()).isEqualTo("3.0.6");
        assertThat(hostParser.getHeartbeatLibPath()).isEqualTo("/opt/hb");
        assertThat(drbdHost.getDrbdUtilVersion()).isEqualTo("8.4.11");
        assertThat(drbdHost.getDrbdModuleVersion()).isEqualTo("8.4.10");
        assertThat(drbdHost.isDrbdLoaded()).isTrue();
        assertThat(drbdHost.isDrbdProxyRunning()).isTrue();
        assertThat(hostParser.isCorosyncRunning()).isTrue();
        assertThat(hostParser.isCorosyncInRc()).isTrue();
        assertThat(hostParser.hasCorosyncInitScript()).isTrue();
        assertThat(hostParser.corosyncOrOpenaisConfigExists()).isTrue();
        assertThat(hostParser.isOpenaisInRc()).isTrue();
        assertThat(hostParser.hasOpenaisInitScript()).isTrue();
        assertThat(hostParser.hasHeartbeatInitScript()).isTrue();
        assertThat(hostParser.isHeartbeatInRc()).isTrue();
        assertThat(hostParser.heartbeatConfigExists()).isTrue();
        assertThat(hostParser.isHeartbeatRunning()).isFalse();
        assertThat(hostParser.isPacemakerInRc()).isTrue();
        assertThat(hostParser.isPacemakerRunning()).isTrue();
        assertThat(hostParser.hasPacemakerInitScript()).isTrue();
        assertThat(hostParser.isPcmkStartedByCorosync()).isTrue();
        assertThat(hostParser.getCorosyncOrHeartbeatRunning()).isTrue();
        verify(host).setHostname("node1");
        verify(host).setName("node1");
    }

    @Test
    void installationInfoWithExtraTokensShouldResetValues() {
        hostParser.parseInstallationInfo("pm:1.1");
        hostParser.parseInstallationInfo("drbd:8.4.11");
        hostParser.parseInstallationInfo("cs-running:on");

        hostParser.parseInstallationInfo("pm:1.1 extra");
        hostParser.parseInstallationInfo("drbd:8.4.11 extra");
        hostParser.parseInstallationInfo("cs-running:on extra");

        assertThat(hostParser.getPacemakerVersion()).isNull();
        assertThat(drbdHost.getDrbdUtilVersion()).isNull();
        assertThat(hostParser.isCorosyncRunning()).isFalse();
        assertThat(hostParser.getCorosyncOrHeartbeatRunning()).isFalse();
    }

    @Test
    void installationInfoWithoutValueShouldBeIgnored() {
        hostParser.parseInstallationInfo("pm:1.1");

        hostParser.parseInstallationInfo("pm");

        assertThat(hostParser.getPacemakerVersion()).isEqualTo("1.1");
    }

    @Test
    void invalidPacemakerServiceVersionShouldBeUnknown() {
        hostParser.parseInstallationInfo("pcmk-svc-ver:0");
        hostParser.parseInstallationInfo("pcmk-svc-ver:x");

        assertThat(hostParser.isPcmkStartedByCorosync()).isFalse();
    }

    @Test
    void runningCommLayerShouldEndStartingState() {
        hostParser.setCommLayerStarting(true);

        hostParser.parseInstallationInfo("cs-running:on");

        assertThat(hostParser.isCommLayerStarting()).isFalse();
    }

    @Test
    void stoppedCommLayerShouldEndStoppingState() {
        hostParser.parseInstallationInfo("hb-running:on");
        hostParser.setCommLayerStopping(true);

        hostParser.parseInstallationInfo("hb-running:on");
        assertThat(hostParser.isCommLayerStopping()).isTrue();

        hostParser.parseInstallationInfo("hb-running:off");
        assertThat(hostParser.isCommLayerStopping()).isFalse();
    }

    @Test
    void runningPacemakerAndProxyShouldEndStartingStates() {
        hostParser.setPacemakerStarting(true);
        hostParser.setDrbdProxyStarting(true);

        hostParser.parseInstallationInfo("pcmk-running:on");
        hostParser.parseInstallationInfo("drbdp-running:on");

        assertThat(hostParser.isPacemakerStarting()).isFalse();
        assertThat(hostParser.isDrbdProxyStarting()).isFalse();
    }

    @Test
    void versionInfoShouldDetectDistribution() {
        hostParser.parseHostInfo(DEBIAN_VERSION_INFO);

        assertThat(hostParser.getDistributionName()).isEqualTo("debian");
        assertThat(hostParser.getDistributionVersion()).isEqualTo("debian-jessie");
        assertThat(hostParser.getDistributionVersionString()).isEqualTo("JESSIE");
        assertThat(hostParser.getArch()).isEqualTo("amd64");
        assertThat(hostParser.getKernelName()).isEqualTo("Linux");
        assertThat(hostParser.getKernelVersion()).isEqualTo("3.16.0-4");
        assertThat(hostParser.getDetectedKernelVersion()).isEqualTo("3.16.0-4-amd64");
        assertThat(hostParser.getDetectedInfo()).isEqualTo("debian 8.6/8.6");
        assertThat(hostParser.getDistFromDistVersion("centos7")).isEqualTo("rhel");
    }

    @Test
    void distStringsShouldComeFromDistResource() {
        hostParser.parseHostInfo(DEBIAN_VERSION_INFO);

        assertThat(hostParser.getLxcLibPath()).isEqualTo("/usr/lib/libvirt");
        assertThat(hostParser.getXenLibPath()).isEqualTo("/usr/lib/xen-default");
        assertThat(hostParser.getDistStrings("ocf:heartbeat:LVM.files")).containsExactly("/etc/lvm/lvm.conf");
        assertThat(hostParser.getDistStrings("no-such-key")).isEmpty();
    }

    @Test
    void distCommandShouldReplaceHashValues() {
        hostParser.parseHostInfo(DEBIAN_VERSION_INFO);
        final java.util.Map<String, String> replaceHash = new java.util.HashMap<>();
        replaceHash.put("@RES-VOL@", "r0/0");
        replaceHash.put("@DRYRUN@", null);

        assertThat(hostParser.getDistCommand("DRBD.attach", replaceHash)).isEqualTo("echo|@DMCSUDO@/sbin/drbdadm  attach r0/0");
    }

    @Test
    void heartbeatLibPathShouldDependOnArch() {
        assertThat(hostParser.getHeartbeatLibPath()).isEqualTo("/usr/lib/heartbeat");

        hostParser.parseHostInfo(DEBIAN_VERSION_INFO.replace("x86_64", "ppc64"));
        assertThat(hostParser.getHeartbeatLibPath()).isEqualTo("/usr/lib/heartbeat");

        hostParser.parseHostInfo(DEBIAN_VERSION_INFO);
        assertThat(hostParser.getHeartbeatLibPath()).isEqualTo("/usr/lib64/heartbeat");
    }

    @ParameterizedTest
    @CsvSource({"8.4.0, true", "9.0.1, true", "8.3.13, false"})
    void volumesShouldBeSupportedSinceDrbd84(final String drbdVersion, final boolean expected) {
        drbdHost.setDrbdUtilVersion(drbdVersion);

        assertThat(hostParser.hasVolumes()).isEqualTo(expected);
    }

    @Test
    void unknownDrbdVersionShouldAssumeVolumes() {
        assertThat(hostParser.hasVolumes()).isTrue();
    }

    @Test
    void proxyResourcesShouldBeParsedForClusterHosts() {
        given(host.getCluster()).willReturn(cluster);
        given(cluster.getProxyHosts()).willReturn(new LinkedHashSet<>(List.of(host, otherHost)));
        given(host.getName()).willReturn("this");
        given(otherHost.getName()).willReturn("other");

        hostParser.parseHostInfo("drbd-proxy-info\nup:r0-other-this\nup:r1-unknown-this\ndown:r2-other-this");

        assertThat(hostParser.isDrbdProxyUp("r0")).isTrue();
        assertThat(hostParser.isDrbdProxyUp("r1")).isFalse();
        assertThat(hostParser.isDrbdProxyUp("r2")).isFalse();
    }

    @Test
    void proxyInfoWithoutClusterShouldBeIgnored() {
        hostParser.parseHostInfo("drbd-proxy-info\nup:r0-other-this");

        assertThat(hostParser.isDrbdProxyUp("r0")).isFalse();
    }

    @Test
    void outputShouldBeExtractedBetweenMarkers() {
        final StringBuffer buffer = new StringBuffer("--hw-info-start--123.0\r\nDATA\n--hw-info-end--\r\nrest");

        assertThat(hostParser.getOutput("hw", buffer)).isEqualTo("DATA\n");
        assertThat(buffer.toString()).isEqualTo("rest");
    }

    @Test
    void outputWithOlderTimestampShouldBeDiscarded() {
        hostParser.getOutput("vm", new StringBuffer("--vm-info-start--200\r\nNEW--vm-info-end--\r\n"));
        final StringBuffer buffer = new StringBuffer("--vm-info-start--100\r\nOLD--vm-info-end--\r\nrest");

        assertThat(hostParser.getOutput("vm", buffer)).isNull();
        assertThat(buffer.toString()).isEqualTo("rest");
    }

    @Test
    void outputWithInvalidTimestampShouldBeDiscarded() {
        assertThat(hostParser.getOutput("drbd", new StringBuffer("--drbd-info-start--abc\r\nX--drbd-info-end--\r\n")))
                .isNull();
    }

    @Test
    void incompleteOutputShouldStayInBuffer() {
        final StringBuffer buffer = new StringBuffer("--hw-info-start--1\r\npartial");

        assertThat(hostParser.getOutput("hw", buffer)).isNull();
        assertThat(buffer.toString()).isEqualTo("--hw-info-start--1\r\npartial");
    }

    @Test
    void replaceVarsShouldReplaceDownloadCredentials() {
        given(application.getDownloadUser()).willReturn("user");
        given(application.getDownloadPassword()).willReturn("secret");

        assertThat(hostParser.replaceVars("get @USER@:@PASSWORD@")).isEqualTo("get user:secret");
    }

    @Test
    void replaceVarsShouldHidePassword() {
        assertThat(hostParser.replaceVars("pass @PASSWORD@", true)).isEqualTo("pass *****");
    }

    @Test
    void replaceVarsShouldReplaceDistributionVariables() {
        hostParser.parseHostInfo(DEBIAN_VERSION_INFO);

        assertThat(hostParser.replaceVars("@KERNELVERSIONDIR@ @DISTRIBUTION@ @ARCH@ @SUPPORTDIR@ @DRBDDIR@")).isEqualTo(
                "3.16.0-4 debian-jessie amd64 support drbd");
    }

    @Test
    void replaceVarsShouldUseStagingSupportDir() {
        given(application.isStagingDrbd()).willReturn(true);

        assertThat(hostParser.replaceVars("@SUPPORTDIR@")).isEqualTo("support/staging");
    }

    @Test
    void replaceVarsShouldReplaceGuiHelper() {
        given(application.isCmdLog()).willReturn(true);
        final String helper = "/usr/local/bin/lcmc-gui-helper-" + Tools.getRelease();

        assertThat(hostParser.replaceVars("@GUI-HELPER@ list")).isEqualTo(helper + " --cmd-log list");
        assertThat(hostParser.replaceVars("@GUI-HELPER-PROG@")).isEqualTo(helper);
    }

    @Test
    void drbdStatusShouldBeStoredAndPosted() {
        hostParser.setDrbdStatusOk(true);

        assertThat(hostParser.isDrbdStatusOk()).isTrue();
        final HwDrbdStatusChangedEvent event = postedEvent(HwDrbdStatusChangedEvent.class);
        assertThat(event.getHost()).isSameAs(host);
        assertThat(event.isDrbdStatusOk()).isTrue();
    }

    @Test
    void serverStatusLatchShouldBeOpenedOnce() {
        assertThat(hostParser.getWaitForServerStatusLatch()).isTrue();

        hostParser.serverStatusLatchDone();
        hostParser.waitForServerStatusLatch();

        assertThat(hostParser.getWaitForServerStatusLatch()).isFalse();
    }
}
