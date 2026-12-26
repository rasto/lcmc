package lcmc.crm.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AisCastAddressTest {

    @Test
    void mcastConfigStringContainsInterfaceSection() {
        final AisCastAddress address = new AisCastAddress("mcast", "192.168.1.0", "226.94.1.1", "5405");

        assertThat(address.getConfigString(1, "\t")).isEqualTo("\tinterface {\n"
                                                              + "\t\tringnumber: 1\n"
                                                              + "\t\tbindnetaddr: 192.168.1.0\n"
                                                              + "\t\tmcastaddr: 226.94.1.1\n"
                                                              + "\t\tmcastport: 5405\n"
                                                              + "\t}");
    }

    @Test
    void nonMcastConfigStringIsEmpty() {
        final AisCastAddress address = new AisCastAddress("ucast", "192.168.1.0", "226.94.1.1", "5405");

        assertThat(address.getConfigString(0, "  ")).isEmpty();
    }

    @Test
    void equalsMatchesSameMcastValues() {
        final AisCastAddress address = new AisCastAddress("mcast", "192.168.1.0", "226.94.1.1", "5405");

        assertThat(address.equals("\t", "mcast", "192.168.1.0", "226.94.1.1", "5405")).isTrue();
        assertThat(address.equals("\t", "mcast", "192.168.1.0", "226.94.1.1", "5406")).isFalse();
        assertThat(address.equals("\t", "ucast", "192.168.1.0", "226.94.1.1", "5405")).isFalse();
    }

    @Test
    void nonMcastAddressesAreEqualToEachOther() {
        final AisCastAddress address = new AisCastAddress("ucast", "a", "b", "c");

        assertThat(address.equals("\t", "other", "x", "y", "z")).isTrue();
    }
}
