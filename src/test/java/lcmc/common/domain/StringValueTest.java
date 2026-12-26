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

package lcmc.common.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

final class StringValueTest {
    @Test
    void testCompareToFunction() {
        final StringValue sv = new StringValue("bb");
        assertThat(sv.compareTo(null)).isEqualTo(2);
        assertThat(sv.compareTo(new StringValue(null))).isEqualTo(2);
        assertThat(sv.compareTo(new StringValue(""))).isEqualTo(2);
        assertThat(sv.compareTo(new StringValue("bb"))).isEqualTo(0);
        assertThat(sv.compareTo(new StringValue("ba"))).isEqualTo(1);
        assertThat(sv.compareTo(new StringValue("bc"))).isEqualTo(-1);
        assertThat(sv.compareTo(new StringValue("bd"))).isEqualTo(-2);
    }

    @Test
    void testCompareToFunctionWithNull() {
        final StringValue sv = new StringValue(null);
        assertThat(sv.compareTo(null)).isEqualTo(0);
        assertThat(sv.compareTo(new StringValue(null))).isEqualTo(0);
        assertThat(sv.compareTo(new StringValue(""))).isEqualTo(0);
        assertThat(sv.compareTo(new StringValue("bb"))).isEqualTo(-2);
    }

}
