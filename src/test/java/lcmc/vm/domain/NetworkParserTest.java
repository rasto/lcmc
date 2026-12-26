package lcmc.vm.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Node;

import lcmc.common.domain.StringValue;
import lcmc.common.domain.XMLTools;

class NetworkParserTest {

    private final NetworkParser networkParser = new NetworkParser();

    @Test
    void shouldHaveNoNetworksInitially() {
        assertThat(networkParser.getNetworks()).isEmpty();
    }

    @Test
    void shouldParseNetworkName() {
        networkParser.parseNetwork(netNode("<net name='default' config='/etc/default.xml' autostart='true'>"
                                           + "<network><name>default</name><uuid>u1</uuid><forward mode='nat'/>"
                                           + "<bridge name='virbr0' stp='on' delay='0'/><mac address='m'/><ip/>"
                                           + "</network></net>"));

        assertThat(networkParser.getNetworks()).containsExactly(new StringValue("default"));
    }

    @Test
    void shouldIgnoreNetworkWithUnexpectedName() {
        networkParser.parseNetwork(netNode("<net name='default'><network><name>other</name></network></net>"));

        assertThat(networkParser.getNetworks()).isEmpty();
    }

    @Test
    void shouldIgnoreNetWithoutNetworkConfig() {
        networkParser.parseNetwork(netNode("<net name='default'/>"));

        assertThat(networkParser.getNetworks()).isEmpty();
    }

    @Test
    void shouldIgnoreNetworkWithoutName() {
        networkParser.parseNetwork(netNode("<net name='default'><network><uuid>u1</uuid></network></net>"));

        assertThat(networkParser.getNetworks()).isEmpty();
    }

    private Node netNode(final String xml) {
        return XMLTools.getXMLDocument(xml).getDocumentElement();
    }
}
