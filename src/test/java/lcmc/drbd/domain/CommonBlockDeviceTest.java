package lcmc.drbd.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.common.domain.StringValue;

@ExtendWith(MockitoExtension.class)
class CommonBlockDeviceTest {
    private final CommonBlockDevice commonBlockDevice = new CommonBlockDevice("/dev/sdb");

    @Test
    void deviceValueShouldBeBlockDeviceName() {
        assertThat(commonBlockDevice.getDeviceName()).isEqualTo("/dev/sdb");
        assertThat(commonBlockDevice.getValue("device")).isEqualTo(new StringValue("/dev/sdb"));
    }

    @Test
    void unknownParameterShouldHaveNoValue() {
        assertThat(commonBlockDevice.getValue("size")).isNull();
    }

    @Test
    void possibleChoicesShouldBeEmpty() {
        assertThat(commonBlockDevice.getPossibleChoices("device")).isEmpty();
    }
}
