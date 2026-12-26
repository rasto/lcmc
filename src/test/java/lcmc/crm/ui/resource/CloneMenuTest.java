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
class CloneMenuTest {
    @Mock
    private CloneInfo cloneInfoStub;
    @Mock
    private ClusterBrowser clusterBrowserStub;
    private final Service service = new Service("Filesystem");
    @Mock
    private Host hostStub;
    private MenuItems menu;
    @Mock
    private MyMenu menuStub;
    @Mock
    private MenuFactory menuFactoryStub;
    @InjectMocks
    private CloneMenu cloneMenu;

    @BeforeEach
    void setUp() {
        when(cloneInfoStub.getBrowser()).thenReturn(clusterBrowserStub);
        when(cloneInfoStub.getService()).thenReturn(service);
        when(clusterBrowserStub.getClusterHosts()).thenReturn(new Host[]{hostStub});
        when(menuFactoryStub.createMenu(any(), any(), any())).thenReturn(menuStub);
        when(menuStub.enablePredicate(any())).thenReturn(menuStub);
        when(hostStub.getName()).thenReturn("node1");
        menu = new MenuItems(menuFactoryStub, true);
    }

    private String stopLabel() {
        return Tools.getString("ClusterBrowser.Hb.MigrateFromResource") + " node1 (stop)";
    }

    @Test
    void ordinaryCloneHasOnlyStandardMigration() {
        final List<UpdatableItem> items = cloneMenu.getPulldownMenu(cloneInfoStub);
        final String label = Tools.getString("ClusterBrowser.Hb.MigrateFromResource") + " node1";
        final MyMenuItem migrate = menu.find(items, label);
        when(clusterBrowserStub.getDCHost()).thenReturn(hostStub);
        MenuItems.click(migrate, label);
        verify(cloneInfoStub).migrateFromResource(hostStub, "node1", LIVE);
        menu.assertAbsent(items, stopLabel());
    }

    @ParameterizedTest
    @CsvSource({
        "true, false, true, NODE1, true",
        "true, false, true, node2, false",
        "false, false, true, node1, false",
        "true, true, true, node1, false",
        "true, false, false, node1, false",
        "true, false, true, '', false",
        "true, false, true, , false"
    })
    void stopMigrationRequiresHealthyClusterAndLocalInstance(boolean online, boolean failed,
            boolean available, String node, boolean visible) {
        service.setMaster(true);
        final MyMenuItem item = menu.find(cloneMenu.getPulldownMenu(cloneInfoStub), stopLabel());
        service.setRemoved(!available);
        when(hostStub.isCrmStatusOk()).thenReturn(online);
        if (online) {
            when(cloneInfoStub.getRunningOnNodes(LIVE)).thenReturn(node == null ? null :
                    node.isEmpty() ? List.of() : List.of("node3", node));
            if (node != null && !node.isEmpty()) {
                when(clusterBrowserStub.crmStatusFailed()).thenReturn(failed);
            }
        }
        assertThat(MenuItems.visibility(item).check()).isEqualTo(visible);
    }

    @Test
    void stopMigrationUsesCurrentRoleAndController() {
        service.setMaster(true);
        final MyMenuItem item = menu.find(cloneMenu.getPulldownMenu(cloneInfoStub), stopLabel());
        final Host controller = mock(Host.class);
        when(clusterBrowserStub.getDCHost()).thenReturn(controller);
        MenuItems.click(item, stopLabel());
        verify(cloneInfoStub).superMigrateFromResource(controller, "node1", LIVE);
        service.setMaster(false);
        MenuItems.click(item, stopLabel());
        verify(cloneInfoStub).migrateFromResource(controller, "node1", LIVE);
    }
}
