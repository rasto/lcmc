package lcmc.cluster.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NetworkTest {
    @Test
    void getAllIPsShouldJoinIpsWithComma() {
        final Network network = new Network("10.0.0.0", new String[]{"10.0.0.1", "10.0.0.2"}, 24);

        assertThat(network.getAllIPs()).isEqualTo("10.0.0.1, 10.0.0.2");
    }

    @Test
    void getAllIPsShouldBeEmptyWithoutIps() {
        assertThat(new Network("10.0.0.0", null, 24).getAllIPs()).isEmpty();
    }

    @Test
    void networksShouldBeEqualByNameOnly() {
        final Network network = new Network("10.0.0.0", new String[]{"10.0.0.1"}, 24);
        final Network sameName = new Network("10.0.0.0", new String[]{"10.0.0.9"}, 16);
        final Network otherName = new Network("10.1.0.0", new String[]{"10.0.0.1"}, 24);

        assertThat(network).isEqualTo(sameName);
        assertThat(network.hashCode()).isEqualTo(sameName.hashCode());
        assertThat(network).isNotEqualTo(otherName);
        assertThat(network).isNotEqualTo(null);
        assertThat(network).isNotEqualTo("10.0.0.0");
    }
}
