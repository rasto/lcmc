package lcmc.crm.domain;

import static lcmc.crm.domain.CrmXmlTest.readFile;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import lcmc.cluster.infrastructure.ssh.SshOutput;
import lcmc.common.domain.StringValue;

class CrmXmlCibQueryTest {
    private CrmXml crmXml;
    private CibQuery cibQuery;

    @BeforeEach
    void setUp() {
        crmXml = new CrmXmlTestFixture().createInitializedCrmXml("2.0.5", null, new SshOutput(readFile("ra-list.txt"), 0),
                new SshOutput(readFile("ra-meta-data.txt"), 0));
        cibQuery = crmXml.parseCibQuery(readFile("cib-pacemaker.xml"));
    }

    @Test
    void clusterPropertiesAreParsed() {
        assertThat(cibQuery.getCrmConfig()).containsOnly(Map.entry("stonith-enabled", "false"),
                Map.entry("no-quorum-policy", "ignore"));
    }

    @Test
    void designatedCoordinatorIsNodeWithDcUuid() {
        assertThat(cibQuery.getDC()).isEqualTo("Node1");
    }

    @Test
    void nodeAttributesAreStoredUnderLowerCaseNodeName() {
        assertThat(cibQuery.getNodeParameters().get("node1", "standby")).isEqualTo("on");
    }

    @Test
    void nodeStatusIsDerivedFromNodeState() {
        assertThat(cibQuery.getNodeOnline()).containsOnly(Map.entry("node1", "yes"), Map.entry("node2", "no"),
                Map.entry("node3", "no"));
        assertThat(cibQuery.getNodePending()).containsExactly("node2");
        assertThat(cibQuery.getFencedNodes()).containsExactly("node2");
    }

    @Test
    void primitivesAreMappedToResourceAgents() {
        assertThat(cibQuery.getResourceType().get("res_IPaddr2_1")).isSameAs(
                crmXml.getResourceAgent("IPaddr2", "heartbeat", "ocf"));
        assertThat(cibQuery.getResourceType().get("stonith_ipmi")).isSameAs(
                crmXml.getResourceAgent("external/ipmi", "heartbeat", "stonith"));
        assertThat(cibQuery.getResourceType().get("res_apache").getResourceClass()).isEqualTo("lsb");
        assertThat(cibQuery.getResourceType()).doesNotContainKey("res_templated");
    }

    @Test
    void instanceAndMetaAttributesAreParsed() {
        assertThat(cibQuery.getResourceParameters().get("res_IPaddr2_1")).containsOnly(Map.entry("ip", "10.0.0.1"),
                Map.entry("target-role", "started"));
        assertThat(cibQuery.getResourceParametersNvpairsIds().get("res_IPaddr2_1")).containsOnly(
                Map.entry("ip", "res_IPaddr2_1-ip"), Map.entry("target-role", "res_IPaddr2_1-target-role"));
        assertThat(cibQuery.getResourceInstanceAttrId()).containsEntry("res_IPaddr2_1", "res_IPaddr2_1-instance_attributes");
        assertThat(cibQuery.getMetaAttrsId()).containsEntry("res_IPaddr2_1", "res_IPaddr2_1-meta_attributes");
    }

    @Test
    void stonithPriorityIsRenamedToAvoidClashWithMetaAttribute() {
        assertThat(cibQuery.getResourceParameters().get("stonith_ipmi")).containsOnly(
                Map.entry(CrmXml.STONITH_PRIORITY_INSTANCE_ATTR, "5"));
    }

    @Test
    void operationsAreParsedWithUnits() {
        assertThat(cibQuery.getOperations().get("res_IPaddr2_1", "start", "timeout")).isEqualTo(
                new StringValue("20", CrmXml.getUnitSecond()));
        assertThat(cibQuery.getOperations().get("res_IPaddr2_1", "start", "interval")).isEqualTo(
                new StringValue("0", CrmXml.getUnitSecond()));
        assertThat(cibQuery.getOperations().get("res_IPaddr2_1", "start", "start-delay")).isNull();
        assertThat(cibQuery.getOperations().get("res_IPaddr2_1", "monitor", "start-delay")).isEqualTo(
                new StringValue("1", CrmXml.getUnitMinute()));
        assertThat(cibQuery.getOperations().get("res_IPaddr2_1", "monitor", CrmXml.PARAM_OCF_CHECK_LEVEL)).isEqualTo(
                new StringValue("10"));
        assertThat(cibQuery.getOperationsId()).containsEntry("res_IPaddr2_1", "res_IPaddr2_1-operations");
        assertThat(cibQuery.getResOpIds().get("res_IPaddr2_1")).containsOnly(Map.entry("start", "res_IPaddr2_1-start"),
                Map.entry("monitor", "res_IPaddr2_1-monitor"));
    }

    @Test
    void idRefsAreResolvedToReferencedResource() {
        assertThat(cibQuery.getOperationsRefs()).containsOnly(Map.entry("res_IPaddr2_2", "res_IPaddr2_1"));
        assertThat(cibQuery.getMetaAttrsRefs()).containsOnly(Map.entry("res_IPaddr2_2", "res_IPaddr2_1"));
        assertThat(cibQuery.getOperationsId()).doesNotContainKey("res_IPaddr2_2");
        assertThat(cibQuery.getResourceParameters().get("res_IPaddr2_2")).isEmpty();
    }

    @Test
    void groupsAndClonesListTheirResources() {
        final Map<String, List<String>> groups = cibQuery.getGroupsToResources();

        assertThat(groups.keySet()).containsExactly("none", "grp_web", "cl_ping", "ms_drbd", "cl_grp", "grp_inner",
                "cl_empty");
        assertThat(groups.get("none")).containsExactly("res_IPaddr2_1", "res_IPaddr2_2", "stonith_ipmi", "res_orphan");
        assertThat(groups.get("grp_web")).containsExactly("res_Filesystem_1", "res_apache");
        assertThat(groups.get("cl_grp")).containsExactly("grp_inner");
        assertThat(groups.get("grp_inner")).containsExactly("res_Dummy_1");
        assertThat(groups.get("cl_empty")).isEmpty();
        assertThat(cibQuery.getCloneToResource()).containsOnly(Map.entry("cl_ping", "res_ping"),
                Map.entry("ms_drbd", "res_drbd"), Map.entry("cl_grp", "grp_inner"));
        assertThat(cibQuery.getMasterList()).containsExactly("ms_drbd");
    }

    @Test
    void groupMetaAttributesRenameOrderedAndLowerCaseTargetRole() {
        assertThat(cibQuery.getResourceParameters().get("grp_web")).containsOnly(
                Map.entry(CrmXml.GROUP_ORDERED_META_ATTR, "false"), Map.entry("target-role", "stopped"));
        assertThat(cibQuery.getMetaAttrsId()).containsEntry("grp_web", "grp_web-meta_attributes");
    }

    @Test
    void cloneMetaAttributesAreParsed() {
        assertThat(cibQuery.getResourceParameters().get("cl_ping")).containsOnly(Map.entry("clone-max", "2"));
    }

    @Test
    void colocationIsParsed() {
        final CrmXml.ColocationData colocation = cibQuery.getColocationId().get("col1");

        assertThat(colocation.getRsc()).isEqualTo("res_IPaddr2_1");
        assertThat(colocation.getWithRsc()).isEqualTo("grp_web");
        assertThat(colocation.getRscRole()).isEqualTo("Started");
        assertThat(colocation.getWithRscRole()).isEqualTo("Master");
        assertThat(colocation.getScore()).isEqualTo("INFINITY");
        assertThat(cibQuery.getColocationRsc().get("res_IPaddr2_1")).containsExactly(colocation);
    }

    @Test
    void orderIsParsed() {
        final CrmXml.OrderData order = cibQuery.getOrderId().get("ord1");

        assertThat(order.getRscFirst()).isEqualTo("res_IPaddr2_1");
        assertThat(order.getRscThen()).isEqualTo("grp_web");
        assertThat(order.getScore()).isEqualTo("INFINITY");
        assertThat(order.getSymmetrical()).isEqualTo("false");
        assertThat(order.getFirstAction()).isEqualTo("promote");
        assertThat(order.getThenAction()).isEqualTo("start");
        assertThat(cibQuery.getOrderRsc().get("res_IPaddr2_1")).containsExactly(order);
    }

    @Test
    void beforeOrderSwapsResourcesAndActions() {
        final CrmXml.OrderData order = cibQuery.getOrderId().get("ord_before");

        assertThat(order.getRscFirst()).isEqualTo("res_b");
        assertThat(order.getRscThen()).isEqualTo("res_a");
        assertThat(order.getFirstAction()).isEqualTo("start");
        assertThat(order.getThenAction()).isEqualTo("stop");
    }

    @Test
    void orderResourceSetsAreParsed() {
        final List<CrmXml.RscSet> rscSets = cibQuery.getOrderIdRscSets().get("ord_set");

        assertThat(rscSets).extracting(CrmXml.RscSet::getId).containsExactly("s1", "s2", "s3");
        assertThat(rscSets.get(0).getRscIds()).containsExactly("res_a", "res_b");
        assertThat(rscSets.get(0).isSequential()).isFalse();
        assertThat(rscSets.get(1).isRequireAll()).isFalse();
        assertThat(rscSets.get(1).getOrderAction()).isEqualTo("promote");
        assertThat(rscSets.get(2).isSequential()).isTrue();
        assertThat(cibQuery.getOrderId().get("ord_set").getRscFirst()).isNull();
    }

    @Test
    void colocationResourceSetIsParsed() {
        final List<CrmXml.RscSet> rscSets = cibQuery.getColocationIdRscSets().get("col_set");

        assertThat(rscSets).hasSize(1);
        assertThat(rscSets.get(0).getColocationRole()).isEqualTo("Master");
        assertThat(rscSets.get(0).getRscIds()).containsExactly("res_e");
    }

    @Test
    void resourceSetConnectionsLinkConsecutiveSets() {
        final List<RscSetConnectionData> connections = cibQuery.getRscSetConnections();

        assertThat(connections).hasSize(3);
        assertThat(connections.get(0).getRscSet1().getId()).isEqualTo("s2");
        assertThat(connections.get(0).getRscSet2().getId()).isEqualTo("s3");
        assertThat(connections.get(0).getConnectionPos()).isEqualTo(1);
        assertThat(connections.get(1).getRscSet1().getId()).isEqualTo("s1");
        assertThat(connections.get(1).getRscSet2().getId()).isEqualTo("s2");
        assertThat(connections.get(1).getConnectionPos()).isZero();
        assertThat(connections.get(1).isColocation()).isFalse();
        assertThat(connections.get(1).getConstraintId()).isEqualTo("ord_set");
        assertThat(connections.get(2).getRscSet1().getId()).isEqualTo("cs1");
        assertThat(connections.get(2).getRscSet2()).isNull();
        assertThat(connections.get(2).isColocation()).isTrue();
        assertThat(connections.get(2).getConstraintId()).isEqualTo("col_set");
    }

    @Test
    void nodeLocationsAreParsed() {
        final Map<String, HostLocation> locations = cibQuery.getLocations().get("res_IPaddr2_1");

        assertThat(locations.get("node1").getScore()).isEqualTo("100");
        assertThat(locations.get("node1").getOperation()).isEqualTo("eq");
        assertThat(locations.get("node2").getScore()).isEqualTo("-INFINITY");
        assertThat(locations.get("node2").getOperation()).isEqualTo("ne");
        assertThat(cibQuery.getLocationsId().get("res_IPaddr2_1")).containsExactly("loc1", "loc2");
        assertThat(cibQuery.getResHostToLocId().get("res_IPaddr2_1", "node1")).isEqualTo("loc1");
        assertThat(cibQuery.getResHostToLocId().get("res_IPaddr2_1", "node2")).isEqualTo("loc2");
    }

    @Test
    void pingLocationIsParsed() {
        final HostLocation pingLocation = cibQuery.getPingLocations().get("grp_web");

        assertThat(pingLocation.getScore()).isEqualTo("-INFINITY");
        assertThat(pingLocation.getOperation()).isEqualTo("not_defined");
        assertThat(pingLocation.getValue()).isNull();
        assertThat(cibQuery.getResPingToLocId()).containsOnly(Map.entry("grp_web", "loc_ping"));
    }

    @Test
    void ruleWithUnsupportedBooleanOperatorIsSkipped() {
        assertThat(cibQuery.getLocationsId().get("res_Dummy_1")).containsExactly("loc_or");
        assertThat(cibQuery.getLocations().get("res_Dummy_1")).isEmpty();
        assertThat(cibQuery.getPingLocations()).doesNotContainKey("res_Dummy_1");
    }

    @Test
    void resourceAndOperationDefaultsAreParsed() {
        assertThat(cibQuery.getRscDefaultsId()).isEqualTo("rsc-options");
        assertThat(cibQuery.getRscDefaultsParams()).containsOnly(Map.entry("resource-stickiness", "100"),
                Map.entry("target-role", "started"));
        assertThat(cibQuery.getOpDefaultsParams()).containsOnly(
                Map.entry("timeout", new StringValue("30", CrmXml.getUnitSecond())));
    }

    @Test
    void failCountsAreParsedFromTransientAttributes() {
        assertThat(cibQuery.getFailCount("node1", "res_IPaddr2_1")).isEqualTo("2");
        assertThat(cibQuery.getFailCount("node1", "res_ping:1")).isEqualTo("INFINITY");
        assertThat(cibQuery.getFailCount("node1", "res_ping")).isEqualTo("INFINITY");
        assertThat(cibQuery.getResourceFailedCloneIds().get("node1", "res_ping")).containsExactly("1", "0");
    }

    @Test
    void pingCountIsParsedFromTransientAttributes() {
        assertThat(cibQuery.getPingCount("node2")).isEqualTo("1000");
    }

    @Test
    void lrmResourcesAreTrackedAndUnknownOnesAreOrphaned() {
        assertThat(cibQuery.getInLRM().get("node1")).containsExactlyInAnyOrder("res_IPaddr2_1", "res_ping", "res_orphan");
        assertThat(cibQuery.getOrphaned()).containsExactly("res_orphan");
        assertThat(cibQuery.getResourceType().get("res_orphan")).isSameAs(
                crmXml.getResourceAgent("Dummy", "heartbeat", "ocf"));
        assertThat(cibQuery.getResourceParameters().get("res_orphan")).isEmpty();
    }

    @Test
    void invalidXmlGivesEmptyCibQuery() {
        final CibQuery emptyQuery = crmXml.parseCibQuery("this is not xml");

        assertThat(emptyQuery.getCrmConfig()).isEmpty();
        assertThat(emptyQuery.getDC()).isNull();
        assertThat(emptyQuery.getGroupsToResources()).isEmpty();
    }

    @Test
    void missingSectionsStopParsingEarly() {
        assertThat(crmXml.parseCibQuery("<other/>").getResourceType()).isNull();
        assertThat(crmXml.parseCibQuery("<pcmk/>").getResourceType()).isNull();
        assertThat(crmXml.parseCibQuery("<pcmk><cib/></pcmk>").getResourceType()).isNull();
        assertThat(crmXml.parseCibQuery("<pcmk><cib><configuration/></cib></pcmk>").getResourceType()).isNull();
    }

    @Test
    void cibWithoutResourcesKeepsClusterProperties() {
        final CibQuery query = crmXml.parseCibQuery("<pcmk><cib><configuration><crm_config><cluster_property_set id=\"c\">"
                                                    + "<nvpair id=\"n\" name=\"maintenance-mode\" value=\"true\"/>"
                                                    + "</cluster_property_set></crm_config></configuration></cib></pcmk>");

        assertThat(query.getCrmConfig()).containsOnly(Map.entry("maintenance-mode", "true"));
        assertThat(query.getResourceType()).isNull();
    }

    @Test
    void cibWithoutClusterPropertySetHasEmptyConfig() {
        final CibQuery query = crmXml.parseCibQuery(
                "<pcmk><cib><configuration><crm_config/><resources/></configuration></cib></pcmk>");

        assertThat(query.getCrmConfig()).isEmpty();
        assertThat(query.getGroupsToResources()).containsOnlyKeys("none");
        assertThat(query.getDC()).isNull();
    }

    @Test
    void resourceStatusIsParsed() {
        final Map<String, CrmXml.ResourceStatus> statuses = crmXml.parseResStatus(readFile("res-status.xml"));

        final CrmXml.ResourceStatus ip = statuses.get("res_ip");
        assertThat(ip.isManagedByCrm()).isTrue();
        assertThat(ip.getRunningOnNodes()).containsExactly("node1");
        assertThat(ip.getMasterOnNodes()).isNull();
        assertThat(ip.getSlaveOnNodes()).isNull();
        assertThat(ip.getAllocationScores()).containsExactly(Map.entry("node1", "100"), Map.entry("node2", "-INFINITY"));

        final CrmXml.ResourceStatus drbd = statuses.get("ms_drbd");
        assertThat(drbd.isManagedByCrm()).isFalse();
        assertThat(drbd.getRunningOnNodes()).containsExactly("node1", "node2");
        assertThat(drbd.getMasterOnNodes()).containsExactly("node1", "node3");
        assertThat(drbd.getSlaveOnNodes()).containsExactly("node2", "node4");
        assertThat(drbd.getAllocationScores()).isEmpty();

        assertThat(statuses.get("res_stopped").getRunningOnNodes()).isNull();
    }

    @Test
    void invalidResourceStatusGivesNull() {
        assertThat(crmXml.parseResStatus("garbage")).isNull();
        assertThat(crmXml.parseResStatus("<other/>")).isNull();
        assertThat(crmXml.parseResStatus("<resource_status/>")).isEmpty();
    }
}
