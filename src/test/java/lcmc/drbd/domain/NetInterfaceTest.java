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

package lcmc.drbd.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.UnknownHostException;

import org.junit.jupiter.api.Test;

import lcmc.common.domain.StringValue;


public final class NetInterfaceTest {
    @Test
    public void bridgeIpv6WithCidr64ShouldSetNetworkIp() throws UnknownHostException {
        final NetInterface ni = new NetInterface("eth0 ipv6 2001:db8:0:f101::1 64");
        assertThat(ni.getNetworkIp()).isEqualTo("2001:db8:0:f101:0:0:0:0");
    }

    @Test
    public void ipv4WithCidr23ShouldSetNetworkIp() throws UnknownHostException {
        final NetInterface ni = new NetInterface("p5p1 ipv4 192.168.1.101 23");
        assertThat(ni.getNetworkIp()).isEqualTo("192.168.0.0");
    }

    @Test
    public void bridgeIpv4WithCidr24ShouldSetNetworkIp() throws UnknownHostException {
        final NetInterface ni = new NetInterface("virbr0 ipv4 192.168.133.1 24 bridge");
        assertThat(ni.getNetworkIp()).isEqualTo("192.168.133.0");
    }

    @Test
    public void bridgeIpWithCidr16ShouldSetNetworkIp() throws UnknownHostException {
        final NetInterface ni = new NetInterface("virbr1 ipv4 10.10.0.1 16 bridge");
        assertThat(ni.getNetworkIp()).isEqualTo("10.10.0.0");
    }

    @Test
    public void explicitIpv4InterfaceShouldCalculateNetworkIp() throws UnknownHostException {
        final NetInterface ni = new NetInterface("eth0", "10.1.2.3", 8, false, NetInterface.AddressFamily.IPV4);

        assertThat(ni.getName()).isEqualTo("eth0");
        assertThat(ni.getIp()).isEqualTo("10.1.2.3");
        assertThat(ni.getCidr()).isEqualTo(8);
        assertThat(ni.getNetworkIp()).isEqualTo("10.0.0.0");
        assertThat(ni.getBindnetaddr()).isEqualTo("10.0.0.0");
        assertThat(ni.isBridge()).isFalse();
    }

    @Test
    public void explicitIpv6BridgeShouldCalculateNetworkIp() throws UnknownHostException {
        final NetInterface ni = new NetInterface("br0", "fd00:1:2:3::5", 48, true, NetInterface.AddressFamily.IPV6);

        assertThat(ni.getNetworkIp()).isEqualTo("fd00:1:2:0:0:0:0:0");
        assertThat(ni.isBridge()).isTrue();
    }

    @Test
    public void lineWithoutCidrShouldHaveNoNetworkIp() throws UnknownHostException {
        final NetInterface ni = new NetInterface("eth1 ipv4 10.0.0.1");

        assertThat(ni.getIp()).isEqualTo("10.0.0.1");
        assertThat(ni.hasIp()).isTrue();
        assertThat(ni.getCidr()).isNull();
        assertThat(ni.getNetworkIp()).isNull();
        assertThat(ni.isBridge()).isFalse();
    }

    @Test
    public void lineWithOnlyInterfaceNameShouldHaveNoIp() throws UnknownHostException {
        final NetInterface ni = new NetInterface("eth2");

        assertThat(ni.getName()).isEqualTo("eth2");
        assertThat(ni.getIp()).isNull();
        assertThat(ni.hasIp()).isFalse();
    }

    @Test
    public void unknownAddressFamilyShouldBeTreatedAsIpv4() throws UnknownHostException {
        final NetInterface ni = new NetInterface("ib0 unknown 172.16.5.9 12");

        assertThat(ni.getNetworkIp()).isEqualTo("172.16.0.0");
    }

    @Test
    public void loopbackShouldBeLocalHost() throws UnknownHostException {
        assertThat(new NetInterface("lo ipv4 127.0.0.1 8").isLocalHost()).isTrue();
        assertThat(new NetInterface("eth0 ipv4 192.168.0.1 24").isLocalHost()).isFalse();
    }

    @Test
    public void valuesShouldBeBasedOnNameAndIp() throws UnknownHostException {
        final NetInterface ni = new NetInterface("eth0 ipv4 192.168.0.1 24");

        assertThat(ni.getValueForGui()).isEqualTo("eth0");
        assertThat(ni.getValueForConfig()).isEqualTo("eth0");
        assertThat(ni.getValueForConfigWithUnit()).isEqualTo("eth0");
        assertThat(ni.isNothingSelected()).isFalse();
        assertThat(ni.getUnit()).isNull();
        assertThat(ni.getValue("ip")).isEqualTo(new StringValue("192.168.0.1"));
        assertThat(ni.getValue("String")).isEqualTo(new StringValue("192.168.0.1"));
        assertThat(ni.getValue("unknown")).isNull();
    }
}
