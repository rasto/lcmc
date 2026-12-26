package lcmc.drbd.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.google.common.collect.ImmutableMap;

import lcmc.drbd.ui.DrbdGraph;
import lcmc.drbd.ui.resource.BlockDevInfo;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class DrbdXmlEventTest {
    private static final List<String> OTHER_HOSTS = List.of("host2");

    @Mock
    private Host host;
    @Mock
    private DrbdGraph drbdGraph;
    @Mock
    private BlockDevInfo blockDevInfo;
    @Mock
    private BlockDevInfo otherBlockDevInfo;

    private DrbdXml drbdXml;
    private BlockDevice blockDevice;
    private BlockDevice otherBlockDevice;

    @BeforeEach
    void setUp() {
        drbdXml = new DrbdXml(null, null);
        drbdXml.addDeviceAddResource("/dev/drbd0", "r0");
        drbdXml.addHostDiskMap("r0", "0", ImmutableMap.of("host1", "/dev/sda1", "host2", "/dev/sdb1"));
        blockDevice = new BlockDevice(host, "/dev/sda1");
        otherBlockDevice = new BlockDevice(host, "/dev/sdb1");
    }

    private void givenLocalBlockDevice() {
        given(blockDevInfo.getBlockDevice()).willReturn(blockDevice);
        given(drbdGraph.findBlockDevInfo("host1", "/dev/sda1")).willReturn(blockDevInfo);
    }

    private void givenOtherBlockDevice() {
        given(otherBlockDevInfo.getBlockDevice()).willReturn(otherBlockDevice);
        given(drbdGraph.findBlockDevInfo("host2", "/dev/sdb1")).willReturn(otherBlockDevInfo);
    }

    private boolean parse(final String event) {
        return drbdXml.parseDrbdEvent("host1", OTHER_HOSTS, drbdGraph, event);
    }

    @Test
    void missingOutputOrHostShouldNotUpdate() {
        assertThat(parse(null)).isFalse();
        assertThat(parse("   ")).isFalse();
        assertThat(drbdXml.parseDrbdEvent(null, OTHER_HOSTS, drbdGraph, "1 ST 0 { }")).isFalse();
        verifyNoInteractions(drbdGraph);
    }

    @Test
    void unknownEventShouldNotUpdate() {
        assertThat(parse("something completely different")).isFalse();
    }

    @Test
    void stateEventShouldUpdateBlockDeviceOnlyWhenChanged() {
        givenLocalBlockDevice();
        final String event = "1 ST 0 { cs:Connected st:Primary/Secondary ds:UpToDate/Inconsistent r--- }";

        assertThat(parse(event)).isTrue();
        assertThat(parse(event)).isFalse();

        assertThat(blockDevice.getConnectionState()).isEqualTo("Connected");
        assertThat(blockDevice.getNodeState()).isEqualTo("Primary");
        assertThat(blockDevice.getNodeStateOther()).isEqualTo("Secondary");
        assertThat(blockDevice.getDiskState()).isEqualTo("UpToDate");
        assertThat(blockDevice.getDiskStateOther()).isEqualTo("Inconsistent");
        assertThat(blockDevice.getDrbdBackingDisk()).isEqualTo("/dev/sda1");
        verify(blockDevInfo, times(1)).updateInfo();
    }

    @Test
    void stateEventForUnknownDeviceShouldNotUpdate() {
        assertThat(parse("1 ST 5 { cs:Connected ro:Primary/Secondary ds:UpToDate/UpToDate r--- }")).isFalse();
        verifyNoInteractions(drbdGraph);
    }

    @Test
    void stateEventWithoutBlockDevInfoShouldNotUpdate() {
        assertThat(parse("1 ST 0,r0[0] { cs:Connected ro:Primary/Secondary ds:UpToDate/UpToDate r--- }")).isFalse();
    }

    @Test
    void syncProgressEventShouldUpdateDrbdDeviceOnlyWhenChanged() {
        givenLocalBlockDevice();
        blockDevice.setDrbd(true);

        assertThat(parse("19 SP 0,r0[0] 16.9")).isTrue();
        assertThat(parse("19 SP 0,r0[0] 16.9")).isFalse();

        assertThat(blockDevice.getSyncedProgress()).isEqualTo("16.9");
        verify(blockDevInfo, times(1)).updateInfo();
    }

    @Test
    void syncProgressEventShouldBeIgnoredForNonDrbdDevice() {
        givenLocalBlockDevice();

        assertThat(parse("19 SP 0 16.9")).isFalse();
        assertThat(blockDevice.getSyncedProgress()).isNull();
    }

    @Test
    void splitBrainHelperEventShouldMarkDrbdDeviceOnce() {
        givenLocalBlockDevice();
        blockDevice.setDrbd(true);

        assertThat(parse("19 UH 0 split-brain")).isTrue();
        assertThat(parse("19 UH 0 split-brain")).isFalse();

        assertThat(blockDevice.isSplitBrain()).isTrue();
    }

    @Test
    void otherHelperEventShouldNotUpdate() {
        assertThat(parse("19 UH 0 before-resync-target")).isFalse();
        verifyNoInteractions(drbdGraph);
    }

    @Test
    void driverNotRespondingShouldBeReportedOnlyOnceAfterItWasLoaded() {
        parse("something");

        assertThat(parse("No response from the DRBD driver! Is the module loaded?")).isTrue();
        assertThat(parse("No response from the DRBD driver! Is the module loaded?")).isFalse();
    }

    @Test
    void connectionRoleShouldUpdatePeerBlockDevice() {
        givenOtherBlockDevice();

        assertThat(parse("change connection name:r0 peer-node-id:1 conn-name:host2 role:Primary")).isTrue();

        assertThat(otherBlockDevice.getNodeState()).isEqualTo("Primary");
        assertThat(otherBlockDevice.getDrbdBackingDisk()).isEqualTo("/dev/sdb1");
    }

    @Test
    void peerDiskShouldUpdatePeerBlockDevice() {
        givenOtherBlockDevice();

        assertThat(parse("change peer-device name:r0 peer-node-id:1 conn-name:host2 volume:0 peer-disk:UpToDate")).isTrue();

        assertThat(otherBlockDevice.getDiskState()).isEqualTo("UpToDate");
    }

    @Test
    void nonSplitBrainHelperShouldUpdateWithoutSplitBrain() {
        givenLocalBlockDevice();

        assertThat(parse("response helper name:r0 peer-node-id:1 conn-name:host2 volume:0 helper:before-resync-target"))
                .isTrue();

        assertThat(blockDevice.isSplitBrain()).isFalse();
        verify(blockDevInfo).updateInfo();
    }

    @Test
    void eventForUnknownResourceShouldNotUpdate() {
        assertThat(parse("change resource name:r9 role:Primary")).isFalse();
        verifyNoInteractions(drbdGraph);
    }
}
