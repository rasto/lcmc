package lcmc.cluster.ui.widget;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import lcmc.cluster.domain.Clusters;
import lcmc.common.domain.AccessMode;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Unit;
import lcmc.common.domain.Value;
import lcmc.common.ui.Access;
import lcmc.common.ui.utils.SwingUtils;

class WidgetFactoryTest {
    private static final AccessMode ACCESS_MODE = new AccessMode(AccessMode.RO, AccessMode.NORMAL);

    private final WidgetFactory widgetFactory = HeadlessWidgetFactory.create(new SwingUtils(), new Access(new Clusters()));

    @Test
    void shouldGuessTextfieldWithoutItems() {
        assertThat(create(Widget.GUESS_TYPE, null)).isExactlyInstanceOf(Textfield.class);
        assertThat(create(Widget.GUESS_TYPE, new Value[]{})).isExactlyInstanceOf(Textfield.class);
    }

    @Test
    void shouldGuessCheckboxForTrueFalseItems() {
        final Value[] items = {new StringValue("true"), new StringValue("FALSE")};

        assertThat(create(Widget.GUESS_TYPE, items)).isExactlyInstanceOf(Checkbox.class);
    }

    @Test
    void shouldGuessComboBoxForOtherItems() {
        final Value[] twoItems = {new StringValue("yes"), new StringValue("no")};
        final Value[] reversedBooleans = {new StringValue("False"), new StringValue("True")};
        final Value[] threeItems = {new StringValue("a"), new StringValue("b"), new StringValue("c")};

        assertThat(create(Widget.GUESS_TYPE, twoItems)).isExactlyInstanceOf(ComboBox.class);
        assertThat(create(Widget.GUESS_TYPE, reversedBooleans)).isExactlyInstanceOf(ComboBox.class);
        assertThat(create(Widget.GUESS_TYPE, threeItems)).isExactlyInstanceOf(ComboBox.class);
    }

    @Test
    void shouldGuessTextfieldWithUnitWhenUnitsAreGiven() {
        final Unit[] units = {new Unit("K", "k", "KiB", "KiB")};

        final Widget widget = widgetFactory.createInstance(Widget.GUESS_TYPE, Widget.NO_DEFAULT, Widget.NO_ITEMS, units,
                Widget.NO_REGEXP, 100, Widget.NO_ABBRV, ACCESS_MODE, Widget.NO_BUTTON);

        assertThat(widget).isExactlyInstanceOf(TextfieldWithUnit.class);
    }

    @Test
    void shouldCreateRequestedTypeRegardlessOfItems() {
        final Value[] items = {new StringValue("a"), new StringValue("b")};

        assertThat(create(Widget.Type.LABELFIELD, items)).isExactlyInstanceOf(Label.class);
        assertThat(create(Widget.Type.PASSWDFIELD, items)).isExactlyInstanceOf(Passwdfield.class);
        assertThat(create(Widget.Type.RADIOGROUP, items)).isExactlyInstanceOf(RadioGroup.class);
        assertThat(create(Widget.Type.TEXTFIELD, items)).isExactlyInstanceOf(Textfield.class);
    }

    @Test
    void createdWidgetShouldBeItsOwnComponent() {
        final Widget widget = create(Widget.Type.TEXTFIELD, null);

        assertThat(widget.getComponent()).isSameAs(widget);
    }

    private Widget create(final Widget.Type type, final Value[] items) {
        return widgetFactory.createInstance(type, Widget.NO_DEFAULT, items, Widget.NO_REGEXP, 100, Widget.NO_ABBRV,
                ACCESS_MODE, Widget.NO_BUTTON);
    }
}
