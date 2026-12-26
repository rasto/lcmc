package lcmc.cluster.ui.widget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import javax.swing.JCheckBox;

import org.junit.jupiter.api.Test;

import lcmc.cluster.domain.Clusters;
import lcmc.common.domain.AccessMode;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.common.ui.Access;
import lcmc.common.ui.utils.SwingUtils;
import lcmc.common.ui.utils.WidgetListener;

class CheckboxTest {
    private static final Value ON = new StringValue("on");
    private static final Value OFF = new StringValue("off");

    private final WidgetFactory widgetFactory = HeadlessWidgetFactory.create(new SwingUtils(),
            new Access(new Clusters()));

    @Test
    void trueFalseCheckboxShouldBeCheckedForTrue() {
        final Checkbox checkbox = createCheckbox(new StringValue("True"),
                new StringValue("True"), new StringValue("False"));

        assertThat(checkBox(checkbox).isSelected()).isTrue();
        assertThat(checkbox.getStringValue()).isEqualTo("True");
    }

    @Test
    void customItemsShouldBeUsedAsCheckedAndUncheckedValues() {
        final Checkbox checkbox = createCheckbox(OFF, ON, OFF);

        assertThat(checkBox(checkbox).isSelected()).isFalse();
        assertThat(checkbox.getValue()).isEqualTo(OFF);

        checkbox.setValueAndWait(ON);

        assertThat(checkBox(checkbox).isSelected()).isTrue();
        assertThat(checkbox.getStringValue()).isEqualTo("on");
    }

    @Test
    void setValueAndWaitWithNullShouldKeepState() {
        final Checkbox checkbox = createCheckbox(ON, ON, OFF);

        checkbox.setValueAndWait(null);

        assertThat(checkbox.getValue()).isEqualTo(ON);
    }

    @Test
    void checkboxShouldNotBeEditableTextWidget() {
        final Checkbox checkbox = createCheckbox(ON, ON, OFF);

        assertThat(checkbox.isEditable()).isFalse();
        assertThat(checkbox.getDocument()).isNull();
    }

    @Test
    void listenerShouldReceiveValueMatchingNewState() {
        final Checkbox checkbox = createCheckbox(OFF, ON, OFF);
        final WidgetListener widgetListener = mock(WidgetListener.class);
        when(widgetListener.isEnabled()).thenReturn(true);
        checkbox.addListeners(widgetListener);

        checkBox(checkbox).setSelected(true);

        verify(widgetListener, timeout(5000)).check(ON);
    }

    @Test
    void cleanupShouldRemoveItemListeners() {
        final Checkbox checkbox = createCheckbox(OFF, ON, OFF);
        checkbox.addListeners(mock(WidgetListener.class));

        checkbox.cleanup();

        assertThat(checkBox(checkbox).getItemListeners()).isEmpty();
    }

    private Checkbox createCheckbox(final Value selectedValue, final Value... items) {
        return (Checkbox) widgetFactory.createInstance(Widget.Type.CHECKBOX, selectedValue, items, Widget.NO_REGEXP,
                100, Widget.NO_ABBRV, new AccessMode(AccessMode.RO, AccessMode.NORMAL), Widget.NO_BUTTON);
    }

    private static JCheckBox checkBox(final Checkbox checkbox) {
        return (JCheckBox) checkbox.getInternalComponent();
    }
}
