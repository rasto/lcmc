package lcmc.vm.domain.data;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DiskDataTest {

    @Test
    void shouldExposeConstructorArgumentsAsConfigValues() {
        final DiskData disk = new DiskData("network", "vda", "/img", "/dev/drbd0", "rbd", "pool/image", "mon1, mon2",
                                           "6789, 6790", "admin", "ceph", "secret-uuid", "virtio/disk", "qemu", "raw",
                                           "none", false, false);

        assertThat(configValue(disk, DiskData.TYPE)).isEqualTo("network");
        assertThat(configValue(disk, DiskData.TARGET_DEVICE)).isEqualTo("vda");
        assertThat(configValue(disk, DiskData.SOURCE_FILE)).isEqualTo("/img");
        assertThat(configValue(disk, DiskData.SOURCE_DEVICE)).isEqualTo("/dev/drbd0");
        assertThat(configValue(disk, DiskData.SOURCE_PROTOCOL)).isEqualTo("rbd");
        assertThat(configValue(disk, DiskData.SOURCE_NAME)).isEqualTo("pool/image");
        assertThat(configValue(disk, DiskData.SOURCE_HOST_NAME)).isEqualTo("mon1, mon2");
        assertThat(configValue(disk, DiskData.SOURCE_HOST_PORT)).isEqualTo("6789, 6790");
        assertThat(configValue(disk, DiskData.AUTH_USERNAME)).isEqualTo("admin");
        assertThat(configValue(disk, DiskData.AUTH_SECRET_TYPE)).isEqualTo("ceph");
        assertThat(configValue(disk, DiskData.AUTH_SECRET_UUID)).isEqualTo("secret-uuid");
        assertThat(configValue(disk, DiskData.TARGET_BUS_TYPE)).isEqualTo("virtio/disk");
        assertThat(configValue(disk, DiskData.DRIVER_NAME)).isEqualTo("qemu");
        assertThat(configValue(disk, DiskData.DRIVER_TYPE)).isEqualTo("raw");
        assertThat(configValue(disk, DiskData.DRIVER_CACHE)).isEqualTo("none");
    }

    @Test
    void shouldStoreReadonlyAndShareableFlagsAsTrue() {
        final DiskData disk = new DiskData("file", "hdc", null, null, null, null, null, null, null, null, null,
                                           "ide/cdrom", null, null, null, true, true);

        assertThat(disk.isReadonly()).isTrue();
        assertThat(disk.isShareable()).isTrue();
        assertThat(configValue(disk, DiskData.READONLY)).isEqualTo("True");
        assertThat(configValue(disk, DiskData.SHAREABLE)).isEqualTo("True");
    }

    @Test
    void shouldStoreReadonlyAndShareableFlagsAsFalse() {
        final DiskData disk = new DiskData("file", "hdc", null, null, null, null, null, null, null, null, null,
                                           "ide/cdrom", null, null, null, false, false);

        assertThat(configValue(disk, DiskData.READONLY)).isEqualTo("False");
        assertThat(configValue(disk, DiskData.SHAREABLE)).isEqualTo("False");
    }

    @Test
    void shouldStoreMissingAndEmptyValuesAsNothingSelected() {
        final DiskData disk = new DiskData("file", "hdc", "", null, null, null, null, null, null, null, null,
                                           "ide/cdrom", null, null, null, false, false);

        assertThat(disk.getSourceFile()).isEmpty();
        assertThat(disk.getValue(DiskData.SOURCE_FILE).isNothingSelected()).isTrue();
        assertThat(disk.getValue(DiskData.SOURCE_DEVICE).isNothingSelected()).isTrue();
        assertThat(disk.getValue(DiskData.SAVED_TARGET_DEVICE)).isNull();
    }

    private String configValue(final DiskData disk, final String param) {
        return disk.getValue(param).getValueForConfig();
    }
}
