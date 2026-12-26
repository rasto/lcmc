package lcmc.cluster.ui.widget;

import static org.assertj.core.api.Assertions.assertThat;

import javax.swing.JComboBox;
import javax.swing.JTextField;

import org.junit.jupiter.api.Test;

import lcmc.cluster.domain.Clusters;
import lcmc.common.domain.AccessMode;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Unit;
import lcmc.common.domain.Value;
import lcmc.common.ui.Access;
import lcmc.common.ui.utils.SwingUtils;

class TextfieldWithUnitTest {
    private final Unit kibibytes = new Unit("K", "k", "KiB", "KiBs");
    private final Unit mebibytes = new Unit("M", "m", "MiB", "MiBs");
    private final SwingUtils swingUtils = new SwingUtils();
    private final WidgetFactory widgetFactory = HeadlessWidgetFactory.create(swingUtils, new Access(new Clusters()));

    @Test
    void shouldShowInitialNumberAndUnit() {
        final TextfieldWithUnit widget = createWidget(new StringValue("10", mebibytes));

        assertThat(textField(widget).getText()).isEqualTo("10");
        assertThat(unitComboBox(widget).getSelectedItem()).isEqualTo(mebibytes);
        assertThat(widget.getValue()).isEqualTo(new StringValue("10", mebibytes));
        assertThat(widget.getStringValue()).isEqualTo("10M");
    }

    @Test
    void setValueAndWaitShouldSetNumberAndUnit() {
        final TextfieldWithUnit widget = createWidget(new StringValue("10", mebibytes));

        widget.setValueAndWait(new StringValue("20", kibibytes));

        assertThat(widget.getStringValue()).isEqualTo("20K");
    }

    @Test
    void singleUnitShouldUseSingularName() {
        final TextfieldWithUnit widget = createWidget(new StringValue("10", mebibytes));
        assertThat(mebibytes).hasToString("MiBs");

        widget.setValueAndWait(new StringValue("1", mebibytes));
        widget.getValue();

        assertThat(mebibytes.isPlural()).isFalse();
        assertThat(mebibytes).hasToString("MiB");
    }

    @Test
    void emptyNumberShouldMarkUnitEmptyAndDisableUnitSelection() {
        final TextfieldWithUnit widget = createWidget(new StringValue("10", mebibytes));

        widget.setValueAndWait(null);
        final Value value = widget.getValue();
        swingUtils.waitForSwing();

        assertThat(value.isNothingSelected()).isTrue();
        assertThat(mebibytes.isEmpty()).isTrue();
        assertThat(unitComboBox(widget).isEnabled()).isFalse();
    }

    @Test
    void enteringNumberAgainShouldEnableUnitSelection() {
        final TextfieldWithUnit widget = createWidget(new StringValue("10", mebibytes));
        widget.setValueAndWait(null);
        widget.getValue();
        swingUtils.waitForSwing();

        widget.setValueAndWait(new StringValue("5", mebibytes));
        final String stringValue = widget.getStringValue();
        swingUtils.waitForSwing();

        assertThat(stringValue).isEqualTo("5M");
        assertThat(mebibytes.isEmpty()).isFalse();
        assertThat(unitComboBox(widget).isEnabled()).isTrue();
    }

    @Test
    void setEnabledShouldEnableAndDisableBothParts() {
        final TextfieldWithUnit widget = createWidget(new StringValue("10", mebibytes));

        widget.setEnabled(false);
        assertThat(textField(widget).isEnabled()).isFalse();
        assertThat(unitComboBox(widget).isEnabled()).isFalse();

        widget.setEnabled(true);
        assertThat(textField(widget).isEnabled()).isTrue();
        assertThat(unitComboBox(widget).isEnabled()).isTrue();
    }

    @Test
    void toolTipShouldBeSetOnBothParts() {
        final TextfieldWithUnit widget = createWidget(new StringValue("10", mebibytes));

        widget.setToolTipText("size");

        assertThat(textField(widget).getToolTipText()).isEqualTo("<html>size</html>");
        assertThat(unitComboBox(widget).getToolTipText()).isEqualTo("<html>size</html>");
    }

    @Test
    void selectAllShouldSelectNumber() {
        final TextfieldWithUnit widget = createWidget(new StringValue("123", mebibytes));

        widget.selectAll();

        assertThat(textField(widget).getSelectedText()).isEqualTo("123");
    }

    private TextfieldWithUnit createWidget(final Value value) {
        return (TextfieldWithUnit) widgetFactory.createInstance(Widget.Type.TEXTFIELDWITHUNIT, value, Widget.NO_ITEMS,
                new Unit[]{kibibytes, mebibytes}, Widget.NO_REGEXP, 150, Widget.NO_ABBRV,
                new AccessMode(AccessMode.RO, AccessMode.NORMAL), Widget.NO_BUTTON);
    }

    private static JTextField textField(final TextfieldWithUnit widget) {
        return (JTextField) widget.getInternalComponent().getComponent(0);
    }

    private static JComboBox<?> unitComboBox(final TextfieldWithUnit widget) {
        return (JComboBox<?>) widget.getInternalComponent().getComponent(1);
    }
}
