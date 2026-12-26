package lcmc.drbd.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.common.domain.StringValue;

@ExtendWith(MockitoExtension.class)
class DrbdVolumeTest {
    @Test
    void drbdDeviceShouldAlsoBeStoredAsDeviceValue() {
        final DrbdVolume drbdVolume = new DrbdVolume("0");

        drbdVolume.setDrbdDevice("/dev/drbd3");

        assertThat(drbdVolume.getName()).isEqualTo("0");
        assertThat(drbdVolume.getDeviceName()).isEqualTo("/dev/drbd3");
        assertThat(drbdVolume.getValue("device")).isEqualTo(new StringValue("/dev/drbd3"));
    }
}
