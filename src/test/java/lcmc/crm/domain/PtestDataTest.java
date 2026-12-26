package lcmc.crm.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import lcmc.common.domain.util.Tools;
import lcmc.crm.infrastrucure.CRM;

class PtestDataTest {
    private static final String SHADOW_CIB = "<cib epoch=\"1\"/>";
    private static final String TOOL_TIP_START = "<html><b>" + Tools.getString("PtestData.ToolTip") + "</b><br>";

    @Test
    void nullInputHasNoToolTipAndNoShadowCib() {
        final PtestData ptestData = new PtestData(null);

        assertThat(ptestData.getToolTip()).isNull();
        assertThat(ptestData.getShadowCib()).isNull();
    }

    @Test
    void inputWithoutEndDelimiterIsIgnored() {
        final PtestData ptestData = new PtestData("LogActions: Start res_ip (node1)");

        assertThat(ptestData.getToolTip()).isNull();
        assertThat(ptestData.getShadowCib()).isNull();
        assertThat(ptestData.getRunningOnNodes("res_ip")).isNull();
    }

    @Test
    void shadowCibIsTextAfterDelimiter() {
        final PtestData ptestData = new PtestData(ptest(""));

        assertThat(ptestData.getShadowCib()).isEqualTo(SHADOW_CIB);
    }

    @Test
    void startActionAddsRunningNodeAndToolTip() {
        final PtestData ptestData = new PtestData(ptest("crm_simulate: notice: LogActions: Start res_ip\t(node1)"));

        assertThat(ptestData.getRunningOnNodes("res_ip")).containsExactly("node1");
        assertThat(ptestData.getSlaveOnNodes("res_ip")).isNull();
        assertThat(ptestData.getMasterOnNodes("res_ip")).isNull();
        assertThat(ptestData.getToolTip()).isEqualTo(TOOL_TIP_START + "Start res_ip\t(node1)<br></html>");
    }

    @Test
    void leaveActionAddsRunningNodeWithoutToolTip() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Leave res_ip (Started node2)"));

        assertThat(ptestData.getRunningOnNodes("res_ip")).containsExactly("node2");
        assertThat(ptestData.isManaged("res_ip")).isTrue();
        assertThat(ptestData.getToolTip()).isEqualTo(TOOL_TIP_START + Tools.getString("PtestData.NoToolTip") + "</html>");
    }

    @Test
    void leaveUnmanagedMarksResourceAsUnmanaged() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Leave res_ip (Started unmanaged)"));

        assertThat(ptestData.isManaged("res_ip")).isFalse();
        assertThat(ptestData.isManaged("other")).isTrue();
        assertThat(ptestData.getRunningOnNodes("res_ip")).isNull();
    }

    @Test
    void stopActionLeavesNoRunningNodes() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Stop res_ip (node1)"));

        assertThat(ptestData.getRunningOnNodes("res_ip")).isEmpty();
        assertThat(ptestData.getToolTip()).contains("Stop res_ip (node1)<br>");
    }

    @Test
    void moveActionRunsOnTargetNode() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Move res_ip (node1 -> node2)"));

        assertThat(ptestData.getRunningOnNodes("res_ip")).containsExactly("node2");
    }

    @Test
    void unknownActionIsIgnored() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Restart res_ip (node1)"));

        assertThat(ptestData.getRunningOnNodes("res_ip")).isNull();
        assertThat(ptestData.getToolTip()).doesNotContain("Restart");
    }

    @Test
    void startedCloneInstancesAreSlavesOfTheCloneResource() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Start res_drbd:0 (node1)\n"
                                                        + "LogActions: Start res_drbd:1 (node2)"));

        assertThat(ptestData.getRunningOnNodes("res_drbd")).containsExactly("node1", "node2");
        assertThat(ptestData.getSlaveOnNodes("res_drbd")).containsExactly("node1", "node2");
        assertThat(ptestData.getMasterOnNodes("res_drbd")).isEmpty();
    }

    @Test
    void leftCloneInstancesKeepTheirRoles() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Leave res_drbd:0 (Master node1)\n"
                                                        + "LogActions: Leave res_drbd:1 (Slave node2)"));

        assertThat(ptestData.getRunningOnNodes("res_drbd")).containsExactly("node1", "node2");
        assertThat(ptestData.getMasterOnNodes("res_drbd")).containsExactly("node1");
        assertThat(ptestData.getSlaveOnNodes("res_drbd")).containsExactly("node2");
    }

    @Test
    void promoteMovesCloneInstanceFromSlaveToMaster() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Leave res_drbd:0 (Slave node1)\n"
                                                        + "LogActions: Promote res_drbd:0 (Slave -> Master node1)"));

        assertThat(ptestData.getMasterOnNodes("res_drbd")).containsExactly("node1");
        assertThat(ptestData.getSlaveOnNodes("res_drbd")).isEmpty();
        assertThat(ptestData.getRunningOnNodes("res_drbd")).contains("node1");
        assertThat(ptestData.getToolTip()).contains("Promote res_drbd:0 (Slave -> Master node1)<br>");
    }

    @Test
    void demoteMovesCloneInstanceFromMasterToSlave() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Leave res_drbd:0 (Master node1)\n"
                                                        + "LogActions: Demote res_drbd:0 (Master -> Slave node1)"));

        assertThat(ptestData.getMasterOnNodes("res_drbd")).isEmpty();
        assertThat(ptestData.getSlaveOnNodes("res_drbd")).containsExactly("node1");
    }

    @Test
    void stopOfCloneInstanceRemovesItFromAllRoles() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Leave res_drbd:0 (Master node1)\n"
                                                        + "LogActions: Stop res_drbd:0 (node1)"));

        assertThat(ptestData.getMasterOnNodes("res_drbd")).isEmpty();
        assertThat(ptestData.getSlaveOnNodes("res_drbd")).isEmpty();
    }

    @Test
    void pendingStopMeansResourceKeepsRunning() {
        final PtestData ptestData = new PtestData(
                ptest("ERROR: print_elem: [Action 7]: Pending (id: res_ip_stop_0, loc: node1, priority: 0)"));

        assertThat(ptestData.getRunningOnNodes("res_ip")).containsExactly("node1");
        assertThat(ptestData.getToolTip()).isEqualTo(
                TOOL_TIP_START + "[Action 7]: Pending (id: res_ip_stop_0, loc: node1, priority: 0)<br></html>");
    }

    @Test
    void pendingStartMeansResourceIsNotRunning() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Start res_ip (node1)\n"
                                                        + "ERROR: print_elem: [Action 3]: Pending (id: res_ip_start_0, loc: node1, priority: 0)"));

        assertThat(ptestData.getRunningOnNodes("res_ip")).isEmpty();
    }

    @Test
    void pendingPromoteOfCloneKeepsItSlave() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Promote res_drbd:0 (Slave -> Master node1)\n"
                                                        + "ERROR: print_elem: [Action 9]: Pending (id: res_drbd:0_promote_0, loc: node1, x)"));

        assertThat(ptestData.getMasterOnNodes("res_drbd")).isEmpty();
        assertThat(ptestData.getSlaveOnNodes("res_drbd")).containsExactly("node1");
    }

    @Test
    void pendingDemoteOfCloneKeepsItMaster() {
        final PtestData ptestData = new PtestData(ptest("LogActions: Leave res_drbd:0 (Master node1)\n"
                                                        + "LogActions: Demote res_drbd:0 (Master -> Slave node1)\n"
                                                        + "ERROR: print_elem: [Action 9]: Pending (id: res_drbd:0_demote_0, loc: node1, x)"));

        assertThat(ptestData.getMasterOnNodes("res_drbd")).containsExactly("node1");
        assertThat(ptestData.getSlaveOnNodes("res_drbd")).isEmpty();
    }

    @Test
    void monitorAndNotifyLinesAreNotShownInToolTip() {
        final PtestData ptestData = new PtestData(ptest(
                "ERROR: print_elem: [Action 5]: Pending (id: res_ip_monitor_10000, loc: node1, priority: 0)\n"
                + "ERROR: print_elem: [Action 6]: Pending (id: res_ip_post_notify_start_0, loc: node1, priority: 0)"));

        assertThat(ptestData.getToolTip()).isEqualTo(TOOL_TIP_START + Tools.getString("PtestData.NoToolTip") + "</html>");
    }

    private static String ptest(final String actions) {
        return actions + '\n' + CRM.PTEST_END_DELIM + SHADOW_CIB;
    }
}
