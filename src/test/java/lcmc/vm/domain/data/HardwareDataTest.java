package lcmc.vm.domain.data;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HardwareDataTest {

    @Test
    void shouldExposeFilesystemSettings() {
        final FilesystemData filesystem = new FilesystemData("mount", "/srv/share", null, "/mnt/share");

        assertThat(filesystem.getType()).isEqualTo("mount");
        assertThat(filesystem.getSourceDir()).isEqualTo("/srv/share");
        assertThat(filesystem.getTargetDir()).isEqualTo("/mnt/share");
        assertThat(configValue(filesystem, FilesystemData.TYPE)).isEqualTo("mount");
        assertThat(configValue(filesystem, FilesystemData.SOURCE_DIR)).isEqualTo("/srv/share");
        assertThat(configValue(filesystem, FilesystemData.SOURCE_NAME)).isNull();
        assertThat(configValue(filesystem, FilesystemData.TARGET_DIR)).isEqualTo("/mnt/share");
    }

    @Test
    void shouldExposeGraphicsSettings() {
        final GraphicsData graphics = new GraphicsData("vnc", "-1", "0.0.0.0", "secret", "en-us", null, null);

        assertThat(graphics.getType()).isEqualTo("vnc");
        assertThat(configValue(graphics, GraphicsData.PORT)).isEqualTo("-1");
        assertThat(configValue(graphics, GraphicsData.LISTEN)).isEqualTo("0.0.0.0");
        assertThat(configValue(graphics, GraphicsData.PASSWD)).isEqualTo("secret");
        assertThat(configValue(graphics, GraphicsData.KEYMAP)).isEqualTo("en-us");
        assertThat(configValue(graphics, GraphicsData.DISPLAY)).isNull();
        assertThat(configValue(graphics, GraphicsData.XAUTH)).isNull();
        assertThat(graphics.getValue(GraphicsData.AUTOPORT)).isNull();
    }

    @Test
    void shouldExposeInputDeviceSettings() {
        final InputDevData input = new InputDevData("tablet", "usb");

        assertThat(input.getType()).isEqualTo("tablet");
        assertThat(input.getBus()).isEqualTo("usb");
        assertThat(configValue(input, InputDevData.TYPE)).isEqualTo("tablet");
        assertThat(configValue(input, InputDevData.BUS)).isEqualTo("usb");
    }

    @Test
    void shouldExposeInterfaceSettings() {
        final InterfaceData iface = new InterfaceData("bridge", "52:54:00:aa:bb:cc", null, "br0", "vnet0", "virtio",
                                                      "/etc/qemu-ifup");

        assertThat(iface.getType()).isEqualTo("bridge");
        assertThat(iface.getSourceNetwork()).isNull();
        assertThat(iface.getSourceBridge()).isEqualTo("br0");
        assertThat(iface.getTargetDev()).isEqualTo("vnet0");
        assertThat(configValue(iface, InterfaceData.MAC_ADDRESS)).isEqualTo("52:54:00:aa:bb:cc");
        assertThat(configValue(iface, InterfaceData.SOURCE_BRIDGE)).isEqualTo("br0");
        assertThat(configValue(iface, InterfaceData.TARGET_DEV)).isEqualTo("vnet0");
        assertThat(configValue(iface, InterfaceData.MODEL_TYPE)).isEqualTo("virtio");
        assertThat(configValue(iface, InterfaceData.SCRIPT_PATH)).isEqualTo("/etc/qemu-ifup");
    }

    @Test
    void shouldExposeSoundSettings() {
        final SoundData sound = new SoundData("ac97");

        assertThat(sound.getModel()).isEqualTo("ac97");
        assertThat(configValue(sound, SoundData.MODEL)).isEqualTo("ac97");
        assertThat(sound.getValue(SoundData.SAVED_MODEL)).isNull();
    }

    @Test
    void shouldExposeVideoSettings() {
        final VideoData video = new VideoData("cirrus", "9216", "1");

        assertThat(video.getModelType()).isEqualTo("cirrus");
        assertThat(configValue(video, VideoData.MODEL_TYPE)).isEqualTo("cirrus");
        assertThat(configValue(video, VideoData.MODEL_VRAM)).isEqualTo("9216");
        assertThat(configValue(video, VideoData.MODEL_HEADS)).isEqualTo("1");
    }

    private String configValue(final HardwareData data, final String param) {
        return data.getValue(param).getValueForConfig();
    }
}
