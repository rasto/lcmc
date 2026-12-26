package lcmc.crm.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import lcmc.cluster.infrastructure.ssh.SshOutput;

class CrmXmlFailedCommandsTest {

    @Test
    void failingResourceAgentCommandsLeaveNoAgents() {
        final CrmXml crmXml = new CrmXmlTestFixture().createInitializedCrmXml("2.0.5", null, new SshOutput("ra: x", 1),
                new SshOutput("garbage", 1));

        assertThat(crmXml.getServices("ocf")).isEmpty();
        assertThat(crmXml.isDrbddiskResourceAgentPresent()).isFalse();
        assertThat(crmXml.isLinbitDrbdResourceAgentPresent()).isFalse();
    }

    @Test
    void missingCommandOutputLeavesNoAgents() {
        final CrmXml crmXml = new CrmXmlTestFixture().createInitializedCrmXml("2.0.5", null, new SshOutput(null, 0),
                new SshOutput(null, 0));

        assertThat(crmXml.getServices("ocf")).isEmpty();
        assertThat(crmXml.isDrbddiskResourceAgentPresent()).isFalse();
        assertThat(crmXml.getGroupResourceAgent().isMetaDataLoaded()).isTrue();
    }
}
