package lcmc.drbd.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
class DRBDtestDataTest {
    @Mock
    private Host host1;
    @Mock
    private Host host2;

    @Test
    void nullOutputShouldHaveNoToolTip() {
        final DRBDtestData drbdTestData = new DRBDtestData(null);

        assertThat(drbdTestData.getToolTip()).isNull();
    }

    @Test
    void actionsShouldBeParsedPerHost() {
        given(host1.getName()).willReturn("host1");
        given(host2.getName()).willReturn("host2");
        final Map<Host, String> testOutput = new LinkedHashMap<>();
        testOutput.put(host1, "drbdsetup 0 disk /dev/sda1 /dev/sda1 internal --set-defaults --create-device\n"
                              + "drbdsetup 0 net 10.0.0.1:7788 10.0.0.2:7788 C\n"
                              + "drbdsetup r0 disconnect");
        testOutput.put(host2, "drbdsetup 1 detach");

        final DRBDtestData drbdTestData = new DRBDtestData(testOutput);

        assertThat(drbdTestData.isAttached(host1, "/dev/drbd0")).isTrue();
        assertThat(drbdTestData.isConnected(host1, "/dev/drbd0")).isTrue();
        assertThat(drbdTestData.isDisconnected(host1, "r0")).isTrue();
        assertThat(drbdTestData.isDiskless(host1, "/dev/drbd0")).isFalse();
        assertThat(drbdTestData.isDiskless(host2, "/dev/drbd1")).isTrue();
        assertThat(drbdTestData.isAttached(host2, "/dev/drbd1")).isFalse();
        assertThat(drbdTestData.isConnected(host2, "/dev/drbd1")).isFalse();
        assertThat(drbdTestData.isDisconnected(host2, "r0")).isFalse();
    }

    @Test
    void toolTipShouldListCommandsWithoutSetDefaults() {
        given(host1.getName()).willReturn("host1");
        final Map<Host, String> testOutput = new LinkedHashMap<>();
        testOutput.put(host1, "drbdsetup 0 disk /dev/sda1 --set-defaults --create-device\ndrbdsetup 0 net a b C");

        final DRBDtestData drbdTestData = new DRBDtestData(testOutput);

        assertThat(drbdTestData.getToolTip()).isEqualTo(
                "<html><b>Look what happens when you apply it:</b><br><b>host1</b><br>"
                + "drbdsetup 0 disk /dev/sda1 <br>drbdsetup 0 net a b C<br></html>");
    }

    @Test
    void toolTipWithoutOutputShouldSayNoActions() {
        given(host1.getName()).willReturn("host1");
        final Map<Host, String> testOutput = new LinkedHashMap<>();
        testOutput.put(host1, null);

        final DRBDtestData drbdTestData = new DRBDtestData(testOutput);

        assertThat(drbdTestData.getToolTip()).isEqualTo(
                "<html><b>Look what happens when you apply it:</b><br><b>host1</b><br>no actions</html>");
    }
}
