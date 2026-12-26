package lcmc.vm.domain.data;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NetworkDataTest {

    @Test
    void shouldStoreAutostartTrueAsConfigValue() {
        final NetworkData network = new NetworkData("default", "uuid-1", true, "nat", "virbr0", "on", "0", "2");

        assertThat(network.isAutostart()).isTrue();
        assertThat(network.getValue(NetworkData.AUTOSTART).getValueForConfig()).isEqualTo("true");
    }

    @Test
    void shouldStoreAutostartFalseAsConfigValue() {
        final NetworkData network = new NetworkData("default", "uuid-1", false, null, null, null, null, null);

        assertThat(network.isAutostart()).isFalse();
        assertThat(network.getValue(NetworkData.AUTOSTART).getValueForConfig()).isEqualTo("false");
        assertThat(network.getValue(NetworkData.FORWARD_MODE).isNothingSelected()).isTrue();
    }

    @Test
    void shouldExposeForwardAndBridgeSettings() {
        final NetworkData network = new NetworkData("default", "uuid-1", true, "nat", "virbr0", "on", "0", "2");

        assertThat(network.getForwardMode()).isEqualTo("nat");
        assertThat(network.getBridgeName()).isEqualTo("virbr0");
        assertThat(network.getBridgeSTP()).isEqualTo("on");
        assertThat(network.getBridgeDelay()).isEqualTo("0");
        assertThat(network.getBridgeForwardDelay()).isEqualTo("2");
        assertThat(network.getValue(NetworkData.FORWARD_MODE).getValueForConfig()).isEqualTo("nat");
        assertThat(network.getValue(NetworkData.BRIDGE_NAME).getValueForConfig()).isEqualTo("virbr0");
        assertThat(network.getValue(NetworkData.BRIDGE_STP).getValueForConfig()).isEqualTo("on");
        assertThat(network.getValue(NetworkData.BRIDGE_DELAY).getValueForConfig()).isEqualTo("0");
        assertThat(network.getValue(NetworkData.BRIDGE_FORWARD_DELAY).getValueForConfig()).isEqualTo("2");
    }
}
