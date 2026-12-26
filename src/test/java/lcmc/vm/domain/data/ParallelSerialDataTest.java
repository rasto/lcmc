package lcmc.vm.domain.data;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ParallelSerialDataTest {

    @Test
    void shouldExposeSerialSettingsAsConfigValues() {
        final SerialData serial = new SerialData("tcp", "/dev/pts/1", null, "127.0.0.1", "4555", "connect",
                                                 "10.0.0.1", "4556", "telnet", "0");

        assertThat(serial.getType()).isEqualTo("tcp");
        assertThat(configValue(serial, ParallelSerialData.TYPE)).isEqualTo("tcp");
        assertThat(configValue(serial, ParallelSerialData.SOURCE_PATH)).isEqualTo("/dev/pts/1");
        assertThat(configValue(serial, ParallelSerialData.BIND_SOURCE_HOST)).isEqualTo("127.0.0.1");
        assertThat(configValue(serial, ParallelSerialData.BIND_SOURCE_SERVICE)).isEqualTo("4555");
        assertThat(configValue(serial, ParallelSerialData.CONNECT_SOURCE_MODE)).isEqualTo("connect");
        assertThat(configValue(serial, ParallelSerialData.CONNECT_SOURCE_HOST)).isEqualTo("10.0.0.1");
        assertThat(configValue(serial, ParallelSerialData.CONNECT_SOURCE_SERVICE)).isEqualTo("4556");
        assertThat(configValue(serial, ParallelSerialData.PROTOCOL_TYPE)).isEqualTo("telnet");
        assertThat(configValue(serial, ParallelSerialData.TARGET_PORT)).isEqualTo("0");
    }

    @Test
    void shouldExposeParallelSettingsAsConfigValues() {
        final ParallelData parallel = new ParallelData("pty", "/dev/pts/3", null, null, null, null, null, null, null,
                                                       "1");

        assertThat(parallel.getType()).isEqualTo("pty");
        assertThat(configValue(parallel, ParallelSerialData.SOURCE_PATH)).isEqualTo("/dev/pts/3");
        assertThat(configValue(parallel, ParallelSerialData.TARGET_PORT)).isEqualTo("1");
        assertThat(parallel.getValue(ParallelSerialData.PROTOCOL_TYPE).isNothingSelected()).isTrue();
        assertThat(parallel.getValue(ParallelSerialData.SOURCE_MODE)).isNull();
    }

    private String configValue(final ParallelSerialData data, final String param) {
        return data.getValue(param).getValueForConfig();
    }
}
