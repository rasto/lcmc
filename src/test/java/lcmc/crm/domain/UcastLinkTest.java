package lcmc.crm.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.net.UnknownHostException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.common.domain.Value;
import lcmc.drbd.domain.NetInterface;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class UcastLinkTest {
    @Mock
    private Host host;

    @Test
    void stringRepresentationsUseHostAndInterfaceName() throws UnknownHostException {
        given(host.getName()).willReturn("node1");
        final UcastLink ucastLink = new UcastLink(host, createNetInterface());

        assertThat(ucastLink.toString()).isEqualTo("node1:eth0");
        assertThat(ucastLink.getValueForGui()).isEqualTo("node1:eth0");
    }

    @Test
    void configValueIsInterfaceName() throws UnknownHostException {
        final UcastLink ucastLink = new UcastLink(host, createNetInterface());

        assertThat(ucastLink.getInterface()).isEqualTo("eth0");
        assertThat(ucastLink.getValueForConfig()).isEqualTo("eth0");
        assertThat(ucastLink.getValueForConfigWithUnit()).isEqualTo("eth0");
        assertThat(ucastLink.getIp()).isEqualTo("10.0.0.1");
        assertThat(ucastLink.getHost()).isSameAs(host);
        assertThat(ucastLink.getUnit()).isNull();
        assertThat(ucastLink.isNothingSelected()).isFalse();
    }

    @Test
    void linkWithoutInterfaceIsNothingSelected() {
        final UcastLink ucastLink = new UcastLink(host, null);

        assertThat(ucastLink.isNothingSelected()).isTrue();
        assertThat(ucastLink.getNothingSelected()).isEqualTo(Value.NOTHING_SELECTED);
    }

    private NetInterface createNetInterface() throws UnknownHostException {
        return new NetInterface("eth0", "10.0.0.1", 24, false, NetInterface.AddressFamily.IPV4);
    }
}
