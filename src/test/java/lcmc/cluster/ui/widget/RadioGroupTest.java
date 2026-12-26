package lcmc.cluster.ui.widget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Component;

import javax.swing.JLabel;
import javax.swing.JRadioButton;

import org.junit.jupiter.api.Test;

import lcmc.cluster.domain.Clusters;
import lcmc.common.domain.AccessMode;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.common.ui.Access;
import lcmc.common.ui.utils.SwingUtils;
import lcmc.common.ui.utils.WidgetListener;

class RadioGroupTest {
    private static final Value A = new StringValue("a", "Alpha");
    private static final Value B = new StringValue("b", "Beta");
    private static final Value C = new StringValue("c", "Gamma");

    private final SwingUtils swingUtils = new SwingUtils();
    private final WidgetFactory widgetFactory = HeadlessWidgetFactory.create(swingUtils, new Access(new Clusters()));

    @Test
    void shouldCreateButtonForEachItemAndSelectInitialValue() {
        final RadioGroup radioGroup = createRadioGroup(B);

        assertThat(button(radioGroup, 0).getText()).isEqualTo("Alpha");
        assertThat(button(radioGroup, 1).isSelected()).isTrue();
        assertThat(radioGroup.getValue()).isEqualTo(B);
    }

    @Test
    void withoutSelectionValueShouldBeEmpty() {
        final RadioGroup radioGroup = createRadioGroup(Widget.NO_DEFAULT);

        assertThat(radioGroup.getValue()).isNull();
        assertThat(radioGroup.getStringValue()).isEmpty();
    }

    @Test
    void setValueAndWaitShouldSelectMatchingButton() {
        final RadioGroup radioGroup = createRadioGroup(B);

        radioGroup.setValueAndWait(C);

        assertThat(button(radioGroup, 2).isSelected()).isTrue();
        assertThat(button(radioGroup, 1).isSelected()).isFalse();
        assertThat(radioGroup.getValue()).isEqualTo(C);
    }

    @Test
    void clickingButtonShouldChangeValue() {
        final RadioGroup radioGroup = createRadioGroup(B);

        button(radioGroup, 0).doClick();

        assertThat(radioGroup.getValue()).isSameAs(A);
    }

    @Test
    void setEnabledShouldDisableAllButtons() {
        final RadioGroup radioGroup = createRadioGroup(B);

        radioGroup.setEnabled(false);

        for (int i = 0; i < 3; i++) {
            assertThat(button(radioGroup, i).isEnabled()).isFalse();
        }
    }

    @Test
    void setVisibleWithKeyShouldHideOnlyThatButton() {
        final RadioGroup radioGroup = createRadioGroup(B);

        radioGroup.setVisible("b", false);

        assertThat(button(radioGroup, 1).isVisible()).isFalse();
        assertThat(button(radioGroup, 0).isVisible()).isTrue();
    }

    @Test
    void setVisibleShouldHideAllButtonsAndLabel() {
        final RadioGroup radioGroup = createRadioGroup(B);
        final JLabel label = new JLabel("label");
        radioGroup.setLabel(label, null);

        radioGroup.setVisible(false);
        swingUtils.waitForSwing();

        assertThat(label.isVisible()).isFalse();
        for (int i = 0; i < 3; i++) {
            assertThat(button(radioGroup, i).isVisible()).isFalse();
        }
    }

    @Test
    void listenerShouldReceiveSelectedValueWhenGuiTextEqualsConfigValue() {
        final Value plain = new StringValue("plain");
        final RadioGroup radioGroup = (RadioGroup) widgetFactory.createInstance(Widget.Type.RADIOGROUP, Widget.NO_DEFAULT,
                new Value[]{new StringValue("other"), plain}, Widget.NO_REGEXP, 100, Widget.NO_ABBRV,
                new AccessMode(AccessMode.RO, AccessMode.NORMAL), Widget.NO_BUTTON);
        final WidgetListener widgetListener = mock(WidgetListener.class);
        when(widgetListener.isEnabled()).thenReturn(true);
        radioGroup.addListeners(widgetListener);

        button(radioGroup, 1).doClick();

        verify(widgetListener, timeout(5000)).check(plain);
    }

    @Test
    void cleanupShouldRemoveItemListenersFromButtons() {
        final RadioGroup radioGroup = createRadioGroup(B);
        radioGroup.addListeners(mock(WidgetListener.class));

        radioGroup.cleanup();

        for (int i = 0; i < 3; i++) {
            assertThat(button(radioGroup, i).getItemListeners()).isEmpty();
        }
    }

    private RadioGroup createRadioGroup(final Value selectedValue) {
        return (RadioGroup) widgetFactory.createInstance(Widget.Type.RADIOGROUP, selectedValue, new Value[]{A, B, C},
                Widget.NO_REGEXP, 100, Widget.NO_ABBRV, new AccessMode(AccessMode.RO, AccessMode.NORMAL),
                Widget.NO_BUTTON);
    }

    private static JRadioButton button(final RadioGroup radioGroup, final int index) {
        final Component component = radioGroup.getInternalComponent().getComponent(index);
        return (JRadioButton) component;
    }
}
