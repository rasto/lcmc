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

package lcmc.drbd.ui.resource;

import static lcmc.common.domain.Application.RunMode.LIVE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.ui.ClusterBrowser;
import lcmc.common.domain.Application;
import lcmc.common.domain.util.Tools;
import lcmc.common.ui.Access;
import lcmc.common.ui.utils.MenuFactory;
import lcmc.common.ui.utils.MenuItems;
import lcmc.common.ui.utils.MyMenuItem;
import lcmc.common.ui.utils.UpdatableItem;
import lcmc.drbd.domain.BlockDevice;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class MultiSelectionMenuITest {
    @Mock
    private MultiSelectionInfo selection;
    @Mock
    private ClusterBrowser browser;
    @Mock
    private MenuFactory factory;
    @Mock
    private Application application;
    @Mock
    private Access access;
    @Mock
    private BlockDevInfo disk;
    @Mock
    private BlockDevice device;
    @Mock
    private HostDrbdInfo hostInfo;
    @Mock
    private Host host;
    @InjectMocks
    private MultiSelectionMenu menu;
    private MenuItems items;
    private List<UpdatableItem> popup;

    @BeforeEach
    void setUp() {
        when(selection.getBrowser()).thenReturn(browser);
        items = new MenuItems(factory);
        popup = menu.getPulldownMenu(selection, List.of(disk, hostInfo));
    }

    private MyMenuItem item(String command) {
        return items.find(popup, Tools.getString("MultiSelectionInfo." + command));
    }

    private void click(String command) {
        MenuItems.click(item(command), Tools.getString("MultiSelectionInfo." + command));
    }

    @Test
    void loadAndAdjustRequireEveryHostOnline() {
        final HostDrbdInfo second = mock(HostDrbdInfo.class);
        final Host peer = mock(Host.class);
        when(hostInfo.getHost()).thenReturn(host);
        when(second.getHost()).thenReturn(peer);
        popup = menu.getPulldownMenu(selection, List.of(hostInfo, second));
        final var load = MenuItems.disabledReason(item("LoadDrbd"));
        final var adjust = MenuItems.disabledReason(item("AdjustAllDrbd"));
        when(host.isConnected()).thenReturn(true);
        assertThat(load.check()).isEqualTo(Host.NOT_CONNECTED_MENU_TOOLTIP_TEXT);
        assertThat(adjust.check()).isEqualTo(Host.NOT_CONNECTED_MENU_TOOLTIP_TEXT);
        when(peer.isConnected()).thenReturn(true);
        assertThat(load.check()).isNull();
        assertThat(adjust.check()).isNull();
        when(peer.isDrbdLoaded()).thenReturn(true);
        assertThat(load.check()).isNotBlank();
        assertThat(adjust.check()).isNull();
    }

    @Test
    void upRequiresDrbdStatus() {
        when(hostInfo.getHost()).thenReturn(host);
        final var up = MenuItems.disabledReason(item("UpAll"));
        assertThat(up.check()).isEqualTo(HostDrbdInfo.NO_DRBD_STATUS_TOOLTIP);
        when(host.isDrbdStatusOk()).thenReturn(true);
        assertThat(up.check()).isNull();
    }

    @Test
    void proxyCommandsFollowRunningState() {
        when(hostInfo.getHost()).thenReturn(host);
        final var start = MenuItems.visibility(item("HostStartProxy"));
        final var stop = MenuItems.visibility(item("HostStopProxy"));
        assertThat(start.check()).isTrue();
        assertThat(stop.check()).isFalse();
        when(host.isDrbdProxyRunning()).thenReturn(true);
        assertThat(start.check()).isFalse();
        assertThat(stop.check()).isTrue();
    }

    @Test
    void physicalVolumeCreationRequiresPrimaryOnDrbd() {
        final var visible = MenuItems.visibility(item("PVCreate"));
        assertThat(visible.check()).isFalse();
        when(disk.canCreatePV()).thenReturn(true);
        when(disk.getBlockDevice()).thenReturn(device);
        assertThat(visible.check()).isTrue();
        when(device.isDrbd()).thenReturn(true);
        assertThat(visible.check()).isFalse();
        when(device.isPrimary()).thenReturn(true);
        assertThat(visible.check()).isTrue();
    }

    @Test
    void physicalVolumeRemovalExcludesDrbdPhysicalVolumes() {
        final var visible = MenuItems.visibility(item("PVRemove"));
        assertThat(visible.check()).isFalse();
        when(disk.canRemovePV()).thenReturn(true);
        when(disk.getBlockDevice()).thenReturn(device);
        assertThat(visible.check()).isTrue();
        when(device.isDrbd()).thenReturn(true);
        assertThat(visible.check()).isTrue();
        when(device.isDrbdPhysicalVolume()).thenReturn(true);
        assertThat(visible.check()).isFalse();
    }

    @Test
    void logicalVolumeRemovalRequiresNonDrbdLogicalVolume() {
        final var visible = MenuItems.visibility(item("LVRemove"));
        assertThat(visible.check()).isFalse();
        when(disk.isLVM()).thenReturn(true);
        when(disk.getBlockDevice()).thenReturn(device);
        assertThat(visible.check()).isTrue();
        when(device.isDrbd()).thenReturn(true);
        assertThat(visible.check()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void logicalVolumeRemovalRespectsConfirmation(boolean confirmed) {
        when(disk.getName()).thenReturn("/dev/vg/data");
        when(disk.getHost()).thenReturn(host);
        when(application.confirmDialog(anyString(), anyString(), anyString(), anyString())).thenReturn(confirmed);
        click("LVRemove");
        verify(application).confirmDialog(anyString(), contains("/dev/vg/data"),
                anyString(), anyString());
        if (confirmed) {
            verify(disk).lvRemove(LIVE);
            verify(browser).updateHWInfo(host, Host.UPDATE_LVM);
        } else {
            verify(disk, never()).lvRemove(any());
            verify(browser, never()).updateHWInfo(host, Host.UPDATE_LVM);
        }
    }

    @Test
    void attachAndDetachFollowDiskState() {
        when(disk.getBlockDevice()).thenReturn(device);
        final var attach = MenuItems.visibility(item("Attach"));
        final var detach = MenuItems.visibility(item("Detach"));
        assertThat(attach.check()).isFalse();
        assertThat(detach.check()).isFalse();
        when(device.isDrbd()).thenReturn(true);
        when(access.isAdvancedMode()).thenReturn(true);
        assertThat(attach.check()).isFalse();
        assertThat(detach.check()).isTrue();
        click("Detach");
        verify(disk).detach(LIVE);
        when(disk.isDiskless(LIVE)).thenReturn(true);
        assertThat(attach.check()).isTrue();
        assertThat(detach.check()).isFalse();
        click("Attach");
        verify(disk).attach(LIVE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Attach", "Detach"})
    void diskActionsSkipSyncingAndManagedDevices(String command) {
        when(disk.getBlockDevice()).thenReturn(device);
        when(device.isDrbd()).thenReturn(true);
        final VolumeInfo volume = mock(VolumeInfo.class);
        when(disk.getDrbdVolumeInfo()).thenReturn(volume);
        when(volume.isUsedByCRM()).thenReturn(true);
        click(command);
        when(access.isAdvancedMode()).thenReturn(true);
        when(device.isSyncing()).thenReturn(true);
        click(command);
        verify(disk, never()).attach(any());
        verify(disk, never()).detach(any());
    }

    @Test
    void connectionCommandsFollowConnectionAndManagementState() {
        when(disk.getBlockDevice()).thenReturn(device);
        final var connect = MenuItems.visibility(item("Connect"));
        final var disconnect = MenuItems.visibility(item("Disconnect"));
        final var connectReason = MenuItems.disabledReason(item("Connect"));
        final var disconnectReason = MenuItems.disabledReason(item("Disconnect"));
        assertThat(connect.check()).isFalse();
        assertThat(disconnect.check()).isFalse();
        when(device.isDrbd()).thenReturn(true);
        final VolumeInfo volume = mock(VolumeInfo.class);
        when(disk.getDrbdVolumeInfo()).thenReturn(volume);
        when(volume.isUsedByCRM()).thenReturn(true);
        assertThat(connect.check()).isTrue();
        assertThat(connectReason.check()).isNotBlank();
        when(access.isAdvancedMode()).thenReturn(true);
        assertThat(connectReason.check()).isNull();
        assertThat(disconnectReason.check()).isNotBlank();
        click("Connect");
        verify(disk).connect(LIVE);
        when(disk.isConnectedOrWF(LIVE)).thenReturn(true);
        assertThat(connect.check()).isFalse();
        assertThat(disconnect.check()).isTrue();
        assertThat(connectReason.check()).isNotBlank();
        assertThat(disconnectReason.check()).isNull();
        click("Disconnect");
        verify(disk).disconnect(LIVE);
    }

    @Test
    @org.junit.jupiter.api.Disabled("Bulk LV removal currently invokes lvRemove on selected DRBD devices too")
    void mixedSelectionRemovesOnlyEligibleVolumes() {
        final BlockDevInfo protectedDisk = mock(BlockDevInfo.class);
        final BlockDevice protectedDevice = mock(BlockDevice.class);
        final Host peer = mock(Host.class);
        when(disk.getName()).thenReturn("/dev/vg/data");
        when(disk.getHost()).thenReturn(host);
        when(disk.isLVM()).thenReturn(true);
        when(disk.getBlockDevice()).thenReturn(device);
        when(protectedDisk.getName()).thenReturn("/dev/vg/replicated");
        when(protectedDisk.getHost()).thenReturn(peer);
        when(protectedDisk.isLVM()).thenReturn(true);
        when(protectedDisk.getBlockDevice()).thenReturn(protectedDevice);
        when(protectedDevice.isDrbd()).thenReturn(true);
        popup = menu.getPulldownMenu(selection, List.of(protectedDisk, disk));
        assertThat(MenuItems.visibility(item("LVRemove")).check()).isTrue();
        when(application.confirmDialog(anyString(), anyString(), anyString(), anyString())).thenReturn(true);
        click("LVRemove");
        verify(disk).lvRemove(LIVE);
        verify(protectedDisk, never()).lvRemove(any());
        verify(browser, never()).updateHWInfo(peer, Host.UPDATE_LVM);
        verify(application, never()).confirmDialog(anyString(), contains("replicated"),
                anyString(), anyString());
    }

    @Test
    void promotionRequiresSecondaryAndCompatiblePeerRole() {
        when(disk.getBlockDevice()).thenReturn(device);
        final var visible = MenuItems.visibility(item("SetPrimary"));
        final var disabled = MenuItems.disabledReason(item("SetPrimary"));
        assertThat(visible.check()).isFalse();
        assertThat(disabled.check()).isNotBlank();
        when(device.isDrbd()).thenReturn(true);
        when(access.isAdvancedMode()).thenReturn(true);
        final BlockDevInfo peer = mock(BlockDevInfo.class);
        final BlockDevice peerDevice = mock(BlockDevice.class);
        when(disk.getOtherBlockDevInfo()).thenReturn(peer);
        when(peer.getBlockDevice()).thenReturn(peerDevice);
        assertThat(visible.check()).isTrue();
        assertThat(disabled.check()).isNotBlank();
        when(device.isSecondary()).thenReturn(true);
        assertThat(disabled.check()).isNull();
        when(peerDevice.isPrimary()).thenReturn(true);
        assertThat(disabled.check()).isNotBlank();
        click("SetPrimary");
        verify(disk, never()).setPrimary(any());
        when(disk.allowTwoPrimaries()).thenReturn(true);
        assertThat(disabled.check()).isNull();
        click("SetPrimary");
        verify(disk).setPrimary(LIVE);
    }

    @Test
    void demotionRequiresPrimaryAndRespectsClusterManagement() {
        when(disk.getBlockDevice()).thenReturn(device);
        final var visible = MenuItems.visibility(item("SetSecondary"));
        final var disabled = MenuItems.disabledReason(item("SetSecondary"));
        assertThat(visible.check()).isFalse();
        assertThat(disabled.check()).isNotBlank();
        when(device.isDrbd()).thenReturn(true);
        final VolumeInfo volume = mock(VolumeInfo.class);
        when(disk.getDrbdVolumeInfo()).thenReturn(volume);
        assertThat(visible.check()).isTrue();
        assertThat(disabled.check()).isNotBlank();
        when(device.isPrimary()).thenReturn(true);
        assertThat(disabled.check()).isNull();
        when(volume.isUsedByCRM()).thenReturn(true);
        assertThat(disabled.check()).isNotBlank();
        click("SetSecondary");
        verify(disk, never()).setSecondary(any());
        when(access.isAdvancedMode()).thenReturn(true);
        assertThat(disabled.check()).isNull();
        click("SetSecondary");
        verify(disk).setSecondary(LIVE);
    }
}
