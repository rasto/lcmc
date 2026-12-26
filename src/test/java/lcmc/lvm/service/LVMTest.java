package lcmc.lvm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.infrastructure.ssh.ExecCommandConfig;
import lcmc.cluster.infrastructure.ssh.SshOutput;
import lcmc.common.domain.Application;
import lcmc.common.domain.util.Tools;
import lcmc.host.domain.Host;
import lcmc.host.domain.parser.HostParser;

@ExtendWith(MockitoExtension.class)
class LVMTest {
    private static final String DIST_COMMAND = "@DMCSUDO@lvm-command";
    private static final Application.RunMode LIVE = Application.RunMode.LIVE;

    @Mock
    private Host host;
    @Mock
    private HostParser hostParser;
    @Captor
    private ArgumentCaptor<Map<String, String>> replaceHash;
    @Captor
    private ArgumentCaptor<String> progressText;

    @BeforeEach
    void setUp() {
        when(host.getHostParser()).thenReturn(hostParser);
    }

    @Test
    void resizeShouldReplaceSizeAndDevice() {
        givenCommandExitCode("LVM.resize", 0);

        assertThat(LVM.resize(host, "/dev/vg0/lv0", "10G", LIVE)).isTrue();

        verify(hostParser).getDistCommand(eq("LVM.resize"), replaceHash.capture());
        assertThat(replaceHash.getValue()).containsOnly(Map.entry("@SIZE@", "10G"),
                                                        Map.entry("@DEVICE@", "/dev/vg0/lv0"));
    }

    @Test
    void pvCreateShouldReplaceDevice() {
        givenCommandExitCode("LVM.pvcreate", 0);

        assertThat(LVM.pvCreate(host, "/dev/sdb", LIVE)).isTrue();

        verify(hostParser).getDistCommand(eq("LVM.pvcreate"), replaceHash.capture());
        assertThat(replaceHash.getValue()).containsOnly(Map.entry("@DEVICE@", "/dev/sdb"));
    }

    @Test
    void pvRemoveShouldReplaceDevice() {
        givenCommandExitCode("LVM.pvremove", 0);

        assertThat(LVM.pvRemove(host, "/dev/sdb", LIVE)).isTrue();

        verify(hostParser).getDistCommand(eq("LVM.pvremove"), replaceHash.capture());
        assertThat(replaceHash.getValue()).containsOnly(Map.entry("@DEVICE@", "/dev/sdb"));
    }

    @Test
    void vgRemoveShouldReplaceVolumeGroupName() {
        givenCommandExitCode("LVM.vgremove", 0);

        assertThat(LVM.vgRemove(host, "vg0", LIVE)).isTrue();

        verify(hostParser).getDistCommand(eq("LVM.vgremove"), replaceHash.capture());
        assertThat(replaceHash.getValue()).containsOnly(Map.entry("@VGNAME@", "vg0"));
    }

    @Test
    void lvRemoveShouldReplaceDevice() {
        givenCommandExitCode("LVM.lvremove", 0);

        assertThat(LVM.lvRemove(host, "/dev/vg0/lv0", LIVE)).isTrue();

        verify(hostParser).getDistCommand(eq("LVM.lvremove"), replaceHash.capture());
        assertThat(replaceHash.getValue()).containsOnly(Map.entry("@DEVICE@", "/dev/vg0/lv0"));
    }

    @Test
    void lvCreateShouldReplaceNameGroupAndSize() {
        givenCommandExitCode("LVM.lvcreate", 0);

        assertThat(LVM.lvCreate(host, "lv0", "vg0", "5G", LIVE)).isTrue();

        verify(hostParser).getDistCommand(eq("LVM.lvcreate"), replaceHash.capture());
        assertThat(replaceHash.getValue()).containsOnly(Map.entry("@LVNAME@", "lv0"),
                                                        Map.entry("@VGNAME@", "vg0"),
                                                        Map.entry("@SIZE@", "5G"));
    }

    @Test
    void vgCreateShouldJoinPhysicalVolumesWithSpaces() {
        givenCommandExitCode("LVM.vgcreate", 0);

        assertThat(LVM.vgCreate(host, "vg0", List.of("/dev/sdb", "/dev/sdc"), LIVE)).isTrue();

        verify(hostParser).getDistCommand(eq("LVM.vgcreate"), replaceHash.capture());
        assertThat(replaceHash.getValue()).containsOnly(Map.entry("@PVNAMES@", "/dev/sdb /dev/sdc"),
                                                        Map.entry("@VGNAME@", "vg0"));
    }

    @Test
    void createLVSnapshotShouldReplaceNameDeviceAndSize() {
        givenCommandExitCode("LVM.lvsnapshot", 0);

        assertThat(LVM.createLVSnapshot(host, "snap0", "/dev/vg0/lv0", "1G", LIVE)).isTrue();

        verify(hostParser).getDistCommand(eq("LVM.lvsnapshot"), replaceHash.capture());
        assertThat(replaceHash.getValue()).containsOnly(Map.entry("@LVNAME@", "snap0"),
                                                        Map.entry("@DEVICE@", "/dev/vg0/lv0"),
                                                        Map.entry("@SIZE@", "1G"));
    }

    @Test
    void commandShouldFailOnNonZeroExitCode() {
        givenCommandExitCode("LVM.lvremove", 5);

        assertThat(LVM.lvRemove(host, "/dev/vg0/lv0", LIVE)).isFalse();
    }

    @Test
    void progressTextShouldShowCommandWithoutSudoPlaceholder() {
        givenCommandExitCode("LVM.pvcreate", 0);

        LVM.pvCreate(host, "/dev/sdb", LIVE);

        verify(host).captureCommandProgressIndicator(progressText.capture(), any(ExecCommandConfig.class));
        assertThat(progressText.getValue()).isEqualTo(Tools.getString("LVM.ExecutingCommand") + "  lvm-command...");
    }

    private void givenCommandExitCode(final String commandKey, final int exitCode) {
        when(hostParser.getDistCommand(eq(commandKey), any(Map.class))).thenReturn(DIST_COMMAND);
        when(host.captureCommandProgressIndicator(anyString(), any(ExecCommandConfig.class)))
                .thenReturn(new SshOutput("", exitCode));
    }
}
