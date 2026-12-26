package lcmc.crm.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CastAddressTest {

    @Test
    void mcastConfigStringContainsTypeInterfaceAndAddress() {
        final CastAddress castAddress = new CastAddress("mcast", "eth0", "239.0.0.1", null);

        assertThat(castAddress.getConfigString()).isEqualTo("mcast eth0 239.0.0.1");
    }

    @Test
    void ucastConfigStringContainsTypeInterfaceAndAddress() {
        final CastAddress castAddress = new CastAddress("ucast", "eth1", "10.0.0.2", null);

        assertThat(castAddress.getConfigString()).isEqualTo("ucast eth1 10.0.0.2");
    }

    @Test
    void bcastConfigStringIgnoresAddress() {
        final CastAddress castAddress = new CastAddress("bcast", "eth0", "10.0.0.2", "/dev/ttyS0");

        assertThat(castAddress.getConfigString()).isEqualTo("bcast eth0");
    }

    @Test
    void serialConfigStringContainsOnlySerialDevice() {
        final CastAddress castAddress = new CastAddress("serial", "eth0", "10.0.0.2", "/dev/ttyS0");

        assertThat(castAddress.getConfigString()).isEqualTo("serial /dev/ttyS0");
    }

    @Test
    void unknownTypeProducesEmptyConfigString() {
        final CastAddress castAddress = new CastAddress("other", "eth0", "10.0.0.2", "/dev/ttyS0");

        assertThat(castAddress.getConfigString()).isEmpty();
    }

    @Test
    void equalsComparesOnlyFieldsRelevantForTheType() {
        final CastAddress castAddress = new CastAddress("bcast", "eth0", null, null);

        assertThat(castAddress.equals("bcast", "eth0", "1.2.3.4", "/dev/ttyS1")).isTrue();
        assertThat(castAddress.equals("bcast", "eth1", null, null)).isFalse();
        assertThat(castAddress.equals("mcast", "eth0", null, null)).isFalse();
    }
}
