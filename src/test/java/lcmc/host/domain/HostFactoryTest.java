package lcmc.host.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.HwEventBus;
import lcmc.cluster.domain.storage.BlockDeviceService;
import lcmc.cluster.infrastructure.ssh.Ssh;
import lcmc.common.domain.Application;
import lcmc.common.ui.main.MainData;
import lcmc.common.ui.main.ProgressIndicator;
import lcmc.common.ui.utils.SwingUtils;
import lcmc.host.ui.HostBrowser;
import lcmc.host.ui.TerminalPanel;
import lcmc.robotest.RoboTest;

@ExtendWith(MockitoExtension.class)
class HostFactoryTest {
    @Mock
    private MainData mainData;
    @Mock
    private HwEventBus hwEventBus;
    @Mock
    private SwingUtils swingUtils;
    @Mock
    private Application application;
    @Mock
    private ProgressIndicator progressIndicator;
    @Mock
    private Hosts allHosts;
    @Mock
    private RoboTest roboTest;
    @Mock
    private BlockDeviceService blockDeviceService;
    @Mock
    private Ssh ssh;
    @Mock
    private HostBrowser hostBrowser;
    @Mock
    private TerminalPanel terminalPanel;

    private HostFactory hostFactory;

    @BeforeEach
    void setUp() {
        hostFactory = new HostFactory(mainData, hwEventBus, swingUtils, application, progressIndicator, allHosts, roboTest,
                blockDeviceService, () -> null, () -> null, () -> ssh, () -> hostBrowser, () -> terminalPanel);
    }

    @Test
    void createdHostShouldBeWiredWithParserBrowserAndTerminal() {
        final Host host = hostFactory.createInstance();

        assertThat(host.getHostParser()).isNotNull();
        assertThat(host.getSSH()).isSameAs(ssh);
        assertThat(host.getBrowser()).isSameAs(hostBrowser);
        assertThat(host.getTerminalPanel()).isSameAs(terminalPanel);
        verify(terminalPanel).initWithHost(host);
        verify(hostBrowser).init(host);
        verify(hwEventBus).register(host.getHostParser());
    }

    @Test
    void createdHostWithIpShouldHaveIpAddress() {
        final Host host = hostFactory.createInstance("10.0.0.7");

        assertThat(host.getIpAddress()).isEqualTo("10.0.0.7");
        assertThat(host.getName()).isEqualTo(Host.DEFAULT_HOSTNAME);
    }
}
