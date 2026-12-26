/*
 * This file is part of LCMC written by Rasto Levrinc.
 *
 * Copyright (C) 2014, Rastislav Levrinc.
 *
 * The LCMC is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License as published
 * by the Free Software Foundation; either version 2, or (at your option)
 * any later version.
 *
 * The LCMC is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with LCMC; see the file COPYING.  If not, write to
 * the Free Software Foundation, 675 Mass Ave, Cambridge, MA 02139, USA.
 */

package lcmc.crm.ui.resource;

import static lcmc.common.domain.Application.RunMode.LIVE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.ui.ClusterBrowser;
import lcmc.common.domain.util.Tools;
import lcmc.common.ui.Info;
import lcmc.common.ui.utils.MenuFactory;
import lcmc.common.ui.utils.MenuItems;
import lcmc.common.ui.utils.MyMenuItem;
import lcmc.common.ui.utils.UpdatableItem;
import lcmc.crm.domain.Service;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class PcmkMultiSelectionMenuTest {
    @Mock
    private PcmkMultiSelectionInfo pcmkMultiSelectionInfoStub;
    @Mock
    private ClusterBrowser clusterBrowserStub;
    @Mock
    private ServiceInfo serviceInfoStub;
    @Mock
    private HostInfo hostInfoStub;
    @Mock
    private Host hostStub;
    private MenuItems menu;
    @Mock
    private MenuFactory menuFactoryStub;
    @InjectMocks
    private PcmkMultiSelectionMenu pcmkMultiSelectionMenu;

    @BeforeEach
    void setUp() {
        final List<Info> selectedInfos = Arrays.asList(serviceInfoStub, hostInfoStub);
        when(pcmkMultiSelectionInfoStub.getBrowser()).thenReturn(clusterBrowserStub);
        when(pcmkMultiSelectionInfoStub.getSelectedInfos()).thenReturn(selectedInfos);
        when(clusterBrowserStub.getClusterHosts()).thenReturn(new Host[]{hostStub});
        menu = new MenuItems(menuFactoryStub, true);
    }

    private MyMenuItem item(String command) {
        return menu.find(pcmkMultiSelectionMenu.getPulldownMenu(pcmkMultiSelectionInfoStub),
                Tools.getString("PcmkMultiSelectionInfo." + command));
    }

    @Test
    void mixedHostStatesOfferBothStandbyDirections() {
        final HostInfo second = mock(HostInfo.class);
        when(pcmkMultiSelectionInfoStub.getSelectedInfos()).thenReturn(List.of(hostInfoStub, second, serviceInfoStub));
        final List<UpdatableItem> items = pcmkMultiSelectionMenu.getPulldownMenu(pcmkMultiSelectionInfoStub);
        final var on = MenuItems.visibility(menu.find(items, Tools.getString("PcmkMultiSelectionInfo.StandByOn")));
        final var off = MenuItems.visibility(menu.find(items, Tools.getString("PcmkMultiSelectionInfo.StandByOff")));
        assertThat(on.check()).isTrue();
        assertThat(off.check()).isFalse();
        when(second.isStandby(LIVE)).thenReturn(true);
        assertThat(on.check()).isTrue();
        assertThat(off.check()).isTrue();
        when(hostInfoStub.isStandby(LIVE)).thenReturn(true);
        assertThat(on.check()).isFalse();
        assertThat(off.check()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"StandByOn", "StandByOff"})
    void standbyRequiresHealthyController(String command) {
        when(clusterBrowserStub.getDCHost()).thenReturn(hostStub);
        when(hostStub.getName()).thenReturn("dc1");
        final var disabled = MenuItems.disabledReason(item(command));
        assertThat(disabled.check()).contains("dc1");
        when(hostStub.isCrmStatusOk()).thenReturn(true);
        assertThat(disabled.check()).isNull();
        when(clusterBrowserStub.crmStatusFailed()).thenReturn(true);
        assertThat(disabled.check()).isEqualTo(ClusterBrowser.UNKNOWN_CLUSTER_STATUS_STRING);
    }

    @ParameterizedTest
    @CsvSource({"StartSelectedResources, AlreadyStarted", "StopSelectedResources, AlreadyStopped"})
    void bulkActionSkipsPlaceholdersNewAndOrphanedServices(String command, String reason) {
        final ServiceInfo placeholder = mock(ServiceInfo.class);
        final ServiceInfo pending = mock(ServiceInfo.class);
        final ServiceInfo orphan = mock(ServiceInfo.class);
        final Service service = new Service("Filesystem");
        final Service newService = new Service("Filesystem");
        final Service orphanedService = new Service("Filesystem");
        when(placeholder.isConstraintPlaceholder()).thenReturn(true);
        when(pending.getService()).thenReturn(newService);
        newService.setNew(true);
        when(orphan.getService()).thenReturn(orphanedService);
        orphanedService.setOrphaned(true);
        when(serviceInfoStub.getService()).thenReturn(service);
        when(pcmkMultiSelectionInfoStub.getSelectedInfos()).thenReturn(
                List.of(placeholder, pending, orphan, serviceInfoStub, hostInfoStub));
        when(clusterBrowserStub.getDCHost()).thenReturn(hostStub);
        final MyMenuItem action = item(command);
        final var disabled = MenuItems.disabledReason(action);
        assertThat(disabled.check()).isNull();
        MenuItems.click(action, Tools.getString("PcmkMultiSelectionInfo." + command));
        for (ServiceInfo skipped : List.of(placeholder, pending, orphan)) {
            verify(skipped, never()).startResource(any(), any());
            verify(skipped, never()).stopResource(any(), any());
        }
        if ("StartSelectedResources".equals(command)) {
            verify(serviceInfoStub).startResource(hostStub, LIVE);
            when(serviceInfoStub.isStarted(LIVE)).thenReturn(true);
        } else {
            verify(serviceInfoStub).stopResource(hostStub, LIVE);
            when(serviceInfoStub.isStopped(LIVE)).thenReturn(true);
        }
        assertThat(disabled.check()).isEqualTo(Tools.getString("ServiceInfo." + reason));
        service.setRemoved(true);
        assertThat(disabled.check()).isEqualTo(service.isAvailableWithText());
        when(clusterBrowserStub.crmStatusFailed()).thenReturn(true);
        assertThat(disabled.check()).isEqualTo(ClusterBrowser.UNKNOWN_CLUSTER_STATUS_STRING);
    }

    @ParameterizedTest
    @CsvSource({"ManageResource, true", "UnmanageResource, false"})
    void managementIgnoresNewResources(String command, boolean manage) {
        final ServiceInfo pending = mock(ServiceInfo.class);
        final Service newService = new Service("IPaddr2");
        newService.setNew(true);
        when(pending.getService()).thenReturn(newService);
        when(pcmkMultiSelectionInfoStub.getSelectedInfos()).thenReturn(List.of(pending, serviceInfoStub, hostInfoStub));
        final Service service = new Service("Filesystem");
        when(serviceInfoStub.getService()).thenReturn(service);
        when(clusterBrowserStub.getDCHost()).thenReturn(hostStub);
        final MyMenuItem action = item(command);
        final var visible = MenuItems.visibility(action);
        final var disabled = MenuItems.disabledReason(action);
        when(serviceInfoStub.isManaged(LIVE)).thenReturn(!manage);
        assertThat(visible.check()).isTrue();
        assertThat(disabled.check()).isNull();
        MenuItems.click(action, Tools.getString("PcmkMultiSelectionInfo." + command));
        verify(serviceInfoStub).setManaged(manage, hostStub, LIVE);
        verify(pending, never()).setManaged(anyBoolean(), any(), any());
        when(serviceInfoStub.isManaged(LIVE)).thenReturn(manage);
        assertThat(visible.check()).isFalse();
        service.setRemoved(true);
        assertThat(disabled.check()).isEqualTo(service.isAvailableWithText());
        when(clusterBrowserStub.crmStatusFailed()).thenReturn(true);
        assertThat(disabled.check()).isEqualTo(ClusterBrowser.UNKNOWN_CLUSTER_STATUS_STRING);
    }

    @Test
    void cleanupNeedsFailureCountAndAvailableServices() {
        final Service service = new Service("Filesystem");
        when(serviceInfoStub.getService()).thenReturn(service);
        when(clusterBrowserStub.getDCHost()).thenReturn(hostStub);
        final MyMenuItem cleanup = item("CleanUpFailedResource");
        final var failed = MenuItems.primaryLabel(cleanup);
        final var disabled = MenuItems.disabledReason(cleanup);
        assertThat(failed.check()).isFalse();
        assertThat(disabled.check()).isNotBlank();
        when(serviceInfoStub.isOneFailed(LIVE)).thenReturn(true);
        when(serviceInfoStub.isOneFailedCount(LIVE)).thenReturn(true);
        assertThat(failed.check()).isTrue();
        assertThat(disabled.check()).isNull();
        MenuItems.click(cleanup, Tools.getString("PcmkMultiSelectionInfo.CleanUpFailedResource"));
        verify(serviceInfoStub).cleanupResource(hostStub, LIVE);
        service.setRemoved(true);
        assertThat(failed.check()).isFalse();
        assertThat(disabled.check()).isEqualTo(service.isAvailableWithText());
        when(clusterBrowserStub.crmStatusFailed()).thenReturn(true);
        assertThat(disabled.check()).isEqualTo(ClusterBrowser.UNKNOWN_CLUSTER_STATUS_STRING);
    }

    @Test
    void migrationRequiresAllSelectedServicesOnSource() {
        final ServiceInfo second = mock(ServiceInfo.class);
        when(pcmkMultiSelectionInfoStub.getSelectedInfos()).thenReturn(List.of(serviceInfoStub, second, hostInfoStub));
        when(hostStub.getName()).thenReturn("node1");
        final Host controller = mock(Host.class);
        when(clusterBrowserStub.getDCHost()).thenReturn(controller);
        final String label = Tools.getString("PcmkMultiSelectionInfo.MigrateFromResource") + " node1";
        final MyMenuItem migrate = menu.find(pcmkMultiSelectionMenu.getPulldownMenu(pcmkMultiSelectionInfoStub), label);
        final var visible = MenuItems.visibility(migrate);
        assertThat(visible.check()).isFalse();
        when(hostStub.isCrmStatusOk()).thenReturn(true);
        when(serviceInfoStub.getService()).thenReturn(new Service("Filesystem"));
        when(second.getService()).thenReturn(new Service("IPaddr2"));
        when(serviceInfoStub.getRunningOnNodes(LIVE)).thenReturn(List.of("NODE1"));
        assertThat(visible.check()).isFalse();
        when(second.getRunningOnNodes(LIVE)).thenReturn(List.of("node2"));
        assertThat(visible.check()).isFalse();
        when(second.getRunningOnNodes(LIVE)).thenReturn(List.of("node2", "node1"));
        assertThat(visible.check()).isTrue();
        MenuItems.click(migrate, label);
        verify(serviceInfoStub).migrateFromResource(controller, "node1", LIVE);
        verify(second).migrateFromResource(controller, "node1", LIVE);
        when(clusterBrowserStub.crmStatusFailed()).thenReturn(true);
        assertThat(visible.check()).isFalse();
    }
}
