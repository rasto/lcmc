package lcmc.crm.domain;

import static lcmc.crm.domain.CrmXmlTest.readFile;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import lcmc.cluster.infrastructure.ssh.SshOutput;
import lcmc.common.domain.StringValue;

/**
 * CrmXml connected to a heartbeat cluster older than pacemaker, which uses old attribute names and the
 * &lt;attributes&gt; element.
 */
class CrmXmlHeartbeatTest {
    private CrmXml crmXml;

    @BeforeEach
    void setUp() {
        crmXml = new CrmXmlTestFixture().createInitializedCrmXml(null, "2.1.3", new SshOutput(readFile("ra-list.txt"), 0),
                new SshOutput(readFile("ra-meta-data.txt"), 0));
    }

    @Test
    void metaAttributesUseOldNames() {
        final ResourceAgent ipaddr = crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf");

        assertThat(crmXml.isMetaAttr(ipaddr, "target_role")).isTrue();
        assertThat(crmXml.isMetaAttr(ipaddr, "is_managed")).isTrue();
        assertThat(crmXml.isMetaAttr(ipaddr, "target-role")).isFalse();
        assertThat(crmXml.isMetaAttr(ipaddr, "resource-stickiness")).isFalse();
        assertThat(crmXml.getDefaultValue(ipaddr, "is_managed")).isEqualTo("true");
    }

    @Test
    void pacemakerOnlyGlobalParametersAreMissing() {
        assertThat(crmXml.getGlobalParameters()).contains("symmetric-cluster", "stonith-enabled")
                                                .doesNotContain("dc-version", "dc_deadtime", "dc-deadtime");
    }

    @Test
    void thereAreNoResourceDefaults() {
        assertThat(crmXml.getRscDefaultsParameters()).isEmpty();
    }

    @Test
    void cibWithAttributesElementsIsParsed() {
        final CibQuery cibQuery = crmXml.parseCibQuery(readFile("cib-heartbeat.xml"));

        assertThat(cibQuery.getCrmConfig()).containsOnly(Map.entry("symmetric-cluster", "true"));
        assertThat(cibQuery.getDC()).isEqualTo("hb2");
        assertThat(cibQuery.getNodeParameters().get("hb1", "standby")).isEqualTo("off");
        assertThat(cibQuery.getResourceParameters().get("res_IPaddr2_1")).containsOnly(Map.entry("ip", "192.168.0.10"),
                Map.entry("target-role", "stopped"));
        assertThat(cibQuery.getResourceParameters().get("grp_1")).containsOnly(
                Map.entry(CrmXml.GROUP_ORDERED_META_ATTR, "true"));
        assertThat(cibQuery.getRscDefaultsId()).isEqualTo("rsc-options");
        assertThat(cibQuery.getRscDefaultsParams()).containsOnly(Map.entry("target-role", "started"));
        assertThat(cibQuery.getOpDefaultsParams()).containsOnly(
                Map.entry("timeout", new StringValue("2", CrmXml.getUnitMinute())));
        assertThat(cibQuery.getFailCount("hb1", "res_IPaddr2_1")).isEqualTo("1");
    }

    @Test
    void nodeOutsideOfMembershipIsOffline() {
        final CibQuery cibQuery = crmXml.parseCibQuery(readFile("cib-heartbeat.xml"));

        assertThat(cibQuery.getNodeOnline()).containsOnly(Map.entry("hb1", "no"), Map.entry("hb2", "yes"));
    }

    @Test
    void constraintsUseFromAndToAttributes() {
        final CibQuery cibQuery = crmXml.parseCibQuery(readFile("cib-heartbeat.xml"));

        final CrmXml.ColocationData colocation = cibQuery.getColocationId().get("col1");
        assertThat(colocation.getRsc()).isEqualTo("res_IPaddr2_1");
        assertThat(colocation.getWithRsc()).isEqualTo("grp_1");
        assertThat(colocation.getRscRole()).isEqualTo("Started");
        assertThat(colocation.getWithRscRole()).isEqualTo("Master");

        final CrmXml.OrderData order = cibQuery.getOrderId().get("ord1");
        assertThat(order.getRscFirst()).isEqualTo("res_IPaddr2_1");
        assertThat(order.getRscThen()).isEqualTo("grp_1");
        assertThat(order.getFirstAction()).isEqualTo("promote");
        assertThat(order.getThenAction()).isEqualTo("start");
    }
}
