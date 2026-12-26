package lcmc.drbd.domain;

import static com.google.common.collect.Lists.newArrayList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.math.BigInteger;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.google.common.base.Charsets;
import com.google.common.collect.Sets;
import com.google.common.io.Resources;

import lcmc.cluster.infrastructure.ssh.ExecCommandConfig;
import lcmc.cluster.infrastructure.ssh.SshOutput;
import lcmc.common.domain.AccessMode;
import lcmc.common.domain.ConvertCmdCallback;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Unit;
import lcmc.common.domain.Value;
import lcmc.common.ui.Access;
import lcmc.common.ui.main.ProgressIndicator;
import lcmc.host.domain.Host;
import lcmc.host.domain.parser.HostParser;

@ExtendWith(MockitoExtension.class)
class DrbdXmlConfigTest {
    private static final String KNOWN_SECTION = "COMMAND";

    @Mock
    private Host host1;
    @Mock
    private Host host2;
    @Mock
    private Host host3;
    @Mock
    private HostParser hostParser;
    @Mock
    private Access access;
    @Mock
    private ProgressIndicator progressIndicator;

    private DrbdXml drbdXml;

    @BeforeEach
    void setUp() {
        drbdXml = new DrbdXml(access, progressIndicator);
        given(host1.getName()).willReturn("host1");
        given(host2.getName()).willReturn("host2");
        given(host1.getArch()).willReturn("ANY_ARCH");
        given(host1.getHeartbeatLibPath()).willReturn("hbpath");
        given(host1.getAvailableCryptoModules()).willReturn(Sets.newHashSet("CRYPTO"));

        drbdXml.parseDrbdParameters(host1, readFile("DrbdCommands.txt"), new Host[]{host1, host2});
    }

    @Test
    void globalSectionShouldBeParsed() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.getGlobalConfigValue("dialog-refresh")).isEqualTo(new StringValue("5"));
        assertThat(drbdXml.getGlobalConfigValue("minor-count")).isEqualTo(new StringValue("64"));
        assertThat(drbdXml.getGlobalConfigValue("disable-ip-verification")).isEqualTo(DrbdXml.CONFIG_YES);
        assertThat(drbdXml.getGlobalConfigValue("usage-count")).isEqualTo(new StringValue("no"));
    }

    @Test
    void globalConfigValueShouldBeNullBeforeConfigIsParsed() {
        assertThat(drbdXml.getGlobalConfigValue("minor-count")).isNull();
    }

    @Test
    void globalDefaultsShouldBeSetWhenGlobalSectionIsMissing() {
        drbdXml.update("<config file=\"/etc/drbd.conf\"></config>");

        assertThat(drbdXml.getGlobalConfigValue("usage-count")).isEqualTo(DrbdXml.CONFIG_YES);
        assertThat(drbdXml.getGlobalConfigValue("disable-ip-verification")).isEqualTo(new StringValue("no"));
        assertThat(drbdXml.getResources()).isEmpty();
    }

    @Test
    void resourcesShouldBeParsedInOrder() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.getResources()).containsExactly("r0", "r1");
    }

    @Test
    void commonSectionShouldBeParsed() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.getCommonConfigValue(KNOWN_SECTION, "OPTION3")).isEqualTo(new StringValue("common-value"));
        assertThat(drbdXml.getCommonConfigValue(KNOWN_SECTION, "OPTION1")).isNull();
        assertThat(drbdXml.getCommonConfigValue("no-such-section", "OPTION3")).isNull();
    }

    @Test
    void resourceSectionOptionsShouldBeParsedWithUnits() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        final Value option1 = drbdXml.getConfigValue("r0", KNOWN_SECTION, "OPTION1");
        assertThat(option1.getValueForConfig()).isEqualTo("2048");
        assertThat(option1.getUnit()).isEqualTo(DrbdXml.getUnitKiBytes(""));
        assertThat(option1.getValueForConfigWithUnit()).isEqualTo("2048K");
        assertThat(drbdXml.getConfigValue("r0", KNOWN_SECTION, "OPTION2")).isEqualTo(DrbdXml.CONFIG_YES);
        assertThat(drbdXml.getConfigValue("r0", KNOWN_SECTION, "OPTION3")).isEqualTo(new StringValue("abc"));
        assertThat(drbdXml.getConfigValue("r0", "no-such-section", "OPTION3")).isNull();
    }

    @Test
    void protocolAttributeShouldBeStoredInResourceSection() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.getConfigValue("r1", "resource", DrbdXml.PROTOCOL_PARAM)).isEqualTo(new StringValue("B"));
        assertThat(drbdXml.getConfigValue("r0", "resource", DrbdXml.PROTOCOL_PARAM)).isNull();
    }

    @Test
    void volumesShouldBeParsed() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.getDrbdDevice("r0", "0")).isEqualTo("/dev/drbd0");
        assertThat(drbdXml.getHostDiskMap("r0", "0")).containsEntry("host1", "/dev/sda1").containsEntry("host2", "/dev/sdb1");
        assertThat(drbdXml.getMetaDisk("host1", "r0", "0")).isEqualTo("internal");
        assertThat(drbdXml.getMetaDiskIndex("host1", "r0", "0")).isEqualTo("Flexible");
        assertThat(drbdXml.getMetaDisk("host2", "r0", "0")).isEqualTo("/dev/sdc1");
        assertThat(drbdXml.getMetaDiskIndex("host2", "r0", "0")).isEqualTo("0");
        assertThat(drbdXml.getMetaDisk("host1", "r0", "1")).isNull();
        assertThat(drbdXml.getMetaDiskIndex("host1", "r0", "1")).isNull();
    }

    @Test
    void volumeWithoutVnrShouldBeTreatedAsVolumeZero() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.getDrbdDevice("r1", "0")).isEqualTo("/dev/drbd1");
        assertThat(drbdXml.getHostDiskMap("r1", "0")).containsEntry("host1", "/dev/sda2");
        assertThat(drbdXml.getMetaDisk("host1", "r1", "0")).isEqualTo("/dev/sdd1");
        assertThat(drbdXml.getMetaDiskIndex("host1", "r1", "0")).isEqualTo("Flexible");
        assertThat(drbdXml.getResourceDeviceMap().row("r1")).containsEntry("0", "/dev/drbd1");
    }

    @Test
    void addressesShouldBeParsed() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.getVirtualInterface("host1", "r0")).isEqualTo("192.168.1.1");
        assertThat(drbdXml.getVirtualInterfacePort("host1", "r0")).isEqualTo("7788");
        assertThat(drbdXml.getVirtualInterfaceFamily("host1", "r0")).isEqualTo("ipv4");
        assertThat(drbdXml.getVirtualInterface("host2", "r0")).isEqualTo("fd00::2");
        assertThat(drbdXml.getVirtualInterfaceFamily("host2", "r0")).isEqualTo("ipv6");
        assertThat(drbdXml.getVirtualInterfacePort("host1", "r1")).isEqualTo("7789");
        assertThat(drbdXml.getVirtualInterfaceFamily("host1", "r1")).isNull();
    }

    @Test
    void addressOfUnknownResourceShouldBeNull() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.getVirtualInterface("host1", "unknown")).isNull();
        assertThat(drbdXml.getVirtualInterfacePort("host1", "unknown")).isNull();
        assertThat(drbdXml.getVirtualInterfaceFamily("host1", "unknown")).isNull();
    }

    @Test
    void proxyHostShouldBeParsed() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        final DrbdXml.HostProxy hostProxy = drbdXml.getHostProxy("host1", "r1");
        assertThat(hostProxy.getProxyHostName()).isEqualTo("proxy1");
        assertThat(hostProxy.getInsideIp()).isEqualTo(new StringValue("127.0.0.1"));
        assertThat(hostProxy.getInsidePort()).isEqualTo(new StringValue("7790"));
        assertThat(hostProxy.getOutsideIp()).isEqualTo(new StringValue("10.0.0.10"));
        assertThat(hostProxy.getOutsidePort()).isEqualTo(new StringValue("7791"));
        assertThat(newArrayList(drbdXml.getProxyHostNames())).containsExactly("proxy1");
        assertThat(drbdXml.getHostProxy("host1", "r0")).isNull();
    }

    @Test
    void virtualInterfaceWithProxyShouldShowProxyHost() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.getVirtualInterface("host1", "r1")).isEqualTo("proxy: 10.0.0.1 \u2192 proxy1");
    }

    @Test
    void proxyXmlSectionShouldBeParsedWithPluginOptions() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.getConfigValue("r0", "proxy", "memlimit")).isEqualTo(new StringValue("100"));
        assertThat(drbdXml.getConfigValue("r0", "proxy", "plugin-zlib")).isEqualTo(new StringValue("level 9"));
        assertThat(drbdXml.getConfigValue("r0", "proxy", "plugin-lzma")).isEqualTo(new StringValue("yes"));
    }

    @Test
    void proxyTextSectionShouldBeParsedWithPluginOptions() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.getConfigValue("r1", "proxy", "memlimit")).isEqualTo(new StringValue("100"));
        assertThat(drbdXml.getConfigValue("r1", "proxy", "plugin-zlib")).isEqualTo(new StringValue("level 9"));
        assertThat(drbdXml.getConfigValue("r1", "proxy", "plugin-lzma")).isEqualTo(DrbdXml.CONFIG_YES);
    }

    @Test
    void unknownSectionShouldBeReportedOnlyOnce() {
        drbdXml.update(readFile("DrbdConfig.xml"));
        drbdXml.update(readFile("DrbdConfig.xml"));

        verify(progressIndicator, times(1)).progressIndicatorFailed("DRBD: unknown section: proxy");
    }

    @Test
    void drbdShouldBeDisabledWithUnknownSectionsOutsideAdvancedMode() {
        given(access.isAdvancedMode()).willReturn(false);

        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.isDrbdDisabled()).isTrue();
    }

    @Test
    void drbdShouldNotBeDisabledWithUnknownSectionsInAdvancedMode() {
        given(access.isAdvancedMode()).willReturn(true);

        drbdXml.update(readFile("DrbdConfig.xml"));

        assertThat(drbdXml.isDrbdDisabled()).isFalse();
    }

    @Test
    void drbdShouldNotBeDisabledWithoutUnknownSections() {
        drbdXml.update("<config><resource name=\"r0\"><section name=\"COMMAND\"/></resource></config>");

        assertThat(drbdXml.isDrbdDisabled()).isFalse();
        verify(progressIndicator, never()).progressIndicatorFailed("DRBD: unknown section: COMMAND");
    }

    @Test
    void oldConfigShouldBeRememberedOnlyForNonEmptyConfig() {
        final String config = readFile("DrbdConfig.xml");

        drbdXml.update(null);
        assertThat(drbdXml.getOldConfig()).isNull();
        drbdXml.update("");
        assertThat(drbdXml.getOldConfig()).isNull();
        drbdXml.update(config);
        assertThat(drbdXml.getOldConfig()).isEqualTo(config);
    }

    @Test
    void ignoredConfigErrorShouldNotAddResources() {
        drbdXml.update("no resources defined!");

        assertThat(drbdXml.getResources()).isEmpty();
        assertThat(drbdXml.getOldConfig()).isEqualTo("no resources defined!");
    }

    @Test
    void removedResourceShouldNotBeListed() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        drbdXml.removeResource("r1");

        assertThat(drbdXml.getResources()).containsExactly("r0");
    }

    @Test
    void removedVolumeShouldNotHaveDevice() {
        drbdXml.update(readFile("DrbdConfig.xml"));

        drbdXml.removeVolume("r0", "/dev/drbd0", "0");

        assertThat(drbdXml.getDrbdDevice("r0", "0")).isNull();
        assertThat(drbdXml.getDrbdDevice("r1", "0")).isEqualTo("/dev/drbd1");
    }

    @Test
    void protocolShouldBeRequiredHandlerParameterWithPreferredValue() {
        assertThat(drbdXml.isRequired(DrbdXml.PROTOCOL_PARAM)).isTrue();
        assertThat(drbdXml.getParamType(DrbdXml.PROTOCOL_PARAM)).isEqualTo("handler");
        assertThat(drbdXml.getPossibleChoices(DrbdXml.PROTOCOL_PARAM)).containsExactly(DrbdXml.PROTOCOL_A,
                new StringValue("B"), DrbdXml.PROTOCOL_C);
        assertThat(drbdXml.getParamPreferred(DrbdXml.PROTOCOL_PARAM)).isEqualTo(DrbdXml.PROTOCOL_C);
        assertThat(drbdXml.getParamPreferred("OPTION1")).isNull();
        assertThat(drbdXml.checkParam(DrbdXml.PROTOCOL_PARAM, null)).isFalse();
        assertThat(drbdXml.checkParam(DrbdXml.PROTOCOL_PARAM, DrbdXml.PROTOCOL_A)).isTrue();
    }

    @Test
    void advancedParametersShouldExcludeRequiredAndWellKnownOnes() {
        assertThat(drbdXml.isAdvanced(DrbdXml.PROTOCOL_PARAM)).isFalse();
        assertThat(drbdXml.isAdvanced("rate")).isFalse();
        assertThat(drbdXml.isAdvanced("fence-peer")).isFalse();
        assertThat(drbdXml.isAdvanced("OPTION3")).isTrue();
        assertThat(drbdXml.isRequired("OPTION3")).isFalse();
    }

    @Test
    void rateShouldHaveOperatorAccessType() {
        assertThat(drbdXml.getAccessType("rate")).isEqualTo(AccessMode.OP);
    }

    @Test
    void typeHelpersShouldReflectParameterType() {
        assertThat(drbdXml.isInteger("OPTION1")).isTrue();
        assertThat(drbdXml.isInteger("OPTION3")).isFalse();
        assertThat(drbdXml.isStringType("OPTION3")).isTrue();
        assertThat(drbdXml.isStringType("OPTION1")).isFalse();
        assertThat(drbdXml.isLabel("OPTION1")).isFalse();
    }

    @Test
    void shortDescriptionShouldCapitalizeAndReplaceDashes() {
        assertThat(drbdXml.getParamShortDesc("after-resync-target")).isEqualTo("After resync target");
    }

    @Test
    void unknownSectionShouldHaveNoParams() {
        assertThat(drbdXml.getSectionParams("no-such-section")).isEmpty();
    }

    @Test
    void checkParamShouldRejectWrongBooleanAndNumericValues() {
        assertThat(drbdXml.checkParam("OPTION2", new StringValue("maybe"))).isFalse();
        assertThat(drbdXml.checkParam("OPTION2", DrbdXml.CONFIG_YES)).isTrue();
        assertThat(drbdXml.checkParam("OPTION1", new StringValue("abc"))).isFalse();
        assertThat(drbdXml.checkParam("OPTION1", null)).isTrue();
        assertThat(drbdXml.checkParam("OPTION3", new StringValue("anything"))).isTrue();
    }

    @Test
    void checkParamShouldConvertUnitsBeforeRangeCheck() {
        assertThat(drbdXml.checkParam("OPTION1", new StringValue("1", DrbdXml.getUnitKiBytes("")))).isTrue();
        assertThat(drbdXml.checkParam("OPTION1", new StringValue("10", DrbdXml.getUnitKiBytes("")))).isTrue();
        assertThat(drbdXml.checkParam("OPTION1", new StringValue("11", DrbdXml.getUnitKiBytes("")))).isFalse();
        assertThat(drbdXml.checkParam("OPTION1", new StringValue("1", DrbdXml.getUnitMiBytes("")))).isFalse();
    }

    @Test
    void checkParamShouldSkipRangeCheckForSectors() {
        assertThat(drbdXml.checkParam("OPTION1", new StringValue("100000", DrbdXml.getUnitSectors("")))).isTrue();
    }

    @Test
    void parseValueShouldSplitNumberAndByteUnit() {
        assertThat(drbdXml.parseValue("OPTION1", "1g")).isEqualTo(new StringValue("1", DrbdXml.getUnitGiBytes("")));
        assertThat(drbdXml.parseValue("OPTION1", "3M")).isEqualTo(new StringValue("3", DrbdXml.getUnitMiBytes("")));
        assertThat(drbdXml.parseValue("OPTION1", "2t")).isEqualTo(new StringValue("2", DrbdXml.getUnitTiBytes("")));
        assertThat(drbdXml.parseValue("OPTION1", "5s")).isEqualTo(new StringValue("5", DrbdXml.getUnitSectors("")));
        assertThat(drbdXml.parseValue("OPTION1", "7")).isEqualTo(new StringValue("7", DrbdXml.getUnitBytes("")));
    }

    @Test
    void parseValueShouldKeepNonNumericValue() {
        assertThat(drbdXml.parseValue("OPTION1", "abc")).isEqualTo(new StringValue("abc"));
        assertThat(drbdXml.parseValue("OPTION1", null)).isNull();
    }

    @Test
    void parseValueWithoutUnitPrefixShouldHaveNoUnit() {
        assertThat(drbdXml.parseValue("OPTION3", "12").getUnit()).isNull();
    }

    @Test
    void convertToUnitShouldMultiplyByPowersOfKilo() {
        final BigInteger kilo = BigInteger.valueOf(1024);

        assertThat(drbdXml.convertToUnit("OPTION1", new StringValue("3", DrbdXml.getUnitKiBytes("")))).isEqualTo(
                BigInteger.valueOf(3).multiply(kilo));
        assertThat(drbdXml.convertToUnit("OPTION1", new StringValue("3", DrbdXml.getUnitMi("")))).isEqualTo(
                BigInteger.valueOf(3).multiply(kilo.pow(2)));
        assertThat(drbdXml.convertToUnit("OPTION1", new StringValue("3", DrbdXml.getUnitGiBytes("")))).isEqualTo(
                BigInteger.valueOf(3).multiply(kilo.pow(3)));
        assertThat(drbdXml.convertToUnit("OPTION1", new StringValue("3", DrbdXml.getUnitTi("")))).isEqualTo(
                BigInteger.valueOf(3).multiply(kilo.pow(4)));
        assertThat(drbdXml.convertToUnit("OPTION1", new StringValue("3", DrbdXml.getUnitPiBytes("")))).isEqualTo(
                BigInteger.valueOf(3).multiply(kilo.pow(5)));
        assertThat(drbdXml.convertToUnit("OPTION1", new StringValue("3", DrbdXml.getUnitBytes("")))).isEqualTo(
                BigInteger.valueOf(3));
    }

    @Test
    void byteUnitsShouldStartWithDefaultUnit() {
        assertThat(drbdXml.getByteUnits("OPTION1", "")).containsExactly(DrbdXml.getUnitKiBytes(""),
                DrbdXml.getUnitMiBytes(""), DrbdXml.getUnitGiBytes(""), DrbdXml.getUnitSectors(""));
        assertThat(drbdXml.getByteUnits("OPTION3", "")).isEmpty();
    }

    @Test
    void unitsShouldStartWithDefaultUnit() {
        assertThat(drbdXml.getUnits("OPTION1", "")).containsExactly(DrbdXml.getUnitKi(""), DrbdXml.getUnitMi(""),
                DrbdXml.getUnitGi(""));
        assertThat(drbdXml.getUnits("OPTION3", "")).containsExactly(DrbdXml.getUnitDefault(""), DrbdXml.getUnitKi(""),
                DrbdXml.getUnitMi(""), DrbdXml.getUnitGi(""));
    }

    @Test
    void unitPartShouldBeTextFromSlash() {
        assertThat(DrbdXml.getUnitPart("bytes/second")).isEqualTo("/second");
        assertThat(DrbdXml.getUnitPart("bytes")).isEqualTo("");
        assertThat(DrbdXml.getUnitPart(null)).isEqualTo("");
    }

    @Test
    void byteUnitNamesShouldContainUnitPart() {
        final Unit unit = DrbdXml.getUnitMiBytes("/second");

        assertThat(unit.getShortName()).isEqualTo("M");
        assertThat(unit.getValueForGui()).isEqualTo("MiByte/second");
        assertThat(unit.toString()).isEqualTo("MiBytes/second");
    }

    @Test
    void initShouldParseGivenParametersAndAddResourceName() {
        final DrbdXml newDrbdXml = new DrbdXml(access, progressIndicator);
        final Map<Host, String> parameters = new HashMap<>();
        parameters.put(host1, readFile("DrbdCommands.txt"));
        parameters.put(host2, readFile("DrbdCommands.txt"));

        newDrbdXml.init(new Host[]{host1, host2}, parameters);

        assertThat(newDrbdXml.isRequired("name")).isTrue();
        assertThat(newDrbdXml.getSection("name")).isEqualTo("resource");
        assertThat(newDrbdXml.getParamType("OPTION1")).isEqualTo("numeric");
    }

    @Test
    void initShouldStopWhenParametersCannotBeRetrieved() {
        final DrbdXml newDrbdXml = new DrbdXml(access, progressIndicator);
        final Map<Host, String> parameters = new HashMap<>();
        given(host3.getHostParser()).willReturn(hostParser);
        given(hostParser.getDistCommand("Drbd.getParameters", (ConvertCmdCallback) null)).willReturn("get-drbd-xml");
        given(host3.captureCommand(any(ExecCommandConfig.class))).willReturn(new SshOutput("error", 1));

        newDrbdXml.init(new Host[]{host3, host1}, parameters);

        assertThat(parameters).containsEntry(host3, null).doesNotContainKey(host1);
        assertThat(newDrbdXml.getParamType("OPTION1")).isNull();
    }

    @Test
    void updateDrbdParametersShouldReturnCommandOutput() {
        given(host3.getHostParser()).willReturn(hostParser);
        given(hostParser.getDistCommand("Drbd.getParameters", (ConvertCmdCallback) null)).willReturn("get-drbd-xml");
        given(host3.captureCommand(any(ExecCommandConfig.class))).willReturn(new SshOutput("<command/>", 0));

        assertThat(drbdXml.updateDrbdParameters(host3)).isEqualTo("<command/>");
    }

    @Test
    void configShouldBeNullForDisconnectedHost() {
        given(host3.isConnected()).willReturn(false);

        assertThat(drbdXml.getConfig(host3)).isNull();
    }

    private String readFile(final String resourceName) {
        try {
            return Resources.toString(Resources.getResource(resourceName), Charsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
