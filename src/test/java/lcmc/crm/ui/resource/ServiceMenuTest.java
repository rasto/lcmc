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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.ui.ClusterBrowser;
import lcmc.common.domain.util.Tools;
import lcmc.common.ui.utils.MenuFactory;
import lcmc.common.ui.utils.MenuItems;
import lcmc.common.ui.utils.MyMenu;
import lcmc.common.ui.utils.MyMenuItem;
import lcmc.common.ui.utils.UpdatableItem;
import lcmc.crm.domain.Service;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class ServiceMenuTest {
    @Mock
    private ServiceInfo serviceInfoStub;
    @Mock
    private ClusterBrowser clusterBrowserStub;
    @Mock
    private Host hostStub;
    @Mock
    private MyMenu menuStub;
    private MenuItems menu;
    @Mock
    private MenuFactory menuFactoryStub;
    @InjectMocks
    private ServiceMenu serviceMenu;

    @BeforeEach
    void setUp() {
        when(serviceInfoStub.getBrowser()).thenReturn(clusterBrowserStub);
        final Host[] hosts = new Host[]{hostStub};
        when(clusterBrowserStub.getClusterHosts()).thenReturn(hosts);
        when(menuFactoryStub.createMenu(any(), any(), any())).thenReturn(menuStub);
        when(menuStub.enablePredicate(any())).thenReturn(menuStub);
        when(hostStub.getName()).thenReturn("node1");
        menu = new MenuItems(menuFactoryStub, true);
    }

    private MyMenuItem item(String name) {
        return menu.find(serviceMenu.getPulldownMenu(serviceInfoStub), Tools.getString("ClusterBrowser.Hb." + name));
    }

    @ParameterizedTest
    @CsvSource({"StartResource, AlreadyStarted", "StopResource, AlreadyStopped"})
    void stateChangesUpdateDisabledReason(String command, String reason) {
        final var disabled = MenuItems.disabledReason(item(command));
        final Service service = new Service("Filesystem");
        when(serviceInfoStub.getService()).thenReturn(service);
        assertThat(disabled.check()).isNull();
        service.setRemoved(true);
        assertThat(disabled.check()).isEqualTo(service.isAvailableWithText());
        if ("StartResource".equals(command)) {
            when(serviceInfoStub.isStarted(LIVE)).thenReturn(true);
        } else {
            when(serviceInfoStub.isStopped(LIVE)).thenReturn(true);
        }
        assertThat(disabled.check()).isEqualTo(Tools.getString("ServiceInfo." + reason));
        when(clusterBrowserStub.crmStatusFailed()).thenReturn(true);
        assertThat(disabled.check()).isEqualTo(ClusterBrowser.UNKNOWN_CLUSTER_STATUS_STRING);
    }

    @Test
    void startAndStopUseCurrentController() {
        final List<UpdatableItem> items = serviceMenu.getPulldownMenu(serviceInfoStub);
        final String start = Tools.getString("ClusterBrowser.Hb.StartResource");
        final String stop = Tools.getString("ClusterBrowser.Hb.StopResource");
        final Host newController = mock(Host.class);
        when(clusterBrowserStub.getDCHost()).thenReturn(hostStub, newController);
        MenuItems.click(menu.find(items, start), start);
        verify(serviceInfoStub).startResource(hostStub, LIVE);
        MenuItems.click(menu.find(items, stop), stop);
        verify(serviceInfoStub).stopResource(newController, LIVE);
    }

    @ParameterizedTest
    @CsvSource({"true, UnmanageResource", "false, ManageResource"})
    void managementActionReversesCurrentState(boolean managed, String command) {
        final MyMenuItem manage = item("ManageResource");
        when(serviceInfoStub.isManaged(LIVE)).thenReturn(managed);
        assertThat(MenuItems.primaryLabel(manage).check()).isEqualTo(!managed);
        when(clusterBrowserStub.getDCHost()).thenReturn(hostStub);
        MenuItems.click(manage, Tools.getString("ClusterBrowser.Hb." + command));
        verify(serviceInfoStub).setManaged(!managed, hostStub, LIVE);
    }

    @Test
    void cleanupRequiresFailureCountAndKnownStatus() {
        final MyMenuItem cleanup = item("CleanUpFailedResource");
        final var disabled = MenuItems.disabledReason(cleanup);
        assertThat(disabled.check()).isNotBlank();
        final Service service = new Service("Filesystem");
        when(serviceInfoStub.getService()).thenReturn(service);
        when(serviceInfoStub.isOneFailedCount(LIVE)).thenReturn(true);
        assertThat(disabled.check()).isNull();
        when(clusterBrowserStub.getDCHost()).thenReturn(hostStub);
        MenuItems.click(cleanup, Tools.getString("ClusterBrowser.Hb.CleanUpResource"));
        verify(serviceInfoStub).cleanupResource(hostStub, LIVE);
        when(clusterBrowserStub.crmStatusFailed()).thenReturn(true);
        assertThat(disabled.check()).isEqualTo(ClusterBrowser.UNKNOWN_CLUSTER_STATUS_STRING);
    }

    @Test
    void migrationSourceAndDestinationFollowRunningNode() {
        final List<UpdatableItem> items = serviceMenu.getPulldownMenu(serviceInfoStub);
        final String from = Tools.getString("ClusterBrowser.Hb.MigrateFromResource") + " node1";
        final String to = Tools.getString("ClusterBrowser.Hb.MigrateResource") + " node1";
        final var source = MenuItems.visibility(menu.find(items, from));
        final var destination = MenuItems.visibility(menu.inSubmenu(menuStub, to));
        assertThat(source.check()).isFalse();
        assertThat(destination.check()).isFalse();
        when(hostStub.isCrmStatusOk()).thenReturn(true);
        assertThat(source.check()).isFalse();
        assertThat(destination.check()).isFalse();
        final Service service = new Service("Filesystem");
        when(serviceInfoStub.getService()).thenReturn(service);
        when(serviceInfoStub.getRunningOnNodes(LIVE)).thenReturn(List.of("NODE1"));
        assertThat(source.check()).isTrue();
        assertThat(destination.check()).isFalse();
        when(serviceInfoStub.getRunningOnNodes(LIVE)).thenReturn(List.of("node2"));
        assertThat(source.check()).isFalse();
        assertThat(destination.check()).isTrue();
        service.setRemoved(true);
        assertThat(destination.check()).isFalse();
        when(clusterBrowserStub.crmStatusFailed()).thenReturn(true);
        assertThat(destination.check()).isFalse();
        assertThat(source.check()).isFalse();
    }

    @Test
    void unmigrateRequiresAnExistingConstraint() {
        final MyMenuItem item = item("UnmigrateResource");
        final var visible = MenuItems.visibility(item);
        final Service service = new Service("Filesystem");
        when(serviceInfoStub.getService()).thenReturn(service);
        when(serviceInfoStub.getMigratedFrom(LIVE)).thenReturn(null);
        when(serviceInfoStub.getMigratedTo(LIVE)).thenReturn(null);
        assertThat(visible.check()).isFalse();
        when(serviceInfoStub.getMigratedFrom(LIVE)).thenReturn(List.of(hostStub));
        assertThat(visible.check()).isTrue();
        when(serviceInfoStub.getMigratedTo(LIVE)).thenReturn(List.of(hostStub));
        assertThat(visible.check()).isTrue();
        service.setRemoved(true);
        assertThat(visible.check()).isFalse();
    }
}
