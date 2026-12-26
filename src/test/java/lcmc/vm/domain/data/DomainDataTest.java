package lcmc.vm.domain.data;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DomainDataTest {

    private final DomainData domainData = new DomainData("dom1");

    @Test
    void shouldStartStoppedWithoutDevicesAndRemotePort() {
        assertThat(domainData.getDomainName()).isEqualTo("dom1");
        assertThat(domainData.getRemotePort()).isEqualTo(-1);
        assertThat(domainData.isAutoport()).isFalse();
        assertThat(domainData.isRunning()).isFalse();
        assertThat(domainData.isSuspended()).isFalse();
        assertThat(domainData.getDisksMap()).isEmpty();
        assertThat(domainData.getFilesystemsMap()).isEmpty();
        assertThat(domainData.getInterfacesMap()).isEmpty();
        assertThat(domainData.getInputDevsMap()).isEmpty();
        assertThat(domainData.getGraphicsDevsMap()).isEmpty();
        assertThat(domainData.getSoundsMap()).isEmpty();
        assertThat(domainData.getSerialsMap()).isEmpty();
        assertThat(domainData.getParallelsMap()).isEmpty();
        assertThat(domainData.getVideosMap()).isEmpty();
    }

    @Test
    void shouldStoreOverwriteAndRemoveParameters() {
        domainData.setParameter("vcpu", "1");
        domainData.setParameter("vcpu", "2");
        domainData.setParameter("memory", "1024");

        domainData.removeParameter("memory");

        assertThat(domainData.getValue("vcpu")).isEqualTo("2");
        assertThat(domainData.getValue("memory")).isNull();
        assertThat(domainData.getValue("unknown")).isNull();
    }
}
