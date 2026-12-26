package lcmc.vm.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.infrastructure.ssh.ExecCommandConfig;
import lcmc.cluster.infrastructure.ssh.SshOutput;
import lcmc.host.domain.Host;
import lcmc.host.domain.parser.HostParser;

@ExtendWith(MockitoExtension.class)
class LinuxFileTest {

    @Mock
    private Host host;
    @Mock
    private HostParser hostParser;

    @Test
    void shouldBeDirectoryWhenTypeIsD() {
        final LinuxFile file = new LinuxFile(null, host, "/var/lib", "d", 1000L, 4096L);

        assertThat(file.isDirectory()).isTrue();
        assertThat(file.isFile()).isTrue();
        assertThat(file.lastModified()).isEqualTo(1000L);
        assertThat(file.length()).isEqualTo(4096L);
    }

    @Test
    void shouldBeReadableExecutableRegularFile() {
        final LinuxFile file = new LinuxFile(null, host, "/var/lib/disk.img", "f", 0L, 0L);

        assertThat(file.isDirectory()).isFalse();
        assertThat(file.isFile()).isTrue();
        assertThat(file.canRead()).isTrue();
        assertThat(file.canExecute()).isTrue();
        assertThat(file.getPath()).isEqualTo("/var/lib/disk.img");
    }

    @Test
    void shouldUpdateTypeTimestampAndLength() {
        final LinuxFile file = new LinuxFile(null, host, "/var/lib/images", "f", 0L, 0L);

        file.update("d", 2000L, 8192L);

        assertThat(file.isDirectory()).isTrue();
        assertThat(file.lastModified()).isEqualTo(2000L);
        assertThat(file.length()).isEqualTo(8192L);
    }

    @Test
    void shouldExistWhenRemoteStatSucceeds() {
        final LinuxFile file = new LinuxFile(null, host, "/var/lib/disk.img", "f", 0L, 0L);
        given(host.captureCommandProgressIndicator(eq("executing..."), any(ExecCommandConfig.class)))
                .willReturn(new SshOutput("", 0));

        assertThat(file.exists()).isTrue();

        final ArgumentCaptor<ExecCommandConfig> config = ArgumentCaptor.forClass(ExecCommandConfig.class);
        verify(host).captureCommandProgressIndicator(eq("executing..."), config.capture());
        given(host.getHostParser()).willReturn(hostParser);
        given(hostParser.replaceVars(anyString())).willAnswer(invocation -> invocation.getArgument(0));
        assertThat(config.getValue().host(host).getCommand()).isEqualTo("@DMCSUDO@stat /var/lib/disk.img 2>/dev/null");
    }

    @Test
    void shouldNotExistWhenRemoteStatFails() {
        final LinuxFile file = new LinuxFile(null, host, "/missing", "f", 0L, 0L);
        given(host.captureCommandProgressIndicator(eq("executing..."), any(ExecCommandConfig.class)))
                .willReturn(new SshOutput("", 1));

        assertThat(file.exists()).isFalse();
    }

    @Test
    void shouldHaveNoParentForRoot() {
        final LinuxFile root = new LinuxFile(null, host, "/", "d", 0L, 0L);

        assertThat(root.getParentFile()).isNull();
    }
}
