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

package lcmc.common.ui.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.mockito.ArgumentCaptor;
import org.mockito.stubbing.Answer;

import lcmc.common.domain.EnablePredicate;
import lcmc.common.domain.Predicate;
import lcmc.common.domain.VisiblePredicate;

/** Capture each item's callbacks without starting the Swing event loop. */
public final class MenuItems {
    private final Map<String, MyMenuItem> byLabel = new HashMap<>();

    public MenuItems(final MenuFactory factory) {
        this(factory, false);
    }

    public MenuItems(final MenuFactory factory, final boolean alternateLabels) {
        final Answer<MyMenuItem> create = invocation -> {
            final MyMenuItem item = mock(MyMenuItem.class, RETURNS_SELF);
            byLabel.put(invocation.getArgument(0), item);
            return item;
        };
        when(factory.createMenuItem(any(), any(), any(), any(), any())).thenAnswer(create);
        if (alternateLabels) {
            when(factory.createMenuItem(any(), any(), any(), any(), any(), any(), any(), any())).thenAnswer(create);
        }
    }

    public MyMenuItem find(final List<UpdatableItem> items, final String label) {
        final MyMenuItem item = byLabel.get(label);
        assertThat(item).as(label).isNotNull();
        assertThat(items).as(label).contains(item);
        return item;
    }

    public MyMenuItem inSubmenu(final MyMenu submenu, final String label) {
        final MyMenuItem item = byLabel.get(label);
        assertThat(item).as(label).isNotNull();
        verify(submenu).add(item);
        return item;
    }

    public void assertAbsent(final List<UpdatableItem> items, final String label) {
        assertThat(items).as(label).doesNotContain(byLabel.get(label));
    }

    public static VisiblePredicate visibility(final MyMenuItem item) {
        final ArgumentCaptor<VisiblePredicate> callback = ArgumentCaptor.forClass(VisiblePredicate.class);
        verify(item).visiblePredicate(callback.capture());
        return callback.getValue();
    }

    public static EnablePredicate disabledReason(final MyMenuItem item) {
        final ArgumentCaptor<EnablePredicate> callback = ArgumentCaptor.forClass(EnablePredicate.class);
        verify(item).enablePredicate(callback.capture());
        return callback.getValue();
    }

    public static Predicate primaryLabel(final MyMenuItem item) {
        final ArgumentCaptor<Predicate> callback = ArgumentCaptor.forClass(Predicate.class);
        verify(item).predicate(callback.capture());
        return callback.getValue();
    }

    public static void click(final MyMenuItem item, final String label) {
        final ArgumentCaptor<MenuAction> callback = ArgumentCaptor.forClass(MenuAction.class);
        verify(item).addAction(callback.capture());
        callback.getValue().run(label);
    }
}
