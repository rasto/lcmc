package lcmc.drbd.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.Exceptions;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;

@ExtendWith(MockitoExtension.class)
class DrbdProxyTest {
    private final DrbdXml drbdXml = new DrbdXml(null, null);
    private final Map<String, Value> nameValueMap = new HashMap<>();

    @Test
    void textWithoutProxyShouldNotBeProxy() throws Exceptions.DrbdConfigException {
        assertThat(DrbdProxy.parse(drbdXml, "net { protocol C; }", nameValueMap)).isFalse();
        assertThat(nameValueMap).isEmpty();
    }

    @Test
    void proxySectionShouldBeParsedIntoNameValues() throws Exceptions.DrbdConfigException {
        final boolean isProxy = DrbdProxy.parse(drbdXml, "garbage proxy { memlimit 100; read-loops 5; compression on; }",
                nameValueMap);

        assertThat(isProxy).isTrue();
        assertThat(nameValueMap).containsEntry("memlimit", new StringValue("100"))
                                .containsEntry("read-loops", new StringValue("5"))
                                .containsEntry("compression", new StringValue("on"))
                                .hasSize(3);
    }

    @Test
    void statementWithoutValueShouldBeBooleanYes() throws Exceptions.DrbdConfigException {
        DrbdProxy.parse(drbdXml, "proxy { verbose; }", nameValueMap);

        assertThat(nameValueMap).containsEntry("verbose", DrbdXml.CONFIG_YES);
    }

    @Test
    void pluginStatementsShouldBePrefixedAndMultiWordValuesJoined() throws Exceptions.DrbdConfigException {
        DrbdProxy.parse(drbdXml, "proxy { plugin { zlib level 9; lzma; } }", nameValueMap);

        assertThat(nameValueMap).containsEntry(DrbdProxy.PLUGIN_PARAM_PREFIX + "zlib", new StringValue("level 9"))
                                .containsEntry(DrbdProxy.PLUGIN_PARAM_PREFIX + "lzma", DrbdXml.CONFIG_YES)
                                .hasSize(2);
    }

    @Test
    void statementsAfterPluginShouldNotBePrefixed() throws Exceptions.DrbdConfigException {
        DrbdProxy.parse(drbdXml, "proxy { plugin { lzma; } memlimit 16; }", nameValueMap);

        assertThat(nameValueMap).containsEntry("plugin-lzma", DrbdXml.CONFIG_YES)
                                .containsEntry("memlimit", new StringValue("16"));
    }

    private static Stream<Arguments> malformedProxySections() {
        return Stream.of(Arguments.of("proxy memlimit 100; }", "proxy config: unexpected token: memlimit/'{'"),
                Arguments.of("proxy { memlimit 100", "proxy config: statement error"),
                Arguments.of("proxy { memlimit 100;", "proxy config: parsing error"),
                Arguments.of("proxy { plugin lzma; } }", "proxy plugin config: unexpected token: lzma;/'{'"),
                Arguments.of("proxy { plugin { lzma;", "proxy plugin config: parsing error"));
    }

    @ParameterizedTest
    @MethodSource("malformedProxySections")
    void malformedProxySectionShouldThrow(final String text, final String expectedMessage) {
        assertThatThrownBy(() -> DrbdProxy.parse(drbdXml, text, nameValueMap))
                .isInstanceOf(Exceptions.DrbdConfigException.class)
                .hasMessage(expectedMessage);
    }
}
