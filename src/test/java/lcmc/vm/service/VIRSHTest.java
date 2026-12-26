package lcmc.vm.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.Map;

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
class VIRSHTest {

    @Mock
    private Host host;
    @Mock
    private Host otherHost;
    @Mock
    private HostParser hostParser;

    @Test
    void shouldStartDomain() {
        verifyDomainCommand("VIRSH.Start", VIRSH::start);
    }

    @Test
    void shouldShutdownDomain() {
        verifyDomainCommand("VIRSH.Shutdown", VIRSH::shutdown);
    }

    @Test
    void shouldRebootDomain() {
        verifyDomainCommand("VIRSH.Reboot", VIRSH::reboot);
    }

    @Test
    void shouldDestroyDomain() {
        verifyDomainCommand("VIRSH.Destroy", VIRSH::destroy);
    }

    @Test
    void shouldSuspendDomain() {
        verifyDomainCommand("VIRSH.Suspend", VIRSH::suspend);
    }

    @Test
    void shouldResumeDomain() {
        verifyDomainCommand("VIRSH.Resume", VIRSH::resume);
    }

    @Test
    void shouldUndefineDomain() {
        verifyDomainCommand("VIRSH.Undefine", VIRSH::undefine);
    }

    @Test
    void shouldDefineDomainFromConfig() {
        given(host.getDistCommand(eq("VIRSH.Define"), anyMap())).willReturn("@DMCSUDO@virsh define");
        given(host.isConnected()).willReturn(true);
        given(host.captureCommandProgressIndicator(anyString(), any(ExecCommandConfig.class)))
                .willReturn(new SshOutput("", 0));

        assertThat(VIRSH.define(host, "/etc/libvirt/qemu/dom1.xml", "-c qemu:///system")).isTrue();

        assertThat(capturedReplaceHash(host, "VIRSH.Define")).containsEntry("@CONFIG@", "/etc/libvirt/qemu/dom1.xml")
                                                             .containsEntry("@OPTIONS@", "-c qemu:///system");
        assertThat(capturedCommand(host)).isEqualTo("@DMCSUDO@virsh define");
    }

    @Test
    void shouldReturnFalseWhenCommandFails() {
        given(host.getDistCommand(eq("VIRSH.Start"), anyMap())).willReturn("virsh start");
        given(host.isConnected()).willReturn(true);
        given(host.captureCommandProgressIndicator(anyString(), any(ExecCommandConfig.class)))
                .willReturn(new SshOutput("error", 1));

        assertThat(VIRSH.start(host, "dom1", "")).isFalse();
    }

    @Test
    void shouldNotExecuteCommandOnDisconnectedHost() {
        given(host.getDistCommand(eq("VIRSH.Start"), anyMap())).willReturn("virsh start");
        given(host.isConnected()).willReturn(false);

        assertThat(VIRSH.start(host, "dom1", "")).isTrue();

        verify(host, never()).captureCommandProgressIndicator(anyString(), any(ExecCommandConfig.class));
    }

    @Test
    void shouldReturnDefineCommandWithoutExecutingIt() {
        given(host.getDistCommand(eq("VIRSH.Define"), anyMap())).willReturn("virsh define");

        assertThat(VIRSH.getDefineCommand(host, "/etc/xen/vm/dom1.xml", "--opt")).isEqualTo("virsh define");

        assertThat(capturedReplaceHash(host, "VIRSH.Define")).containsEntry("@CONFIG@", "/etc/xen/vm/dom1.xml")
                                                             .containsEntry("@OPTIONS@", "--opt");
        verify(host, never()).captureCommandProgressIndicator(anyString(), any(ExecCommandConfig.class));
    }

    @Test
    void shouldEnableAutostartOnlyOnSelectedHost() {
        for (final Host h : new Host[]{host, otherHost}) {
            given(h.getDistCommand(eq("VIRSH.Autostart"), anyMap())).willReturn("virsh autostart @VALUE@ dom1");
            given(h.isConnected()).willReturn(true);
            given(h.captureCommandProgressIndicator(anyString(), any(ExecCommandConfig.class)))
                    .willReturn(new SshOutput("", 0));
        }
        given(host.getName()).willReturn("host1");
        given(otherHost.getName()).willReturn("host2");

        VIRSH.setParameters(new Host[]{host, otherHost}, "dom1", Map.of("autostart", "host1"), "--opt");

        assertThat(capturedCommand(host)).isEqualTo("virsh autostart  dom1");
        assertThat(capturedCommand(otherHost)).isEqualTo("virsh autostart --disable dom1");
        assertThat(capturedReplaceHash(host, "VIRSH.Autostart")).containsEntry("@DOMAIN@", "dom1")
                                                                .containsEntry("@OPTIONS@", "--opt");
    }

    @Test
    void shouldDisableAutostartWhenNoHostIsSelected() {
        given(host.getDistCommand(eq("VIRSH.Autostart"), anyMap())).willReturn("virsh autostart @VALUE@ dom1");
        given(host.isConnected()).willReturn(true);
        given(host.captureCommandProgressIndicator(anyString(), any(ExecCommandConfig.class)))
                .willReturn(new SshOutput("", 0));
        final Map<String, String> parameters = new java.util.HashMap<>();
        parameters.put("autostart", null);

        VIRSH.setParameters(new Host[]{host}, "dom1", parameters, "");

        assertThat(capturedCommand(host)).isEqualTo("virsh autostart --disable dom1");
    }

    private void verifyDomainCommand(final String command, final DomainCommand domainCommand) {
        given(host.getDistCommand(eq(command), anyMap())).willReturn("@DMCSUDO@virsh " + command);
        given(host.isConnected()).willReturn(true);
        given(host.captureCommandProgressIndicator(anyString(), any(ExecCommandConfig.class)))
                .willReturn(new SshOutput("", 0));

        assertThat(domainCommand.apply(host, "dom1", "-c xen:///")).isTrue();

        assertThat(capturedReplaceHash(host, command)).containsEntry("@DOMAIN@", "dom1")
                                                      .containsEntry("@OPTIONS@", "-c xen:///");
        assertThat(capturedCommand(host)).isEqualTo("@DMCSUDO@virsh " + command);
        final ArgumentCaptor<String> progressText = ArgumentCaptor.forClass(String.class);
        verify(host).captureCommandProgressIndicator(progressText.capture(), any(ExecCommandConfig.class));
        assertThat(progressText.getValue()).endsWith("  virsh " + command + "...");
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> capturedReplaceHash(final Host h, final String command) {
        final ArgumentCaptor<Map<String, String>> replaceHash = ArgumentCaptor.forClass((Class) Map.class);
        verify(h).getDistCommand(eq(command), replaceHash.capture());
        return replaceHash.getValue();
    }

    private String capturedCommand(final Host h) {
        final ArgumentCaptor<ExecCommandConfig> config = ArgumentCaptor.forClass(ExecCommandConfig.class);
        verify(h).captureCommandProgressIndicator(anyString(), config.capture());
        given(h.getHostParser()).willReturn(hostParser);
        given(hostParser.replaceVars(anyString())).willAnswer(invocation -> invocation.getArgument(0));
        return config.getValue().host(h).getCommand();
    }

    @FunctionalInterface
    private interface DomainCommand {
        boolean apply(Host host, String domain, String options);
    }
}
