package lcmc.drbd.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.common.domain.StringValue;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class BlockDeviceTest {
    @Mock
    private Host host;
    @Mock
    private Host otherHost;

    private BlockDevice blockDevice;

    @BeforeEach
    void setUp() {
        blockDevice = new BlockDevice(host, "/dev/sda1");
    }

    @Test
    void newBlockDeviceShouldBeAvailableAndNotDrbd() {
        assertThat(blockDevice.getName()).isEqualTo("/dev/sda1");
        assertThat(blockDevice.isDrbd()).isFalse();
        assertThat(blockDevice.isAvailable()).isTrue();
        assertThat(blockDevice.isMounted()).isFalse();
        assertThat(blockDevice.getUsed()).isEqualTo(-1);
    }

    @Test
    void mountedBlockDeviceShouldNotBeAvailable() {
        blockDevice.setMountedOn("/mnt");

        assertThat(blockDevice.isMounted()).isTrue();
        assertThat(blockDevice.isAvailable()).isFalse();
    }

    @Test
    void blockDeviceUsedByCrmShouldNotBeAvailable() {
        blockDevice.setUsedByCRM(true);

        assertThat(blockDevice.isUsedByCRM()).isTrue();
        assertThat(blockDevice.isAvailable()).isFalse();
    }

    @Test
    void physicalVolumeWithVolumeGroupShouldNotBeAvailable() {
        blockDevice.setVgOnPhysicalVolume("vg0");

        assertThat(blockDevice.isPhysicalVolume()).isTrue();
        assertThat(blockDevice.isVolumeGroupOnPhysicalVolume()).isTrue();
        assertThat(blockDevice.isAvailable()).isFalse();
    }

    @Test
    void physicalVolumeWithoutVolumeGroupShouldBeAvailable() {
        blockDevice.setVgOnPhysicalVolume("");

        assertThat(blockDevice.isPhysicalVolume()).isTrue();
        assertThat(blockDevice.isVolumeGroupOnPhysicalVolume()).isFalse();
        assertThat(blockDevice.isAvailable()).isTrue();
    }

    @Test
    void metaDiskShouldNotBeAvailable() {
        final BlockDevice metaDisk = new BlockDevice(host, "/dev/sdb1");

        blockDevice.setMetaDisk(metaDisk);

        assertThat(blockDevice.getMetaDisk()).isSameAs(metaDisk);
        assertThat(metaDisk.isDrbdMetaDisk()).isTrue();
        assertThat(metaDisk.getMetaDiskOfBlockDevices()).containsExactly(blockDevice);
        assertThat(metaDisk.isAvailable()).isFalse();
    }

    @Test
    void metaDiskShouldBeRegisteredOnlyOnce() {
        final BlockDevice metaDisk = new BlockDevice(host, "/dev/sdb1");

        blockDevice.setMetaDisk(metaDisk);
        blockDevice.setMetaDisk(metaDisk);

        assertThat(metaDisk.getMetaDiskOfBlockDevices()).containsExactly(blockDevice);
    }

    @Test
    void settingDrbdOffShouldResetDrbdStateAndMetaDisk() {
        final BlockDevice metaDisk = new BlockDevice(host, "/dev/sdb1");
        blockDevice.setDrbd(true);
        blockDevice.setMetaDisk(metaDisk);
        blockDevice.setConnectionState("SyncSource");
        blockDevice.setNodeState("Primary");
        blockDevice.setDiskState("UpToDate");
        blockDevice.setSyncedProgressInPercents("50.0");
        blockDevice.setDrbdFlags("r---");

        blockDevice.setDrbd(false);

        assertThat(blockDevice.isDrbd()).isFalse();
        assertThat(blockDevice.getConnectionState()).isNull();
        assertThat(blockDevice.getNodeState()).isNull();
        assertThat(blockDevice.getDiskState()).isNull();
        assertThat(blockDevice.getSyncedProgress()).isNull();
        assertThat(blockDevice.isPausedSync()).isFalse();
        assertThat(blockDevice.getMetaDisk()).isNull();
        assertThat(metaDisk.isDrbdMetaDisk()).isFalse();
    }

    @Test
    void resetDrbdShouldClearStateAndSplitBrain() {
        blockDevice.setConnectionState("Connected");
        blockDevice.setNodeState("Primary");
        blockDevice.setDiskState("UpToDate");
        blockDevice.setSplitBrain(true);

        blockDevice.resetDrbd();

        assertThat(blockDevice.isSplitBrain()).isFalse();
        assertThat(blockDevice.getConnectionState()).isNull();
        assertThat(blockDevice.getNodeState()).isNull();
        assertThat(blockDevice.getDiskState()).isNull();
    }

    @Test
    void offConnectionStateShouldBeIgnored() {
        blockDevice.setConnectionState("WFConnection");

        blockDevice.setConnectionState("Off");

        assertThat(blockDevice.getConnectionState()).isEqualTo("WFConnection");
        assertThat(blockDevice.isWFConnection()).isTrue();
        assertThat(blockDevice.isConnectedOrWF()).isTrue();
        assertThat(blockDevice.isConnected()).isFalse();
    }

    @Test
    void establishedConnectionStateShouldBeShownAsConnected() {
        blockDevice.setConnectionState("Established");

        assertThat(blockDevice.getConnectionState()).isEqualTo("Connected");
    }

    @Test
    void nonSyncingConnectionStateShouldResetSyncProgress() {
        blockDevice.setConnectionState("SyncTarget");
        blockDevice.setSyncedProgressInPercents("10.0");

        blockDevice.setConnectionState("PausedSyncT");
        assertThat(blockDevice.getSyncedProgress()).isEqualTo("10.0");

        blockDevice.setConnectionState("Connected");
        assertThat(blockDevice.getSyncedProgress()).isNull();
    }

    @Test
    void connectedStateShouldClearSplitBrain() {
        blockDevice.setSplitBrain(true);
        blockDevice.setConnectionState("VerifyS");

        assertThat(blockDevice.isConnected()).isTrue();
        assertThat(blockDevice.isSplitBrain()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"SyncSource", "SyncTarget", "PausedSyncS", "PausedSyncT"})
    void syncingStatesShouldBeSyncing(final String connectionState) {
        blockDevice.setNodeState("Secondary");
        blockDevice.setConnectionState(connectionState);

        assertThat(blockDevice.isSyncing()).isTrue();
        assertThat(blockDevice.isVerifying()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"VerifyS", "VerifyT"})
    void verifyingStatesShouldBeVerifying(final String connectionState) {
        blockDevice.setNodeState("Secondary");
        blockDevice.setConnectionState(connectionState);

        assertThat(blockDevice.isVerifying()).isTrue();
        assertThat(blockDevice.isSyncing()).isFalse();
    }

    @Test
    void syncingAndVerifyingShouldRequireNodeState() {
        blockDevice.setConnectionState("VerifyS");
        assertThat(blockDevice.isVerifying()).isFalse();

        blockDevice.setConnectionState("SyncSource");
        assertThat(blockDevice.isSyncing()).isFalse();
    }

    @Test
    void syncSourceAndTargetShouldBeDistinguished() {
        assertThat(blockDevice.isSyncSource()).isFalse();
        assertThat(blockDevice.isSyncTarget()).isFalse();

        blockDevice.setConnectionState("SyncSource");
        assertThat(blockDevice.isSyncSource()).isTrue();
        assertThat(blockDevice.isSyncTarget()).isFalse();

        blockDevice.setConnectionState("SyncTarget");
        assertThat(blockDevice.isSyncSource()).isFalse();
        assertThat(blockDevice.isSyncTarget()).isTrue();
    }

    @Test
    void nodeStateShouldDeterminePrimaryOrSecondary() {
        assertThat(blockDevice.isPrimary()).isFalse();
        assertThat(blockDevice.isSecondary()).isFalse();

        blockDevice.setNodeState("Primary");
        assertThat(blockDevice.isPrimary()).isTrue();
        assertThat(blockDevice.isSecondary()).isFalse();

        blockDevice.setNodeState("Secondary");
        assertThat(blockDevice.isPrimary()).isFalse();
        assertThat(blockDevice.isSecondary()).isTrue();
    }

    @Test
    void nonDrbdDeviceShouldBeAttachedAndNotDiskless() {
        assertThat(blockDevice.isAttached()).isTrue();
        assertThat(blockDevice.isDiskless()).isFalse();
    }

    @Test
    void drbdDeviceWithoutDiskStateShouldBeDiskless() {
        blockDevice.setDrbd(true);

        assertThat(blockDevice.isAttached()).isFalse();
        assertThat(blockDevice.isDiskless()).isTrue();
    }

    @Test
    void drbdDeviceDiskStateShouldDetermineAttachment() {
        blockDevice.setDrbd(true);

        blockDevice.setDiskState("Diskless");
        assertThat(blockDevice.isAttached()).isFalse();
        assertThat(blockDevice.isDiskless()).isTrue();

        blockDevice.setDiskState("UpToDate");
        assertThat(blockDevice.isAttached()).isTrue();
        assertThat(blockDevice.isDiskless()).isFalse();
    }

    @Test
    void pausedSyncShouldBeDetectedFromFlags() {
        assertThat(blockDevice.isPausedSync()).isFalse();

        blockDevice.setDrbdFlags("r---");
        assertThat(blockDevice.isPausedSync()).isFalse();

        blockDevice.setDrbdFlags("r-u-");
        assertThat(blockDevice.isPausedSync()).isTrue();
    }

    @Test
    void isDifferentShouldCompareAllDrbdStates() {
        blockDevice.setConnectionState("Connected");
        blockDevice.setNodeState("Primary");
        blockDevice.setDiskState("UpToDate");
        blockDevice.setDrbdFlags("r---");

        assertThat(blockDevice.isDifferent("Connected", "Primary", "UpToDate", "r---")).isFalse();
        assertThat(blockDevice.isDifferent("WFConnection", "Primary", "UpToDate", "r---")).isTrue();
        assertThat(blockDevice.isDifferent("Connected", "Secondary", "UpToDate", "r---")).isTrue();
        assertThat(blockDevice.isDifferent("Connected", "Primary", "Outdated", "r---")).isTrue();
        assertThat(blockDevice.isDifferent("Connected", "Primary", "UpToDate", "r-u-")).isTrue();
    }

    @Test
    void metaDiskStringShouldBeNullWithoutValues() {
        assertThat(blockDevice.getMetaDiskString(null, "0")).isNull();
        assertThat(blockDevice.getMetaDiskString("internal", null)).isNull();
    }

    @Test
    void flexibleMetaDiskStringShouldNotHaveIndex() {
        assertThat(blockDevice.getMetaDiskString("/dev/sdb1", "Flexible")).isEqualTo("flexible-meta-disk\t/dev/sdb1");
    }

    @Test
    void internalMetaDiskStringShouldNotHaveIndex() {
        assertThat(blockDevice.getMetaDiskString("internal", "0")).isEqualTo("meta-disk\tinternal");
    }

    @Test
    void externalMetaDiskStringShouldHaveIndex() {
        assertThat(blockDevice.getMetaDiskString("/dev/sdb1", "2")).isEqualTo("meta-disk\t/dev/sdb1[2]");
    }

    @Test
    void metaDiskStringShouldBeBuiltFromValues() {
        blockDevice.setValue("DrbdMetaDisk", new StringValue("/dev/sdb1"));
        blockDevice.setValue("DrbdMetaDiskIndex", new StringValue("1"));

        assertThat(blockDevice.getMetaDiskString()).isEqualTo("meta-disk\t/dev/sdb1[1]");
    }

    @Test
    void sectionShouldBeMetaDiskSection() {
        assertThat(blockDevice.getSection("DrbdMetaDisk")).isEqualTo("DRBD Meta Disk");
    }

    @Test
    void swapShouldBeDetectedFromFsType() {
        blockDevice.setFsType("ext4");
        assertThat(blockDevice.isSwap()).isFalse();

        blockDevice.setFsType("swap");
        assertThat(blockDevice.isSwap()).isTrue();
    }

    @Test
    void usedShouldBeParsedAndNullIgnored() {
        blockDevice.setUsed("42");
        blockDevice.setUsed(null);

        assertThat(blockDevice.getUsed()).isEqualTo(42);
    }

    @Test
    void updateFromShouldCopyHardwareProperties() {
        final BlockDevice source = new BlockDevice(host, "/dev/sda1");
        source.setDiskUuid("uuid-1");
        source.setBlockSize("1024");
        source.setMountedOn("/mnt");
        source.setFsType("ext4");
        source.setVolumeGroup("vg0");
        source.setLogicalVolume("lv0");
        source.setVgOnPhysicalVolume("vg1");
        source.setDiskIds(Set.of("id-1"));

        blockDevice.updateFrom(source);

        assertThat(blockDevice.getDiskUuid()).isEqualTo("uuid-1");
        assertThat(blockDevice.getBlockSize()).isEqualTo("1024");
        assertThat(blockDevice.getMountedOn()).isEqualTo("/mnt");
        assertThat(blockDevice.getFsType()).isEqualTo("ext4");
        assertThat(blockDevice.getVolumeGroup()).isEqualTo("vg0");
        assertThat(blockDevice.getLogicalVolume()).isEqualTo("lv0");
        assertThat(blockDevice.getVgOnPhysicalVolume()).isEqualTo("vg1");
        assertThat(blockDevice.getDiskIds()).containsExactly("id-1");
    }

    @Test
    void drbdPhysicalVolumeShouldBeDeterminedByDrbdBlockDevice() {
        assertThat(blockDevice.isDrbdPhysicalVolume()).isFalse();
        assertThat(blockDevice.isDrbdVolumeGroupOnPhysicalVolume()).isFalse();
        final BlockDevice drbdBlockDevice = new BlockDevice(host, "/dev/drbd0");
        drbdBlockDevice.setVolumeGroupOnPhysicalVolume("vg0");

        blockDevice.setDrbdBlockDevice(drbdBlockDevice);

        assertThat(blockDevice.getDrbdBlockDevice()).isSameAs(drbdBlockDevice);
        assertThat(blockDevice.isDrbdPhysicalVolume()).isTrue();
        assertThat(blockDevice.isDrbdVolumeGroupOnPhysicalVolume()).isTrue();
    }

    @Test
    void blockDevicesShouldBeEqualByNameAndHost() {
        final BlockDevice sameDevice = new BlockDevice(host, "/dev/sda1");
        final BlockDevice otherName = new BlockDevice(host, "/dev/sda2");
        final BlockDevice otherHostDevice = new BlockDevice(otherHost, "/dev/sda1");

        assertThat(blockDevice).isEqualTo(sameDevice);
        assertThat(blockDevice.hashCode()).isEqualTo(sameDevice.hashCode());
        assertThat(blockDevice).isNotEqualTo(otherName);
        assertThat(blockDevice).isNotEqualTo(otherHostDevice);
        assertThat(blockDevice).isNotEqualTo(null);
        assertThat(blockDevice).isNotEqualTo("/dev/sda1");
    }
}
