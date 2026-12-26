package lcmc.cluster.ui.widget;

import static org.assertj.core.api.Assertions.assertThat;

import javax.swing.JLabel;
import javax.swing.JPasswordField;

import org.junit.jupiter.api.Test;

import lcmc.cluster.domain.Clusters;
import lcmc.common.domain.AccessMode;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.common.ui.Access;
import lcmc.common.ui.utils.SwingUtils;

class LabelAndPasswdfieldTest {
    private final WidgetFactory widgetFactory = HeadlessWidgetFactory.create(new SwingUtils(),
            new Access(new Clusters()));

    @Test
    void labelShouldShowGuiTextOfValue() {
        final Label label = (Label) create(Widget.Type.LABELFIELD, new StringValue("cfg", "Shown"));

        assertThat(((JLabel) label.getInternalComponent()).getText()).isEqualTo("Shown");
        assertThat(label.getStringValue()).isEqualTo("Shown");
        assertThat(label.isEditable()).isFalse();
        assertThat(label.getDocument()).isNull();
    }

    @Test
    void labelShouldBeEmptyForNothingSelected() {
        final Label label = (Label) create(Widget.Type.LABELFIELD, Widget.NO_DEFAULT);

        assertThat(((JLabel) label.getInternalComponent()).getText()).isEmpty();
    }

    @Test
    void labelSetValueAndWaitShouldChangeText() {
        final Label label = (Label) create(Widget.Type.LABELFIELD, new StringValue("old"));

        label.setValueAndWait(new StringValue("new"));

        assertThat(label.getValue()).isEqualTo(new StringValue("new"));
    }

    @Test
    void passwdfieldShouldUsePasswordFieldForValue() {
        final Passwdfield passwdfield = (Passwdfield) create(Widget.Type.PASSWDFIELD, new StringValue("secret"));

        assertThat(passwdfield.getInternalComponent()).isInstanceOf(JPasswordField.class);
        assertThat(passwdfield.getStringValue()).isEqualTo("secret");
        assertThat(passwdfield.getDocument())
                .isSameAs(((JPasswordField) passwdfield.getInternalComponent()).getDocument());
    }

    @Test
    void passwdfieldSetValueAndWaitShouldChangePassword() {
        final Passwdfield passwdfield = (Passwdfield) create(Widget.Type.PASSWDFIELD, new StringValue("secret"));

        passwdfield.setValueAndWait(new StringValue("other"));

        assertThat(new String(((JPasswordField) passwdfield.getInternalComponent()).getPassword())).isEqualTo("other");
        assertThat(passwdfield.getValue()).isEqualTo(new StringValue("other"));
    }

    @Test
    void emptyPasswdfieldShouldHaveNoValue() {
        final Passwdfield passwdfield = (Passwdfield) create(Widget.Type.PASSWDFIELD, Widget.NO_DEFAULT);

        assertThat(passwdfield.getValue()).isNull();
        assertThat(passwdfield.getStringValue()).isEmpty();
    }

    private Widget create(final Widget.Type type, final Value value) {
        return widgetFactory.createInstance(type, value, Widget.NO_ITEMS, Widget.NO_REGEXP, 100, Widget.NO_ABBRV,
                new AccessMode(AccessMode.RO, AccessMode.NORMAL), Widget.NO_BUTTON);
    }
}
