package lcmc.cluster.ui.widget;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class CheckTest {
    @Test
    void emptyCheckShouldBeCorrectAndUnchanged() {
        final Check check = newCheck();

        assertThat(check.isCorrect()).isTrue();
        assertThat(check.isChanged()).isFalse();
        assertThat(check.getToolTip()).isEmpty();
    }

    @Test
    void incorrectFieldShouldMakeCheckIncorrect() {
        final Check check = newCheck();

        check.addIncorrect("port");

        assertThat(check.isCorrect()).isFalse();
        assertThat(check.getToolTip()).isEqualTo("<table><tr><td>incorrect:</td><td>port</td></tr></table>");
    }

    @Test
    void changedFieldShouldMakeCheckChanged() {
        final Check check = newCheck();

        check.addChanged("name");
        check.addChanged("ip");

        assertThat(check.isChanged()).isTrue();
        assertThat(check.isCorrect()).isTrue();
        assertThat(check.getToolTip())
                .isEqualTo("<table><tr><td valign='top'>change:</td><td>name<br>ip</td></tr></table>");
    }

    @Test
    void toolTipShouldBeRecomputedAfterAddingFields() {
        final Check check = newCheck();
        check.addChanged("name");
        final String firstToolTip = check.getToolTip();

        check.addIncorrect("port");

        assertThat(check.getToolTip()).isNotEqualTo(firstToolTip)
                                      .isEqualTo("<table><tr><td>incorrect:</td><td>port</td></tr>"
                                                 + "<tr><td valign='top'>change:</td><td>name</td></tr></table>");
    }

    @Test
    void addCheckShouldMergeFieldsOfSubCheck() {
        final Check check = newCheck();
        check.addChanged("a");
        final Check subCheck = newCheck();
        subCheck.addChanged("b");
        subCheck.addIncorrect("c");

        check.addCheck(subCheck);

        assertThat(check.isCorrect()).isFalse();
        assertThat(check.getToolTip()).contains("a<br>b").contains("<td>c</td>");
    }

    @Test
    void nullFieldListsShouldBeCorrectAndUnchanged() {
        final Check check = new Check(null, null);

        assertThat(check.isCorrect()).isTrue();
        assertThat(check.isChanged()).isFalse();
    }

    private static Check newCheck() {
        return new Check(new ArrayList<>(), new ArrayList<>(List.of()));
    }
}
