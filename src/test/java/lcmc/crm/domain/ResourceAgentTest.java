package lcmc.crm.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import lcmc.cluster.ui.widget.Widget;
import lcmc.common.domain.Application;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.crm.ui.resource.ServiceInfo;

class ResourceAgentTest {

    @Test
    void primitiveHasInfoParametersInResourceSection() {
        final ResourceAgent resourceAgent = new ResourceAgent("IPaddr2", "heartbeat", "ocf");

        assertThat(resourceAgent.getParameters(false)).containsExactly(ServiceInfo.GUI_ID, ServiceInfo.PCMK_ID,
                ServiceInfo.RA_PARAM);
        assertThat(resourceAgent.getSection(ServiceInfo.GUI_ID)).isEqualTo("Resource");
        assertThat(resourceAgent.getSection(ServiceInfo.PCMK_ID)).isEqualTo("Resource");
        assertThat(resourceAgent.getDefaultValue(ServiceInfo.PCMK_ID)).isEqualTo("new...");
        assertThat(resourceAgent.getDefaultValue(ServiceInfo.RA_PARAM)).isEqualTo("ocf:IPaddr2");
        assertThat(resourceAgent.getShortDesc(ServiceInfo.GUI_ID)).isEqualTo("Name");
        assertThat(resourceAgent.getLongDesc(ServiceInfo.RA_PARAM)).isEqualTo("Resource Agent");
        assertThat(resourceAgent.isRequired(ServiceInfo.GUI_ID)).isTrue();
        assertThat(resourceAgent.isRequired(ServiceInfo.RA_PARAM)).isTrue();
        assertThat(resourceAgent.getFieldType(ServiceInfo.PCMK_ID)).isEqualTo(Widget.Type.LABELFIELD);
        assertThat(resourceAgent.getFieldType(ServiceInfo.GUI_ID)).isNull();
    }

    @Test
    void cloneHasSetSectionAndNoResourceAgentParameter() {
        final ResourceAgent resourceAgent = new ResourceAgent(Application.PM_CLONE_SET_NAME, "", "clone");

        assertThat(resourceAgent.isClone()).isTrue();
        assertThat(resourceAgent.getParameters(false)).containsExactly(ServiceInfo.GUI_ID, ServiceInfo.PCMK_ID);
        assertThat(resourceAgent.getSection(ServiceInfo.PCMK_ID)).isEqualTo("Set");
    }

    @Test
    void groupHasGroupSectionAndNoResourceAgentParameter() {
        final ResourceAgent resourceAgent = new ResourceAgent(Application.PACEMAKER_GROUP_NAME, "", "group");

        assertThat(resourceAgent.isGroup()).isTrue();
        assertThat(resourceAgent.hasParameter(ServiceInfo.RA_PARAM)).isFalse();
        assertThat(resourceAgent.getSection(ServiceInfo.GUI_ID)).isEqualTo("Group");
    }

    @Test
    void raStringAndMenuNameOmitHeartbeatProvider() {
        final ResourceAgent resourceAgent = new ResourceAgent("Filesystem", ResourceAgent.HEARTBEAT_PROVIDER, "ocf");

        assertThat(resourceAgent.getRAString()).isEqualTo("ocf:Filesystem");
        assertThat(resourceAgent.getPullDownMenuName()).isEqualTo("Filesystem");
    }

    @Test
    void raStringAndMenuNameContainOtherProvider() {
        final ResourceAgent resourceAgent = new ResourceAgent("drbd", "linbit", "ocf");

        assertThat(resourceAgent.getRAString()).isEqualTo("ocf:linbit:drbd");
        assertThat(resourceAgent.getPullDownMenuName()).isEqualTo("linbit:drbd");
        assertThat(resourceAgent.getServiceName()).isEqualTo("drbd");
        assertThat(resourceAgent.getProvider()).isEqualTo("linbit");
        assertThat(resourceAgent.getResourceClass()).isEqualTo("ocf");
    }

    @Test
    void equalAgentsHaveSameNameAndClass() {
        final ResourceAgent resourceAgent = new ResourceAgent("Dummy", "heartbeat", "ocf");
        final ResourceAgent same = new ResourceAgent("Dummy", "heartbeat", "ocf");

        assertThat(resourceAgent).isEqualTo(same);
        assertThat(resourceAgent.hashCode()).isEqualTo(same.hashCode());
        assertThat(resourceAgent).isNotEqualTo(new ResourceAgent("Dummy", "heartbeat", "lsb"));
        assertThat(resourceAgent).isNotEqualTo(new ResourceAgent("Stateful", "heartbeat", "ocf"));
        assertThat(resourceAgent).isNotEqualTo("Dummy");
    }

    @Test
    void agentsWithNullNameAndClassAreEqual() {
        assertThat(new ResourceAgent(null, "p", null)).isEqualTo(new ResourceAgent(null, "p", null));
        assertThat(new ResourceAgent(null, "p", null).hashCode()).isZero();
    }

    @Test
    void typePredicatesDependOnNameProviderAndClass() {
        assertThat(new ResourceAgent("Filesystem", "heartbeat", "ocf").isFilesystem()).isTrue();
        assertThat(new ResourceAgent("Filesystem", "heartbeat", "lsb").isFilesystem()).isFalse();
        assertThat(new ResourceAgent("drbddisk", "heartbeat", "heartbeat").isDrbddisk()).isTrue();
        assertThat(new ResourceAgent("drbddisk", "heartbeat", "ocf").isDrbddisk()).isFalse();
        assertThat(new ResourceAgent("drbd", "linbit", "ocf").isLinbitDrbd()).isTrue();
        assertThat(new ResourceAgent("drbd", "linbit", "ocf").isHbDrbd()).isFalse();
        assertThat(new ResourceAgent("drbd", "heartbeat", "ocf").isHbDrbd()).isTrue();
        assertThat(new ResourceAgent("IPaddr", "heartbeat", "ocf").isIPaddr()).isTrue();
        assertThat(new ResourceAgent("IPaddr2", "heartbeat", "ocf").isIPaddr()).isTrue();
        assertThat(new ResourceAgent("IPaddr2", "heartbeat", "lsb").isIPaddr()).isFalse();
        assertThat(new ResourceAgent("VirtualDomain", "heartbeat", "ocf").isVirtualDomain()).isTrue();
        assertThat(new ResourceAgent("external/ipmi", "heartbeat", "stonith").isStonith()).isTrue();
        assertThat(new ResourceAgent("x", "heartbeat", "heartbeat").isHeartbeatClass()).isTrue();
        assertThat(new ResourceAgent("x", "heartbeat", "ocf").isOCFClass()).isTrue();
        assertThat(new ResourceAgent("ping", "pacemaker", "ocf").isPingService()).isTrue();
        assertThat(new ResourceAgent("pingd", "pacemaker", "ocf").isPingService()).isTrue();
        assertThat(new ResourceAgent("pinger", "pacemaker", "ocf").isPingService()).isFalse();
        assertThat(new ResourceAgent("Group", "", "clone").isGroup()).isFalse();
        assertThat(new ResourceAgent(Application.PM_CLONE_SET_NAME, "", "group").isClone()).isFalse();
    }

    @Test
    void masterParameterIsOnlyInMasterSlaveList() {
        final ResourceAgent resourceAgent = new ResourceAgent("Stateful", "pacemaker", "ocf");

        resourceAgent.addMasterParameter("master-max");
        resourceAgent.addParameter("state");

        assertThat(resourceAgent.getParameters(true)).endsWith("master-max", "state");
        assertThat(resourceAgent.getParameters(false)).contains("state").doesNotContain("master-max");
        assertThat(resourceAgent.hasParameter("master-max")).isFalse();
        assertThat(resourceAgent.hasParameter("state")).isTrue();
    }

    @Test
    void parameterAttributesAreStoredForKnownParameter() {
        final ResourceAgent resourceAgent = new ResourceAgent("Dummy", "heartbeat", "ocf");
        final Value[] choices = {new StringValue("a"), new StringValue("b")};
        resourceAgent.addParameter("state");

        resourceAgent.setParamRequired("state", true);
        resourceAgent.setParamLongDesc("state", "long");
        resourceAgent.setParamShortDesc("state", "short");
        resourceAgent.setParamType("state", "string");
        resourceAgent.setParamDefault("state", "def");
        resourceAgent.setParamPreferred("state", "pref");
        resourceAgent.setParamPossibleChoices("state", choices);
        resourceAgent.setParamIsMetaAttr("state", true);
        resourceAgent.setSection("state", "Section");

        assertThat(resourceAgent.isRequired("state")).isTrue();
        assertThat(resourceAgent.getLongDesc("state")).isEqualTo("long");
        assertThat(resourceAgent.getShortDesc("state")).isEqualTo("short");
        assertThat(resourceAgent.getParamType("state")).isEqualTo("string");
        assertThat(resourceAgent.getDefaultValue("state")).isEqualTo("def");
        assertThat(resourceAgent.getPreferredValue("state")).isEqualTo("pref");
        assertThat(resourceAgent.getComboBoxChoices("state")).isSameAs(choices);
        assertThat(resourceAgent.isParamMetaAttr("state")).isTrue();
        assertThat(resourceAgent.getSection("state")).isEqualTo("Section");
    }

    @Test
    void requiredAndMetaAttrFlagsCanBeCleared() {
        final ResourceAgent resourceAgent = new ResourceAgent("Dummy", "heartbeat", "ocf");
        resourceAgent.addParameter("state");
        resourceAgent.setParamRequired("state", true);
        resourceAgent.setParamIsMetaAttr("state", true);

        resourceAgent.setParamRequired("state", false);
        resourceAgent.setParamIsMetaAttr("state", false);

        assertThat(resourceAgent.isRequired("state")).isFalse();
        assertThat(resourceAgent.isParamMetaAttr("state")).isFalse();
    }

    @Test
    void attributesOfUnknownParameterAreIgnored() {
        final ResourceAgent resourceAgent = new ResourceAgent("Dummy", "heartbeat", "ocf");

        resourceAgent.setParamType("unknown", "string");
        resourceAgent.setParamDefault("unknown", "x");
        resourceAgent.setParamRequired("unknown", true);

        assertThat(resourceAgent.getParamType("unknown")).isNull();
        assertThat(resourceAgent.getDefaultValue("unknown")).isNull();
        assertThat(resourceAgent.isRequired("unknown")).isFalse();
    }

    @Test
    void masterSlaveChoicesFallBackToNormalChoices() {
        final ResourceAgent resourceAgent = new ResourceAgent("Stateful", "pacemaker", "ocf");
        final Value[] choices = {new StringValue("a")};
        final Value[] msChoices = {new StringValue("Master")};
        resourceAgent.addParameter("p1");
        resourceAgent.addParameter("p2");
        resourceAgent.setParamPossibleChoices("p1", choices);
        resourceAgent.setParamPossibleChoices("p2", choices);
        resourceAgent.setParamPossibleChoicesMS("p2", msChoices);

        assertThat(resourceAgent.getComboBoxChoicesMasterSlave("p1")).isSameAs(choices);
        assertThat(resourceAgent.getComboBoxChoicesMasterSlave("p2")).isSameAs(msChoices);
    }

    @Test
    void operationNamesStartWithCrmOperationsAndIncludeAddedOnes() {
        final ResourceAgent resourceAgent = new ResourceAgent("Dummy", "heartbeat", "ocf");

        resourceAgent.addOperationDefault("migrate_to", "timeout", null);
        resourceAgent.addOperationDefault("start", "timeout", new StringValue("20"));

        assertThat(resourceAgent.getOperationNames()).containsExactly("start", "promote", "demote", "stop", "status",
                "monitor", "meta-data", "validate-all", "migrate_to");
        assertThat(resourceAgent.getOperationDefault("start", "timeout")).isEqualTo(new StringValue("20"));
        assertThat(resourceAgent.getOperationDefault("migrate_to", "timeout")).isNull();
    }

    @Test
    void flagsAreStored() {
        final ResourceAgent resourceAgent = new ResourceAgent("Dummy", "heartbeat", "ocf");

        assertThat(resourceAgent.isProbablyMasterSlave()).isFalse();
        assertThat(resourceAgent.isProbablyClone()).isFalse();
        assertThat(resourceAgent.isIgnoreDefaults()).isFalse();
        assertThat(resourceAgent.isMetaDataLoaded()).isFalse();

        resourceAgent.setProbablyMasterSlave(true);
        resourceAgent.setProbablyClone(true);
        resourceAgent.setIgnoreDefaults(true);
        resourceAgent.setMetaDataLoaded(true);
        resourceAgent.setServiceVersion("1.0");
        resourceAgent.setServiceShortDesc("short");
        resourceAgent.setServiceLongDesc("long");

        assertThat(resourceAgent.isProbablyMasterSlave()).isTrue();
        assertThat(resourceAgent.isProbablyClone()).isTrue();
        assertThat(resourceAgent.isIgnoreDefaults()).isTrue();
        assertThat(resourceAgent.isMetaDataLoaded()).isTrue();
        assertThat(resourceAgent.getServiceVersion()).isEqualTo("1.0");
        assertThat(resourceAgent.getServiceShortDesc()).isEqualTo("short");
        assertThat(resourceAgent.getServiceLongDesc()).isEqualTo("long");
    }
}
