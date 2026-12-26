package lcmc.crm.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.common.base.Charsets;
import com.google.common.io.Resources;

import lcmc.cluster.infrastructure.ssh.SshOutput;
import lcmc.common.domain.AccessMode;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.common.domain.util.Tools;
import lcmc.crm.ui.resource.ServiceInfo;

class CrmXmlTest {
    private static final Value TRUE = new StringValue("true");
    private static final Value FALSE = new StringValue("false");

    private CrmXmlTestFixture fixture;
    private CrmXml crmXml;

    @BeforeEach
    void setUp() {
        fixture = new CrmXmlTestFixture();
        crmXml = fixture.createInitializedCrmXml("2.0.5", null, new SshOutput(readFile("ra-list.txt"), 0),
                new SshOutput(readFile("ra-meta-data.txt"), 0));
    }

    @Test
    void initReportsFinishedMetaDataLoading() {
        verify(fixture.getProgressIndicator()).stopProgressIndicator(CrmXmlTestFixture.HOST_NAME,
                Tools.getString("CRMXML.GetRAMetaData.Done"));
    }

    @Test
    void resourceAgentsAreGroupedByClass() {
        assertThat(crmXml.getServices("ocf")).extracting(ResourceAgent::getServiceName)
                                             .containsExactlyInAnyOrder("IPaddr2", "Filesystem", "Dummy", "iSCSITarget",
                                                     "drbd", "ping", "Stateful");
        assertThat(crmXml.getServices("stonith")).extracting(ResourceAgent::getServiceName)
                                                 .containsExactly("external/ipmi");
        assertThat(crmXml.getServices("heartbeat")).extracting(ResourceAgent::getServiceName)
                                                   .containsExactlyInAnyOrder("drbddisk", "Delay");
        assertThat(crmXml.getServices("lsb")).extracting(ResourceAgent::getServiceName).containsExactly("apache");
        assertThat(crmXml.getServices("unknown")).isEmpty();
    }

    @Test
    void drbdResourceAgentsAreDetected() {
        assertThat(crmXml.isDrbddiskResourceAgentPresent()).isTrue();
        assertThat(crmXml.isLinbitDrbdResourceAgentPresent()).isTrue();
        assertThat(crmXml.getResourceAgent("drbd", "linbit", "ocf")).isSameAs(crmXml.getLinbitDrbdResourceAgent());
        assertThat(crmXml.getResourceAgent("drbddisk", "heartbeat", "heartbeat")).isSameAs(
                crmXml.getDrbddiskResourceAgent());
    }

    @Test
    void lsbResourceAgentGetsGenericParametersAndOperations() {
        final ResourceAgent apache = crmXml.getResourceAgent("apache", "heartbeat", "lsb");

        assertThat(apache.isMetaDataLoaded()).isTrue();
        assertThat(crmXml.getOcfScriptVersion(apache)).isEqualTo("0.0");
        assertThat(crmXml.getLongDesc(apache)).isEqualTo("LSB resource.");
        assertThat(crmXml.getShortDesc(apache)).isEqualTo("/etc/init.d/apache");
        assertThat(apache.hasParameter("1")).isTrue();
        assertThat(apache.hasParameter("10")).isTrue();
        assertThat(apache.hasParameter("11")).isFalse();
        assertThat(apache.getOperationDefault("start", "timeout")).isEqualTo(new StringValue("15", CrmXml.getUnitSecond()));
        assertThat(apache.getOperationDefault("monitor", "interval")).isEqualTo(
                new StringValue("15", CrmXml.getUnitSecond()));
    }

    @Test
    void systemdAndHeartbeatResourceAgentsGetClassSpecificDescriptions() {
        final ResourceAgent sshd = crmXml.getResourceAgent("sshd", "heartbeat", "systemd");
        final ResourceAgent delay = crmXml.getResourceAgent("Delay", "heartbeat", "heartbeat");

        assertThat(crmXml.getLongDesc(sshd)).isEqualTo("systemd");
        assertThat(crmXml.getShortDesc(sshd)).isEqualTo("sshd");
        assertThat(crmXml.getLongDesc(delay)).isEqualTo("Heartbeat 1 RA.");
        assertThat(crmXml.getShortDesc(delay)).isEqualTo("/etc/ha.d/resource.d/Delay");
    }

    @Test
    void ocfMetaDataIsParsedIntoResourceAgent() {
        final ResourceAgent ipaddr = crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf");

        assertThat(ipaddr.isMetaDataLoaded()).isTrue();
        assertThat(crmXml.getOcfScriptVersion(ipaddr)).isEqualTo("1.0");
        assertThat(crmXml.getShortDesc(ipaddr)).isEqualTo("Manages virtual IPv4 addresses");
        assertThat(crmXml.getLongDesc(ipaddr)).isEqualTo("Manages virtual IPv4 addresses.");
        assertThat(crmXml.getOcfMetaDataParameters(ipaddr, false)).contains("ip", "nic", "cidr_netmask", "force_stop",
                "target-role", "is-managed", "resource-stickiness", "failure-timeout");
        assertThat(crmXml.isRequired(ipaddr, "ip")).isTrue();
        assertThat(crmXml.isRequired(ipaddr, "nic")).isFalse();
        assertThat(crmXml.getShortDesc(ipaddr, "ip")).isEqualTo("IPv4 address");
        assertThat(crmXml.getShortDesc(ipaddr, "nic")).isEqualTo("nic");
        assertThat(crmXml.getLongDesc(ipaddr, "ip")).isEqualTo(
                Tools.html("<b>IPv4 address</b>\nThe IPv4 address to be configured."));
        assertThat(crmXml.getLongDesc(ipaddr, "cidr_netmask")).isEqualTo(Tools.html("<b>CIDR netmask</b>\n"));
        assertThat(crmXml.getParamType(ipaddr, "ip")).isEqualTo("string");
        assertThat(crmXml.isIntegerValue(ipaddr, "cidr_netmask")).isTrue();
        assertThat(crmXml.isBoolean(ipaddr, "force_stop")).isTrue();
        assertThat(crmXml.isLabel(ipaddr, "ip")).isFalse();
        assertThat(crmXml.isTimeType(ipaddr, "failure-timeout")).isTrue();
        assertThat(ipaddr.isProbablyMasterSlave()).isFalse();
    }

    @Test
    void metaDataDefaultsHaveWorkarounds() {
        final ResourceAgent ipaddr = crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf");

        assertThat(crmXml.getDefaultValue(ipaddr, "nic")).isEmpty();
        assertThat(crmXml.getDefaultValue(ipaddr, "force_stop")).isEqualTo("false");
        assertThat(crmXml.getDefaultValue(ipaddr, "is-managed")).isEqualTo("true");
        assertThat(crmXml.getPreferredValue(ipaddr, "is-managed")).isNull();
    }

    @Test
    void actionsAreParsedIntoOperationDefaults() {
        final ResourceAgent ipaddr = crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf");

        assertThat(ipaddr.getOperationDefault("start", "timeout")).isEqualTo(new StringValue("20", CrmXml.getUnitSecond()));
        assertThat(ipaddr.getOperationDefault("stop", "timeout")).isEqualTo(new StringValue("5", CrmXml.getUnitSecond()));
        assertThat(ipaddr.getOperationDefault("monitor", "interval")).isEqualTo(
                new StringValue("10", CrmXml.getUnitSecond()));
        assertThat(ipaddr.getOperationDefault("monitor", "start-delay")).isEqualTo(
                new StringValue("1", CrmXml.getUnitMinute()));
        assertThat(ipaddr.getOperationDefault("monitor", "depth")).isEqualTo(new StringValue("0"));
        assertThat(ipaddr.getOperationDefault("monitor", "role")).isEqualTo(new StringValue("Slave"));
        assertThat(ipaddr.getOperationDefault("monitor", CrmXml.PARAM_OCF_CHECK_LEVEL).isNothingSelected()).isTrue();
        assertThat(ipaddr.getOperationDefault("start", "start-delay")).isNull();
        assertThat(ipaddr.getOperationNames()).doesNotContain("status ");
    }

    @Test
    void stonithMetaDataGetsStonithParameters() {
        final ResourceAgent ipmi = crmXml.getResourceAgent("external/ipmi", "heartbeat", "stonith");

        assertThat(ipmi.isMetaDataLoaded()).isTrue();
        assertThat(crmXml.getOcfMetaDataParameters(ipmi, false)).contains("hostname", "stonith-timeout",
                CrmXml.STONITH_PRIORITY_INSTANCE_ATTR, "pcmk_host_check", "pcmk_host_list", "pcmk_host_map");
        assertThat(crmXml.getDefaultValue(ipmi, "verbose")).isEqualTo("false");
        assertThat(crmXml.getDefaultValue(ipmi, "pcmk_host_check")).isEqualTo("dynamic-list");
        assertThat(crmXml.getDefaultValue(ipmi, CrmXml.STONITH_PRIORITY_INSTANCE_ATTR)).isEqualTo("0");
        assertThat(crmXml.isTimeType(ipmi, "stonith-timeout")).isTrue();
        assertThat(crmXml.isIntegerValue(ipmi, CrmXml.STONITH_PRIORITY_INSTANCE_ATTR)).isTrue();
        assertThat(crmXml.getComboBoxChoices(ipmi, "hostlist", false)).containsExactly(new StringValue(),
                new StringValue("node1 node2"), new StringValue("node1"), new StringValue("node2"));
        assertThat(crmXml.getComboBoxChoices(ipmi, "pcmk_host_list", false)).hasSize(4);
        assertThat(crmXml.getComboBoxChoices(ipmi, "action", false)).containsExactly(new StringValue("on"),
                new StringValue("off"), new StringValue("reboot"));
    }

    @Test
    void pingAgentIsProbablyCloneWithRequiredHostList() {
        final ResourceAgent ping = crmXml.getResourceAgent("ping", "pacemaker", "ocf");

        assertThat(ping.isProbablyClone()).isTrue();
        assertThat(crmXml.isRequired(ping, "host_list")).isTrue();
        assertThat(crmXml.getParamType(ping, "multiplier")).isNull();
        assertThat(crmXml.getDefaultValue(ping, "multiplier")).isEqualTo("1");
    }

    @Test
    void masterLineMarksAgentAsProbablyMasterSlave() {
        assertThat(crmXml.getResourceAgent("Stateful", "pacemaker", "ocf").isProbablyMasterSlave()).isTrue();
    }

    @Test
    void agentsWithIgnoredDefaultsAreMarked() {
        assertThat(crmXml.getResourceAgent("iSCSITarget", "heartbeat", "ocf").isIgnoreDefaults()).isTrue();
        assertThat(crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf").isIgnoreDefaults()).isFalse();
    }

    @Test
    void agentWithoutMetaDataIsNotLoaded() {
        assertThat(crmXml.getResourceAgent("Dummy", "heartbeat", "ocf").isMetaDataLoaded()).isFalse();
    }

    @Test
    void unknownResourceAgentIsCreatedAndCached() {
        final ResourceAgent unknown = crmXml.getResourceAgent("Missing", "heartbeat", "ocf");

        assertThat(unknown.isMetaDataLoaded()).isFalse();
        assertThat(crmXml.getResourceAgent("Missing", "heartbeat", "ocf")).isSameAs(unknown);
    }

    @Test
    void unknownLsbResourceAgentGetsLsbSetup() {
        final ResourceAgent unknown = crmXml.getResourceAgent("nginx", "heartbeat", "lsb");

        assertThat(crmXml.getShortDesc(unknown)).isEqualTo("/etc/init.d/nginx");
        assertThat(unknown.hasParameter("1")).isTrue();
    }

    @Test
    void checkBoxChoicesFollowTheCaseOfTheDefault() {
        final ResourceAgent ipaddr = crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf");

        assertThat(crmXml.getCheckBoxChoices(ipaddr, "lvs_support")).containsExactly(new StringValue("yes"),
                new StringValue("no"));
        assertThat(crmXml.getCheckBoxChoices(ipaddr, "unique_clone_address")).containsExactly(new StringValue("Yes"),
                new StringValue("No"));
        assertThat(crmXml.getCheckBoxChoices(ipaddr, "flush_routes")).containsExactly(new StringValue("True"),
                new StringValue("False"));
        assertThat(crmXml.getCheckBoxChoices(ipaddr, "force_stop")).containsExactly(TRUE, FALSE);
        assertThat(crmXml.getCheckBoxChoices(ipaddr, "ip")).containsExactly(TRUE, FALSE);
    }

    @Test
    void advancedParametersDependOnRequiredAndMetaAttributes() {
        final ResourceAgent ipaddr = crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf");

        assertThat(crmXml.isAdvanced(ipaddr, "ip")).isFalse();
        assertThat(crmXml.isAdvanced(ipaddr, "nic")).isTrue();
        assertThat(crmXml.isAdvanced(ipaddr, "cidr_netmask")).isFalse();
        assertThat(crmXml.isAdvanced(ipaddr, "target-role")).isFalse();
        assertThat(crmXml.isAdvanced(ipaddr, "priority")).isTrue();
        assertThat(crmXml.isMetaAttr(ipaddr, "target-role")).isTrue();
        assertThat(crmXml.isMetaAttr(ipaddr, "ip")).isFalse();
        assertThat(crmXml.getAccessType(ipaddr, "target-role")).isEqualTo(AccessMode.ADMIN);
        assertThat(crmXml.getAccessType(ipaddr, "ip")).isEqualTo(AccessMode.ADMIN);
    }

    @Test
    void sectionForDisplayDependsOnParameterKind() {
        final ResourceAgent ipaddr = crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf");

        assertThat(crmXml.getSectionForDisplay(ipaddr, "cidr_netmask")).isEqualTo(Tools.getString("CRMXML.OtherOptions"));
        assertThat(crmXml.getSectionForDisplay(ipaddr, "target-role")).isEqualTo(
                Tools.getString("CRMXML.MetaAttrOptions"));
        assertThat(crmXml.getSectionForDisplay(ipaddr, "ip")).isEqualTo(Tools.getString("CRMXML.RequiredOptions"));
        assertThat(crmXml.getSectionForDisplay(ipaddr, "nic")).isEqualTo(Tools.getString("CRMXML.OptionalOptions"));
        assertThat(crmXml.getSectionForDisplay(ipaddr, ServiceInfo.GUI_ID)).isEqualTo("Resource");
    }

    @Test
    void targetRoleChoicesDependOnMasterSlave() {
        final ResourceAgent ipaddr = crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf");

        assertThat(crmXml.getComboBoxChoices(ipaddr, "target-role", false)).containsExactly(new StringValue(),
                new StringValue("started"), new StringValue("stopped"));
        assertThat(crmXml.getComboBoxChoices(ipaddr, "target-role", true)).containsExactly(new StringValue(),
                new StringValue("master"), new StringValue("started"), new StringValue("slave"),
                new StringValue("stopped"));
        assertThat(crmXml.getComboBoxChoices(ipaddr, "is-managed", true)).containsExactly(TRUE, FALSE);
    }

    @Test
    void groupResourceAgentHasGroupMetaAttributes() {
        final ResourceAgent group = crmXml.getGroupResourceAgent();

        assertThat(group.isGroup()).isTrue();
        assertThat(group.isMetaDataLoaded()).isTrue();
        assertThat(crmXml.getOcfMetaDataParameters(group, false)).contains(CrmXml.GROUP_ORDERED_META_ATTR, "collocated",
                "target-role");
        assertThat(crmXml.getDefaultValue(group, CrmXml.GROUP_ORDERED_META_ATTR)).isEqualTo("true");
        assertThat(crmXml.isAdvanced(group, "target-role")).isFalse();
        assertThat(crmXml.isAdvanced(group, "is-managed")).isTrue();
    }

    @Test
    void cloneResourceAgentHasMasterSlaveOnlyParameters() {
        final ResourceAgent clone = crmXml.getCloneResourceAgent();

        assertThat(clone.isClone()).isTrue();
        assertThat(crmXml.getOcfMetaDataParameters(clone, true)).contains("master-max", "master-node-max", "clone-max");
        assertThat(crmXml.getOcfMetaDataParameters(clone, false)).contains("clone-max", "notify", "interleave")
                                                                 .doesNotContain("master-max");
        assertThat(crmXml.getPreferredValue(clone, "clone-max")).isEqualTo("2");
        assertThat(crmXml.getPreferredValue(clone, "interleave")).isEqualTo("true");
        assertThat(crmXml.isAdvanced(clone, "target-role")).isTrue();
    }

    @Test
    void hardcodedGlobalParametersAreAvailable() {
        assertThat(crmXml.getGlobalParameters()).contains("symmetric-cluster", "stonith-enabled", "no-quorum-policy",
                "dc-version", "cluster-infrastructure", "stonith-action", "dc-deadtime", "maintenance-mode");
        assertThat(crmXml.getGlobalType("stonith-enabled")).isEqualTo("boolean");
        assertThat(crmXml.isGlobalBoolean("stonith-enabled")).isTrue();
        assertThat(crmXml.isGlobalInteger("default-action-timeout")).isTrue();
        assertThat(crmXml.isGlobalLabel("dc-version")).isTrue();
        assertThat(crmXml.isGlobalTimeType("dc-version")).isFalse();
        assertThat(crmXml.getGlobalParamDefault("stonith-enabled")).isEqualTo(TRUE);
        assertThat(crmXml.getGlobalParamDefault("stonith-action")).isEqualTo(new StringValue("reboot"));
        assertThat(crmXml.getGlobalPreferredValue("stonith-action")).isNull();
        assertThat(crmXml.getGlobalComboBoxChoices("no-quorum-policy")).containsExactly(new StringValue("ignore"),
                new StringValue("stop"), new StringValue("freeze"), new StringValue("suicide"));
        assertThat(crmXml.isGlobalRequired("stonith-enabled")).isTrue();
        assertThat(crmXml.isGlobalRequired("batch-limit")).isFalse();
        assertThat(crmXml.isGlobalParamAdvanced("no-quorum-policy")).isFalse();
        assertThat(crmXml.isGlobalParamAdvanced("batch-limit")).isTrue();
        assertThat(crmXml.getGlobalParamAccessType("dc-version")).isEqualTo(AccessMode.NEVER);
        assertThat(crmXml.getGlobalParamAccessType("maintenance-mode")).isEqualTo(AccessMode.OP);
        assertThat(crmXml.getGlobalParamAccessType("batch-limit")).isEqualTo(AccessMode.ADMIN);
        assertThat(crmXml.getGlobalSectionForDisplay("stonith-enabled")).isEqualTo(
                Tools.getString("CRMXML.GlobalRequiredOptions"));
        assertThat(crmXml.getGlobalSectionForDisplay("batch-limit")).isEqualTo(
                Tools.getString("CRMXML.GlobalOptionalOptions"));
    }

    @Test
    void globalShortDescriptionsAreDerivedFromParameterNames() {
        assertThat(crmXml.getGlobalShortDesc("dc-deadtime")).isEqualTo("DC Deadtime");
        assertThat(crmXml.getGlobalShortDesc("crmd-integration-timeout")).isEqualTo("CRMD Integration Timeout");
        assertThat(crmXml.getGlobalShortDesc("stop-orphan-resources")).isEqualTo("Stop Orphan Resources");
        assertThat(crmXml.getGlobalShortDesc("unknown-param")).isEqualTo("unknown-param");
        assertThat(crmXml.getGlobalLongDesc("stonith-enabled")).isEqualTo(
                Tools.html("<b>Stonith Enabled</b>\nStonith Enabled"));
        assertThat(crmXml.getGlobalLongDesc("unknown-param")).isEqualTo(Tools.html("<b>unknown-param</b>\n"));
    }

    @Test
    void clusterMetaDataAddsAndOverridesGlobalParameters() {
        crmXml.parseClusterMetaData(readFile("cluster-meta-data.xml"));

        assertThat(crmXml.getGlobalParameters()).contains("new-param", "int-param");
        assertThat(crmXml.getGlobalLongDesc("no-quorum-policy")).isEqualTo(
                Tools.html("<b>No Quorum Policy</b>\nWhat to do when the cluster does not have quorum."));
        assertThat(crmXml.getGlobalType("no-quorum-policy")).isEqualTo("enum");
        assertThat(crmXml.getGlobalParamDefault("no-quorum-policy")).isEqualTo(new StringValue("stop"));
        assertThat(crmXml.isGlobalRequired("new-param")).isTrue();
        assertThat(crmXml.getGlobalComboBoxChoices("new-param")).containsExactly(TRUE, FALSE);
        assertThat(crmXml.getGlobalParamDefault("int-param").isNothingSelected()).isTrue();
        assertThat(crmXml.getGlobalComboBoxChoices("int-param")).contains(new StringValue("INFINITY"));
        assertThat(crmXml.isGlobalTimeType("stonith-timeout")).isTrue();
        assertThat(crmXml.getGlobalParamDefault("stonith-timeout")).isEqualTo(
                new StringValue("60", CrmXml.getUnitSecond()));
        assertThat(crmXml.getGlobalParamDefault("cluster-delay")).isEqualTo(new StringValue("abc"));
        assertThat(crmXml.getGlobalParamDefault("expected-quorum-votes").isNothingSelected()).isTrue();
    }

    @Test
    void invalidClusterMetaDataIsIgnored() {
        final int globalParamCount = crmXml.getGlobalParameters().length;

        crmXml.parseClusterMetaData("not xml");
        crmXml.parseClusterMetaData("<other/>");
        crmXml.parseClusterMetaData("<metadata><resource-agent name=\"x\"/></metadata>");

        assertThat(crmXml.getGlobalParameters()).hasSize(globalParamCount);
    }

    @Test
    void globalBooleanParameterAcceptsOnlyBooleanValues() {
        for (final String value : new String[]{"true", "false", "True", "False", "yes", "no"}) {
            assertThat(crmXml.checkGlobalParam("stonith-enabled", new StringValue(value))).as(value).isTrue();
        }
        assertThat(crmXml.checkGlobalParam("stonith-enabled", new StringValue("maybe"))).isFalse();
        assertThat(crmXml.checkGlobalParam("stonith-enabled", null)).isFalse();
    }

    @Test
    void globalIntegerParameterAcceptsNumbersAndInfinity() {
        for (final String value : new String[]{"10", "-5", "INFINITY", "+INFINITY", "-INFINITY"}) {
            assertThat(crmXml.checkGlobalParam("default-action-timeout", new StringValue(value))).as(value).isTrue();
        }
        assertThat(crmXml.checkGlobalParam("default-action-timeout", new StringValue())).isTrue();
        assertThat(crmXml.checkGlobalParam("default-action-timeout", new StringValue("1a"))).isFalse();
    }

    @Test
    void globalTimeParameterAcceptsTimeUnits() {
        crmXml.parseClusterMetaData(readFile("cluster-meta-data.xml"));

        for (final String value : new String[]{"60", "60s", "100ms", "5min", "2h", "-1"}) {
            assertThat(crmXml.checkGlobalParam("stonith-timeout", new StringValue(value))).as(value).isTrue();
        }
        assertThat(crmXml.checkGlobalParam("stonith-timeout", new StringValue("5 days"))).isFalse();
    }

    @Test
    void requiredGlobalStringParameterMustBeSet() {
        assertThat(crmXml.checkGlobalParam("no-quorum-policy", new StringValue())).isFalse();
        assertThat(crmXml.checkGlobalParam("no-quorum-policy", new StringValue("stop"))).isTrue();
        assertThat(crmXml.checkGlobalParam("stonith-action", new StringValue())).isTrue();
    }

    @Test
    void resourceParameterIsCheckedByItsType() {
        final ResourceAgent ipaddr = crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf");
        crmXml.getRscDefaultsParameters();

        assertThat(crmXml.checkParam(ipaddr, "ip", new StringValue())).isFalse();
        assertThat(crmXml.checkParam(ipaddr, "ip", new StringValue("10.0.0.1"))).isTrue();
        assertThat(crmXml.checkParam(ipaddr, "nic", new StringValue())).isTrue();
        assertThat(crmXml.checkParam(ipaddr, "cidr_netmask", new StringValue("24"))).isTrue();
        assertThat(crmXml.checkParam(ipaddr, "cidr_netmask", new StringValue("/24"))).isFalse();
        assertThat(crmXml.checkParam(ipaddr, "force_stop", new StringValue("no"))).isTrue();
        assertThat(crmXml.checkParam(ipaddr, "force_stop", new StringValue("1"))).isFalse();
        assertThat(crmXml.checkParam(ipaddr, "failure-timeout", new StringValue("30s"))).isTrue();
        assertThat(crmXml.checkParam(ipaddr, "failure-timeout", new StringValue("soon"))).isFalse();
    }

    @Test
    void disabledMigrationThresholdIsAValidInteger() {
        final ResourceAgent ipaddr = crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf");
        crmXml.getRscDefaultsParameters();

        assertThat(crmXml.checkParam(ipaddr, "migration-threshold", CrmXml.DISABLED_IN_COMBOBOX)).isTrue();
        assertThat(crmXml.checkParam(ipaddr, "migration-threshold", new StringValue("x"))).isFalse();
    }

    @Test
    void rscDefaultsParametersContainMetaAndCloneAttributes() {
        final Map<String, String> params = crmXml.getRscDefaultsParameters();

        assertThat(params).containsOnlyKeys("target-role", "is-managed", "migration-threshold", "priority",
                "multiple-active", "allow-migrate", "resource-stickiness", "failure-timeout", "master-max",
                "master-node-max", "clone-max", "clone-node-max", "notify", "globally-unique", "ordered", "interleave");
        assertThat(crmXml.getRscDefaultsParameters()).isSameAs(params);
    }

    @Test
    void rscDefaultsMetaAttributesDescribeThemselves() {
        crmXml.getRscDefaultsParameters();

        assertThat(crmXml.getRscDefaultsMetaAttrSection("clone-max")).isEqualTo("Clone Resource Defaults");
        assertThat(crmXml.getRscDefaultsMetaAttrSection("master-max")).isEqualTo("Master / Slave Resource Defaults");
        assertThat(crmXml.getRscDefaultsMetaAttrSection("target-role")).isEqualTo(
                Tools.getString("CRMXML.RscDefaultsSection"));
        assertThat(crmXml.getRscDefaultsMetaAttrDefault("is-managed")).isEqualTo(TRUE);
        assertThat(crmXml.getRscDefaultsPreferred("is-managed")).isNull();
        assertThat(crmXml.getRscDefaultsComboBoxChoices("priority")).containsExactly(new StringValue("0"),
                new StringValue("5"), new StringValue("10"));
        assertThat(crmXml.getRscDefaultsCheckBoxChoices("notify")).containsExactly(TRUE, FALSE);
        assertThat(crmXml.getRscDefaultsMetaAttrShortDesc("notify")).isEqualTo("Notify");
        assertThat(crmXml.getRscDefaultsMetaAttrLongDesc("target-role")).isEqualTo(
                Tools.getString("CRMXML.TargetRole.LongDesc"));
        assertThat(crmXml.getRscDefaultsMetaAttrType("priority")).isEqualTo("integer");
        assertThat(crmXml.isRscDefaultsAdvanced("target-role")).isFalse();
        assertThat(crmXml.isRscDefaultsAdvanced("priority")).isTrue();
        assertThat(crmXml.getRscDefaultsMetaAttrAccessType("master-max")).isEqualTo(AccessMode.GOD);
        assertThat(crmXml.getRscDefaultsMetaAttrAccessType("target-role")).isEqualTo(AccessMode.ADMIN);
        assertThat(crmXml.isRscDefaultsRequired("target-role")).isFalse();
        assertThat(crmXml.isRscDefaultsInteger("priority")).isTrue();
        assertThat(crmXml.isRscDefaultsLabel("priority")).isFalse();
        assertThat(crmXml.isRscDefaultsMetaAttrBoolean("is-managed")).isTrue();
        assertThat(crmXml.isRscDefaultsTimeType("failure-timeout")).isTrue();
    }

    @Test
    void rscDefaultsMetaAttributeIsCheckedByItsType() {
        crmXml.getRscDefaultsParameters();

        assertThat(crmXml.checkMetaAttrParam("migration-threshold", CrmXml.DISABLED_IN_COMBOBOX)).isTrue();
        assertThat(crmXml.checkMetaAttrParam("priority", new StringValue("abc"))).isFalse();
        assertThat(crmXml.checkMetaAttrParam("is-managed", new StringValue("maybe"))).isFalse();
        assertThat(crmXml.checkMetaAttrParam("is-managed", FALSE)).isTrue();
        assertThat(crmXml.checkMetaAttrParam("target-role", new StringValue())).isTrue();
    }

    @Test
    void orderParametersAreHardcoded() {
        assertThat(crmXml.getOrderParameters()).containsExactly("first-action", "then-action", "symmetrical", "score");
        assertThat(crmXml.getResourceSetOrderParameters()).containsExactly("score");
        assertThat(crmXml.getRscSetOrdConnectionParameters()).containsExactly("action", "sequential",
                CrmXml.REQUIRE_ALL_ATTR);
        assertThat(crmXml.getOrderParamShortDesc("symmetrical")).isEqualTo("Symmetrical");
        assertThat(crmXml.getOrderParamShortDesc("other")).isEqualTo("other");
        assertThat(crmXml.getOrderParamLongDesc("first-action")).isEqualTo(
                Tools.html("<b>first order action</b>\n@FIRST-RSC@ order action"));
        assertThat(crmXml.getOrderParamLongDesc("other")).isEqualTo(Tools.html("<b>other</b>\n"));
        assertThat(crmXml.getOrderParamDefault("symmetrical")).isEqualTo(TRUE);
        assertThat(crmXml.getOrderParamDefault(CrmXml.REQUIRE_ALL_ATTR)).isEqualTo(CrmXml.REQUIRE_ALL_TRUE_VALUE);
        assertThat(crmXml.getOrderParamPreferred("score")).isEqualTo(CrmXml.INFINITY_VALUE);
        assertThat(crmXml.getOrderParamPreferred("sequential")).isEqualTo(FALSE);
        assertThat(crmXml.getOrderParamPossibleChoices("first-action", false)).containsExactly(new StringValue(),
                new StringValue("start"), new StringValue("stop"));
        assertThat(crmXml.getOrderParamPossibleChoices("first-action", true)).containsExactly(new StringValue(),
                new StringValue("start"), new StringValue("promote"), new StringValue("demote"),
                new StringValue("stop"));
        assertThat(crmXml.isOrderBoolean("symmetrical")).isTrue();
        assertThat(crmXml.isOrderInteger("score")).isTrue();
        assertThat(crmXml.isOrderLabel("score")).isFalse();
        assertThat(crmXml.isOrderTimeType("score")).isFalse();
        assertThat(crmXml.isOrderRequired("score")).isFalse();
        assertThat(crmXml.getOrderSectionToDisplay("score")).isEqualTo(Tools.getString("CRMXML.OrderSectionParams"));
    }

    @Test
    void orderParameterIsCheckedByItsType() {
        assertThat(crmXml.checkOrderParam("symmetrical", TRUE)).isTrue();
        assertThat(crmXml.checkOrderParam("symmetrical", new StringValue("x"))).isFalse();
        assertThat(crmXml.checkOrderParam("score", new StringValue("-INFINITY"))).isTrue();
        assertThat(crmXml.checkOrderParam("score", new StringValue("high"))).isFalse();
        assertThat(crmXml.checkOrderParam("first-action", new StringValue())).isTrue();
    }

    @Test
    void colocationParametersAreHardcoded() {
        assertThat(crmXml.getColocationParameters()).containsExactly("rsc-role", "with-rsc-role", "score");
        assertThat(crmXml.getResourceSetColocationParameters()).containsExactly("score");
        assertThat(crmXml.getResourceSetColConnectionParameters()).containsExactly("role", "sequential");
        assertThat(crmXml.getColocationParamShortDesc("rsc-role")).isEqualTo("rsc col role");
        assertThat(crmXml.getColocationParamShortDesc("other")).isEqualTo("other");
        assertThat(crmXml.getColocationParamLongDesc("with-rsc-role")).isEqualTo(
                Tools.html("<b>with-rsc col role</b>\n@WITH-RSC@ colocation role"));
        assertThat(crmXml.getColocationParamLongDesc("other")).isEqualTo(Tools.html("<b>other</b>\n"));
        assertThat(crmXml.getColocationParamType("score")).isEqualTo("integer");
        assertThat(crmXml.getColocationParamDefault("sequential")).isEqualTo(TRUE);
        assertThat(crmXml.getColocationParamPreferred("score")).isEqualTo(CrmXml.INFINITY_VALUE);
        assertThat(crmXml.getColocationParamComboBoxChoices("role", false)).containsExactly(new StringValue(),
                new StringValue("Stopped"), new StringValue("Started"));
        assertThat(crmXml.getColocationParamComboBoxChoices("role", true)).containsExactly(new StringValue(),
                new StringValue("Stopped"), new StringValue("Started"), new StringValue("Master"),
                new StringValue("Slave"));
        assertThat(crmXml.isColocationInteger("score")).isTrue();
        assertThat(crmXml.isColocationLabel("score")).isFalse();
        assertThat(crmXml.isColocationBoolean("sequential")).isTrue();
        assertThat(crmXml.isColocationTimeType("score")).isFalse();
        assertThat(crmXml.isColocationRequired("score")).isFalse();
        assertThat(crmXml.getColocationSectionForDisplay("score")).isEqualTo(
                Tools.getString("CRMXML.ColocationSectionParams"));
    }

    @Test
    void colocationParameterIsCheckedByItsType() {
        assertThat(crmXml.checkColocationParam("score", new StringValue("INFINITY"))).isTrue();
        assertThat(crmXml.checkColocationParam("score", new StringValue())).isTrue();
        assertThat(crmXml.checkColocationParam("score", new StringValue("abc"))).isFalse();
        assertThat(crmXml.checkColocationParam("sequential", FALSE)).isTrue();
        assertThat(crmXml.checkColocationParam("sequential", new StringValue("maybe"))).isFalse();
        assertThat(crmXml.checkColocationParam("rsc-role", new StringValue())).isTrue();
    }

    @Test
    void unitsAreDefined() {
        assertThat(CrmXml.getUnits()).containsExactly(CrmXml.getUnitMilliSec(), CrmXml.getUnitMicroSec(),
                CrmXml.getUnitSecond(), CrmXml.getUnitMinute(), CrmXml.getUnitHour());
        assertThat(CrmXml.getUnitHour().getShortName()).isEqualTo("h");
    }

    static String readFile(final String name) {
        try {
            return Resources.toString(Resources.getResource("lcmc/crm/domain/" + name), Charsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
