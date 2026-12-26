package lcmc.crm.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.commons.collections15.map.MultiKeyMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.google.common.collect.HashBasedTable;
import com.google.common.collect.Table;

import lcmc.cluster.infrastructure.ssh.SshOutput;
import lcmc.common.domain.Application;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.common.ui.Access;
import lcmc.crm.infrastrucure.CRM;
import lcmc.host.domain.Host;
import lcmc.host.domain.parser.HostParser;

@ExtendWith(MockitoExtension.class)
class ClusterStatusTest {
    private static final Application.RunMode LIVE = Application.RunMode.LIVE;
    private static final Application.RunMode TEST = Application.RunMode.TEST;
    private static final String CIB_XML = "<pcmk>\n<cib/>\n</pcmk>";
    private static final String RES_STATUS_XML = "<resource_status>\n</resource_status>";
    private static final String SHADOW_CIB = "<cib shadow=\"true\"/>";

    @Mock
    private Access access;
    @Mock
    private Host host;
    @Mock
    private HostParser hostParser;
    @Mock
    private CrmXml crmXml;

    private ClusterStatus clusterStatus;

    @BeforeEach
    void setUp() {
        clusterStatus = new ClusterStatus(access);
        lenient().when(host.getHostParser()).thenReturn(hostParser);
        lenient().when(host.getName()).thenReturn("node1");
    }

    @Test
    void initParsesClusterMetaDataWhenCommandSucceeds() {
        given(host.captureCommandProgressIndicator(anyString(), any())).willReturn(new SshOutput("<metadata/>", 0));

        clusterStatus.init(host, crmXml);

        verify(crmXml).parseClusterMetaData("<metadata/>");
    }

    @Test
    void initSkipsClusterMetaDataWhenCommandFails() {
        given(host.captureCommandProgressIndicator(anyString(), any())).willReturn(new SshOutput("<metadata/>", 1));

        clusterStatus.init(host, crmXml);

        verify(crmXml, never()).parseClusterMetaData(anyString());
    }

    @Test
    void initSkipsClusterMetaDataWhenThereIsNoOutput() {
        given(host.captureCommandProgressIndicator(anyString(), any())).willReturn(new SshOutput(null, 0));

        clusterStatus.init(host, crmXml);

        verify(crmXml, never()).parseClusterMetaData(any());
    }

    @Test
    void cibadminBlockIsParsedIntoCibQuery() {
        initClusterStatus();
        final CibQuery cibQuery = new CibQuery();
        cibQuery.setCrmConfig(Map.of("stonith-enabled", "false"));
        given(crmXml.parseCibQuery(CIB_XML)).willReturn(cibQuery);

        final boolean updated = clusterStatus.parseStatus(cibadminStatus());

        assertThat(updated).isTrue();
        assertThat(clusterStatus.getGlobalParam("stonith-enabled")).isEqualTo("false");
        assertThat(clusterStatus.getCibXml()).isEqualTo(CIB_XML);
    }

    @Test
    void unchangedCibIsNotParsedAgain() {
        initClusterStatus();
        given(crmXml.parseCibQuery(CIB_XML)).willReturn(new CibQuery());
        clusterStatus.parseStatus(cibadminStatus());

        final boolean updated = clusterStatus.parseStatus(cibadminStatus());

        assertThat(updated).isFalse();
        verify(crmXml, times(1)).parseCibQuery(CIB_XML);
    }

    @Test
    void unchangedCibIsParsedAgainWhenAdvancedModeChanges() {
        initClusterStatus();
        given(crmXml.parseCibQuery(CIB_XML)).willReturn(new CibQuery());
        clusterStatus.parseStatus(cibadminStatus());
        given(access.isAdvancedMode()).willReturn(true);

        final boolean updated = clusterStatus.parseStatus(cibadminStatus());

        assertThat(updated).isTrue();
        verify(crmXml, times(2)).parseCibQuery(CIB_XML);
    }

    @Test
    void failedCommandIsNotParsed() {
        initClusterStatus();

        final boolean updated = clusterStatus.parseStatus("---start---\ncibadmin\nfail\n<pcmk/>\n>>>cibadmin\n---done---");

        assertThat(updated).isFalse();
        assertThat(clusterStatus.getCibXml()).isNull();
        verify(crmXml, never()).parseCibQuery(anyString());
    }

    @Test
    void linesAfterDoneAreIgnored() {
        initClusterStatus();

        final boolean updated = clusterStatus.parseStatus("---done---\ncibadmin\nok\n<pcmk/>\n>>>cibadmin");

        assertThat(updated).isFalse();
        verify(crmXml, never()).parseCibQuery(anyString());
    }

    @Test
    void resStatusBlockIsParsedIntoResourceStates() {
        initClusterStatus();
        final Map<String, CrmXml.ResourceStatus> resStates = new HashMap<>();
        resStates.put("res_ip", new CrmXml.ResourceStatus(List.of("node1"), List.of("node2"), List.of("node3"),
                Map.of("node1", "100"), false));
        given(crmXml.parseResStatus(RES_STATUS_XML)).willReturn(resStates);

        final boolean updated = clusterStatus.parseStatus(
                "---start---\nres_status\nok\n<resource_status>\n</resource_status>\n>>>res_status\n---done---");

        assertThat(updated).isTrue();
        assertThat(clusterStatus.isManaged("res_ip", LIVE)).isFalse();
        assertThat(clusterStatus.getRunningOnNodes("res_ip", LIVE)).containsExactly("node1");
        assertThat(clusterStatus.getMasterOnNodes("res_ip", LIVE)).containsExactly("node2");
        assertThat(clusterStatus.getSlaveOnNodes("res_ip", LIVE)).containsExactly("node3");
        assertThat(clusterStatus.getAllocationScores("res_ip", LIVE)).containsEntry("node1", "100");
        assertThat(clusterStatus.isManaged("unknown", LIVE)).isTrue();
        assertThat(clusterStatus.getRunningOnNodes("unknown", LIVE)).isNull();
        assertThat(clusterStatus.getSlaveOnNodes("unknown", LIVE)).isNull();
        assertThat(clusterStatus.getMasterOnNodes("unknown", LIVE)).isNull();
        assertThat(clusterStatus.getAllocationScores("unknown", LIVE)).isEmpty();
    }

    @Test
    void unchangedResStatusIsNotParsedAgain() {
        initClusterStatus();
        given(crmXml.parseResStatus(RES_STATUS_XML)).willReturn(new HashMap<>());
        final String status = "res_status\nok\n<resource_status>\n</resource_status>\n>>>res_status";
        clusterStatus.parseStatus(status);

        final boolean updated = clusterStatus.parseStatus(status);

        assertThat(updated).isFalse();
        verify(crmXml, times(1)).parseResStatus(RES_STATUS_XML);
    }

    @Test
    void resourceStateDefaultsBeforeFirstStatus() {
        assertThat(clusterStatus.isManaged("res_ip", LIVE)).isTrue();
        assertThat(clusterStatus.getRunningOnNodes("res_ip", LIVE)).isNull();
        assertThat(clusterStatus.getSlaveOnNodes("res_ip", LIVE)).isNull();
        assertThat(clusterStatus.getMasterOnNodes("res_ip", LIVE)).isNull();
        assertThat(clusterStatus.getAllocationScores("res_ip", LIVE)).isEmpty();
    }

    @Test
    void cibQueriesAreDelegatedToParsedCib() {
        initClusterStatus();
        given(crmXml.parseCibQuery(CIB_XML)).willReturn(createCibQuery());
        clusterStatus.parseStatus(cibadminStatus());

        assertThat(clusterStatus.getDC()).isEqualTo("node1");
        assertThat(clusterStatus.getParameter("res_ip", "ip", LIVE)).isEqualTo("10.0.0.1");
        assertThat(clusterStatus.getParameter("missing", "ip", LIVE)).isNull();
        assertThat(clusterStatus.getParamValuePairs("res_ip")).containsEntry("ip", "10.0.0.1");
        assertThat(clusterStatus.getParametersNvpairsIds("res_ip")).containsEntry("ip", "res_ip-ip");
        assertThat(clusterStatus.getResourceInstanceAttrId("res_ip")).isEqualTo("res_ip-ia");
        assertThat(clusterStatus.getResourceType("res_ip").getServiceName()).isEqualTo("IPaddr2");
        assertThat(clusterStatus.getAllGroupsAndClones()).containsExactlyInAnyOrder("none", "grp_1");
        assertThat(clusterStatus.getGroupResources("grp_1", LIVE)).contains(List.of("res_ip"));
        assertThat(clusterStatus.getGroupResources("grp_2", LIVE)).isEmpty();
        assertThat(clusterStatus.isClone("cl_1")).isTrue();
        assertThat(clusterStatus.isClone("grp_1")).isFalse();
        assertThat(clusterStatus.isMaster("ms_1")).isTrue();
        assertThat(clusterStatus.isMaster("cl_1")).isFalse();
        assertThat(clusterStatus.isOrphaned("res_old")).isTrue();
        assertThat(clusterStatus.isOrphaned("res_ip")).isFalse();
        assertThat(clusterStatus.isInLRMOnHost("NODE1", "res_ip", LIVE)).isTrue();
        assertThat(clusterStatus.isInLRMOnHost("node2", "res_ip", LIVE)).isFalse();
        assertThat(clusterStatus.getMetaAttrsId("res_ip")).isEqualTo("res_ip-meta");
        assertThat(clusterStatus.getMetaAttrsRef("res_ip2")).isEqualTo("res_ip");
        assertThat(clusterStatus.getOperationsRef("res_ip2")).isEqualTo("res_ip");
        assertThat(clusterStatus.getOperationsId("res_ip")).isEqualTo("res_ip-ops");
        assertThat(clusterStatus.getOperation("res_ip", "monitor", "interval")).isEqualTo(new StringValue("10"));
        assertThat(clusterStatus.getOpId("res_ip", "monitor")).isEqualTo("res_ip-monitor");
        assertThat(clusterStatus.getOpId("missing", "monitor")).isNull();
        assertThat(clusterStatus.getRscDefaultsValuePairs()).containsEntry("resource-stickiness", "100");
        assertThat(clusterStatus.getOpDefaultsValuePairs()).containsEntry("timeout", new StringValue("20"));
        assertThat(clusterStatus.getRscDefaultsParameter("resource-stickiness", LIVE)).isEqualTo("100");
        assertThat(clusterStatus.getRscDefaultsId(LIVE)).isEqualTo("rsc-options");
    }

    @Test
    void nodeQueriesUseLowerCaseNodeNames() {
        initClusterStatus();
        given(crmXml.parseCibQuery(CIB_XML)).willReturn(createCibQuery());
        clusterStatus.parseStatus(cibadminStatus());

        assertThat(clusterStatus.isOnlineNode("Node1")).isEqualTo("yes");
        assertThat(clusterStatus.isOnlineNode("node3")).isNull();
        assertThat(clusterStatus.isPendingNode("NODE2")).isTrue();
        assertThat(clusterStatus.isPendingNode("node1")).isFalse();
        assertThat(clusterStatus.isFencedNode("Node2")).isTrue();
        assertThat(clusterStatus.getFailCount("NODE1", "res_ip", LIVE)).isEqualTo("3");
        assertThat(clusterStatus.getPingCount("Node1", LIVE)).isEqualTo("2000");
        assertThat(clusterStatus.getFailedClones("node1", "cl_1", LIVE)).containsExactly("0", "1");
        assertThat(clusterStatus.getNodeParameter("NODE1", "standby", LIVE)).isEqualTo("on");
    }

    @Test
    void onlineNodeAndDcCanBeOverridden() {
        clusterStatus.setOnlineNode("NODE5", "no");
        clusterStatus.setDC("node5");

        assertThat(clusterStatus.isOnlineNode("node5")).isEqualTo("no");
        assertThat(clusterStatus.getDC()).isEqualTo("node5");
    }

    @Test
    void nodeParameterIsNullBeforeAnyCibWasParsed() {
        assertThat(clusterStatus.getNodeParameter("node1", "standby", LIVE)).isNull();
    }

    @Test
    void constraintQueriesAreDelegatedToParsedCib() {
        initClusterStatus();
        final CibQuery cibQuery = createCibQuery();
        given(crmXml.parseCibQuery(CIB_XML)).willReturn(cibQuery);
        clusterStatus.parseStatus(cibadminStatus());

        assertThat(clusterStatus.getColocationData("col1").getWithRsc()).isEqualTo("res_b");
        assertThat(clusterStatus.getColocationDatas("res_a")).extracting(CrmXml.ColocationData::getId).containsExactly("col1");
        assertThat(clusterStatus.getColocationRscMap()).containsOnlyKeys("res_a");
        assertThat(clusterStatus.getOrderData("ord1").getRscThen()).isEqualTo("res_b");
        assertThat(clusterStatus.getOrderDatas("res_a")).extracting(CrmXml.OrderData::getId).containsExactly("ord1");
        assertThat(clusterStatus.getOrderRscMap()).containsOnlyKeys("res_a");
        assertThat(clusterStatus.getRscSetConnections()).isSameAs(cibQuery.getRscSetConnections());
        assertThat(clusterStatus.getRscSetsOrd("ord_set")).extracting(CrmXml.RscSet::getId).containsExactly("set1");
        assertThat(clusterStatus.getRscSetsCol("col_set")).extracting(CrmXml.RscSet::getId).containsExactly("set2");
        assertThat(clusterStatus.getLocationIds("res_ip", LIVE)).containsExactly("loc1");
        assertThat(clusterStatus.getLocationIds("other", LIVE)).isEmpty();
        assertThat(clusterStatus.getScore("res_ip", "NODE1", LIVE).getScore()).isEqualTo("INFINITY");
        assertThat(clusterStatus.getScore("res_ip", "node2", LIVE)).isNull();
        assertThat(clusterStatus.getScore("other", "node1", LIVE)).isNull();
        assertThat(clusterStatus.getLocationId("res_ip", "Node1", LIVE)).isEqualTo("loc1");
        assertThat(clusterStatus.getPingScore("res_ip", LIVE).getValue()).isEqualTo("defined");
        assertThat(clusterStatus.getPingLocationId("res_ip", LIVE)).isEqualTo("loc-ping");
    }

    @Test
    void testModeUsesShadowCibAndPtestResults() {
        initClusterStatus();
        given(crmXml.parseCibQuery(CIB_XML)).willReturn(createCibQuery());
        given(crmXml.parseCibQuery("<pcmk>" + SHADOW_CIB + "</pcmk>")).willReturn(createShadowCibQuery());
        clusterStatus.parseStatus(cibadminStatus());

        clusterStatus.setPtestResult(new PtestData("LogActions: Start res_ip (node2)\n"
                                                   + "LogActions: Start res_ip (node1)\n"
                                                   + "LogActions: Leave res_x (Started unmanaged)\n"
                                                   + "LogActions: Leave res_drbd:0 (Master node2)\n"
                                                   + "LogActions: Leave res_drbd:1 (Slave node1)\n"
                                                   + CRM.PTEST_END_DELIM + SHADOW_CIB));

        assertThat(clusterStatus.getRunningOnNodes("res_ip", TEST)).containsExactly("node1", "node2");
        assertThat(clusterStatus.getMasterOnNodes("res_drbd", TEST)).containsExactly("node2");
        assertThat(clusterStatus.getSlaveOnNodes("res_drbd", TEST)).containsExactly("node1");
        assertThat(clusterStatus.isManaged("res_x", TEST)).isFalse();
        assertThat(clusterStatus.isManaged("res_x", LIVE)).isTrue();
        assertThat(clusterStatus.getParameter("res_ip", "ip", TEST)).isEqualTo("10.0.0.99");
        assertThat(clusterStatus.getParameter("res_ip", "ip", LIVE)).isEqualTo("10.0.0.1");
        assertThat(clusterStatus.getRscDefaultsParameter("resource-stickiness", TEST)).isEqualTo("0");
        assertThat(clusterStatus.getRscDefaultsId(TEST)).isEqualTo("shadow-rsc-options");
        assertThat(clusterStatus.getGroupResources("grp_1", TEST)).contains(List.of("res_ip", "res_fs"));
        assertThat(clusterStatus.getLocationIds("res_ip", TEST)).containsExactly("shadow-loc");
        assertThat(clusterStatus.getScore("res_ip", "node1", TEST).getScore()).isEqualTo("-INFINITY");
        assertThat(clusterStatus.getPingScore("res_ip", TEST)).isNull();
        assertThat(clusterStatus.getLocationId("res_ip", "node1", TEST)).isEqualTo("shadow-loc");
        assertThat(clusterStatus.getPingLocationId("res_ip", TEST)).isNull();
        assertThat(clusterStatus.getPingCount("node1", TEST)).isEqualTo("0");
        assertThat(clusterStatus.getNodeParameter("node1", "standby", TEST)).isEqualTo("off");
    }

    @Test
    void testModeFallsBackToLiveResourceStatusWhenPtestHasNoInformation() {
        initClusterStatus();
        final Map<String, CrmXml.ResourceStatus> resStates = new HashMap<>();
        resStates.put("res_fs", new CrmXml.ResourceStatus(List.of("node3"), null, null, Map.of(), true));
        given(crmXml.parseResStatus(RES_STATUS_XML)).willReturn(resStates);
        given(crmXml.parseCibQuery("<pcmk>" + SHADOW_CIB + "</pcmk>")).willReturn(createShadowCibQuery());
        clusterStatus.parseStatus("res_status\nok\n<resource_status>\n</resource_status>\n>>>res_status");

        clusterStatus.setPtestResult(new PtestData("LogActions: Start res_ip (node1)\n" + CRM.PTEST_END_DELIM + SHADOW_CIB));

        assertThat(clusterStatus.getRunningOnNodes("res_fs", TEST)).containsExactly("node3");
    }

    @Test
    void resettingPtestResultReturnsTestModeToLiveCib() {
        initClusterStatus();
        given(crmXml.parseCibQuery(CIB_XML)).willReturn(createCibQuery());
        given(crmXml.parseCibQuery("<pcmk>" + SHADOW_CIB + "</pcmk>")).willReturn(createShadowCibQuery());
        clusterStatus.parseStatus(cibadminStatus());
        clusterStatus.setPtestResult(new PtestData(CRM.PTEST_END_DELIM + SHADOW_CIB));

        clusterStatus.setPtestResult(null);

        assertThat(clusterStatus.getParameter("res_ip", "ip", TEST)).isEqualTo("10.0.0.1");
        assertThat(clusterStatus.getRunningOnNodes("res_ip", TEST)).isNull();
    }

    private void initClusterStatus() {
        given(host.captureCommandProgressIndicator(anyString(), any())).willReturn(new SshOutput(null, 1));
        clusterStatus.init(host, crmXml);
    }

    private static String cibadminStatus() {
        return "---start---\ninit\nevt:cib_changed\ncibadmin\nok\n<pcmk>\n<cib/>\n</pcmk>\n>>>cibadmin\n---done---";
    }

    private static CibQuery createCibQuery() {
        final CibQuery cibQuery = new CibQuery();
        cibQuery.setDC("node1");
        cibQuery.setResourceParameters(Map.of("res_ip", Map.of("ip", "10.0.0.1")));
        cibQuery.setResourceParametersNvpairsIds(Map.of("res_ip", Map.of("ip", "res_ip-ip")));
        cibQuery.setResourceInstanceAttrId(Map.of("res_ip", "res_ip-ia"));
        cibQuery.setResourceType(Map.of("res_ip", new ResourceAgent("IPaddr2", "heartbeat", "ocf")));
        cibQuery.setGroupsToResources(Map.of("none", List.of("res_old"), "grp_1", List.of("res_ip")));
        cibQuery.setCloneToResource(Map.of("cl_1", "res_ping", "ms_1", "res_drbd"));
        cibQuery.setMasterList(List.of("ms_1"));
        cibQuery.setOrphaned(Set.of("res_old"));
        cibQuery.setInLRM(Map.of("node1", Set.of("res_ip")));
        cibQuery.setMetaAttrsId(Map.of("res_ip", "res_ip-meta"));
        cibQuery.setMetaAttrsRefs(Map.of("res_ip2", "res_ip"));
        cibQuery.setOperationsRefs(Map.of("res_ip2", "res_ip"));
        cibQuery.setOperationsId(Map.of("res_ip", "res_ip-ops"));
        final MultiKeyMap<String, Value> operations = new MultiKeyMap<>();
        operations.put("res_ip", "monitor", "interval", new StringValue("10"));
        cibQuery.setOperations(operations);
        cibQuery.setResOpIds(Map.of("res_ip", Map.of("monitor", "res_ip-monitor")));
        cibQuery.setRscDefaultsId("rsc-options");
        cibQuery.setRscDefaultsParams(Map.of("resource-stickiness", "100"));
        cibQuery.setOpDefaultsParams(Map.of("timeout", new StringValue("20")));

        cibQuery.setNodeOnline(new HashMap<>(Map.of("node1", "yes", "node2", "no")));
        cibQuery.setNodePending(Set.of("node2"));
        cibQuery.setFencedNodes(Set.of("node2"));
        final Table<String, String, String> failCounts = HashBasedTable.create();
        failCounts.put("node1", "res_ip", "3");
        cibQuery.setNodeFailedCount(failCounts);
        cibQuery.setNodePingCount(Map.of("node1", "2000"));
        final Table<String, String, Set<String>> failedClones = HashBasedTable.create();
        failedClones.put("node1", "cl_1", new LinkedHashSet<>(Arrays.asList("0", "1")));
        cibQuery.setResourceFailedCloneIds(failedClones);
        final Table<String, String, String> nodeParameters = HashBasedTable.create();
        nodeParameters.put("node1", "standby", "on");
        cibQuery.setNodeParameters(nodeParameters);

        final CrmXml.ColocationData colocation = new CrmXml.ColocationData("col1", "res_a", "res_b", null, null, "INFINITY");
        cibQuery.setColocationId(Map.of("col1", colocation));
        cibQuery.setColocationRsc(Map.of("res_a", List.of(colocation)));
        final CrmXml.OrderData order = new CrmXml.OrderData("ord1", "res_a", "res_b", "INFINITY", null, null, null);
        cibQuery.setOrderId(Map.of("ord1", order));
        cibQuery.setOrderRsc(Map.of("res_a", List.of(order)));
        cibQuery.setOrderIdRscSets(Map.of("ord_set", List.of(rscSet("set1"))));
        cibQuery.setColocationIdRscSets(Map.of("col_set", List.of(rscSet("set2"))));
        cibQuery.setRscSetConnections(new ArrayList<>(List.of(new RscSetConnectionData(rscSet("set1"), null, "ord_set", 0,
                false))));
        cibQuery.setLocationsId(Map.of("res_ip", List.of("loc1")));
        cibQuery.setLocations(Map.of("res_ip", Map.of("node1", new HostLocation("INFINITY", "eq", null, null))));
        final Table<String, String, String> resHostToLocId = HashBasedTable.create();
        resHostToLocId.put("res_ip", "node1", "loc1");
        cibQuery.setResHostToLocId(resHostToLocId);
        cibQuery.setPingLocations(Map.of("res_ip", new HostLocation("INFINITY", "eq", "defined", null)));
        cibQuery.setResPingToLocId(Map.of("res_ip", "loc-ping"));
        return cibQuery;
    }

    private static CibQuery createShadowCibQuery() {
        final CibQuery cibQuery = new CibQuery();
        cibQuery.setResourceParameters(Map.of("res_ip", Map.of("ip", "10.0.0.99")));
        cibQuery.setRscDefaultsId("shadow-rsc-options");
        cibQuery.setRscDefaultsParams(Map.of("resource-stickiness", "0"));
        cibQuery.setGroupsToResources(Map.of("grp_1", List.of("res_ip", "res_fs")));
        cibQuery.setLocationsId(Map.of("res_ip", List.of("shadow-loc")));
        cibQuery.setLocations(Map.of("res_ip", Map.of("node1", new HostLocation("-INFINITY", "eq", null, null))));
        final Table<String, String, String> resHostToLocId = HashBasedTable.create();
        resHostToLocId.put("res_ip", "node1", "shadow-loc");
        cibQuery.setResHostToLocId(resHostToLocId);
        cibQuery.setNodePingCount(Map.of("node1", "0"));
        final Table<String, String, String> nodeParameters = HashBasedTable.create();
        nodeParameters.put("node1", "standby", "off");
        cibQuery.setNodeParameters(nodeParameters);
        return cibQuery;
    }

    private static CrmXml.RscSet rscSet(final String id) {
        return new CrmXml.RscSet(id, new ArrayList<>(List.of("res_a")), null, null, null, null);
    }
}
