package lcmc.cluster.ui.widget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import lcmc.cluster.domain.Clusters;
import lcmc.common.domain.AccessMode;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.common.ui.Access;
import lcmc.common.ui.utils.SwingUtils;
import lcmc.common.ui.utils.WidgetListener;

class ComboBoxTest {
    private static final Value A = new StringValue("a");
    private static final Value B = new StringValue("b");
    private static final Value C = new StringValue("c");

    private final SwingUtils swingUtils = new SwingUtils();
    private final WidgetFactory widgetFactory = HeadlessWidgetFactory.create(swingUtils, new Access(new Clusters()));

    @Test
    void shouldSelectInitialValueFromItems() {
        final ComboBox comboBox = createComboBox(B, A, B, C);

        assertThat(comboBox.getValue()).isEqualTo(B);
        assertThat(comboBox.getStringValue()).isEqualTo("b");
        assertThat(items(comboBox)).containsExactly(A, B, C);
        assertThat(comboBox.isEditable()).isFalse();
    }

    @Test
    void initialValueMissingInItemsShouldBeAppendedAndSelected() {
        final Value other = new StringValue("other");

        final ComboBox comboBox = createComboBox(other, A, B, C);

        assertThat(items(comboBox)).containsExactly(A, B, C, other);
        assertThat(comboBox.getValue()).isEqualTo(other);
    }

    @Test
    void noDefaultShouldSelectNothingSelectedEntry() {
        final ComboBox comboBox = createComboBox(Widget.NO_DEFAULT, A, B, C);

        assertThat(items(comboBox)).hasSize(4);
        assertThat(comboBox.getValue()).isNull();
        assertThat(comboBox.getStringValue()).isEmpty();
    }

    @Test
    void reloadComboBoxShouldReplaceItemsWithoutDuplicatesAndSelectValue() {
        final ComboBox comboBox = createComboBox(A, A, B);
        final Value x = new StringValue("x");
        final Value y = new StringValue("y");

        comboBox.reloadComboBox(C, new Value[]{x, y, x});
        swingUtils.waitForSwing();

        assertThat(items(comboBox)).containsExactly(x, y, C);
        assertThat(comboBox.getValue()).isEqualTo(C);
    }

    @Test
    void reloadComboBoxShouldOnlyChangeSelectionWhenItemsAreSame() {
        final ComboBox comboBox = createComboBox(A, A, B, C);

        comboBox.reloadComboBox(C, new Value[]{A, B, C});
        swingUtils.waitForSwing();

        assertThat(items(comboBox)).containsExactly(A, B, C);
        assertThat(comboBox.getValue()).isEqualTo(C);
    }

    @Test
    void setValueAndWaitShouldSelectExistingItem() {
        final ComboBox comboBox = createComboBox(A, A, B, C);

        comboBox.setValueAndWait(C);

        assertThat(comboBox.getValue()).isEqualTo(C);
        assertThat(comboBox.isEditable()).isFalse();
    }

    @Test
    void setValueAndWaitWithUnknownValueShouldMakeComboEditableWithThatText() {
        final ComboBox comboBox = createComboBox(A, A, B, C);

        swingUtils.invokeAndWait(() -> comboBox.setValueAndWait(new StringValue("typed")));

        assertThat(comboBox.isEditable()).isTrue();
        assertThat(comboBox.getValue()).isEqualTo(new StringValue("typed"));
        assertThat(comboBox.getStringValue()).isEqualTo("typed");
    }

    @Test
    void editableComboShouldReturnSelectedItemWhenTextMatchesIt() {
        final ComboBox comboBox = createComboBox(B, A, B, C);

        swingUtils.invokeAndWait(() -> comboBox.setAlwaysEditable(true));

        assertThat(comboBox.isEditable()).isTrue();
        assertThat(comboBox.getValue()).isSameAs(B);
    }

    @Test
    void setSelectedIndexShouldSelectItemAtIndex() {
        final ComboBox comboBox = createComboBox(A, A, B, C);

        comboBox.setSelectedIndex(2);

        assertThat(comboBox.getValue()).isEqualTo(C);
    }

    @Test
    void clearShouldRemoveAllItems() {
        final ComboBox comboBox = createComboBox(A, A, B, C);

        comboBox.clear();
        swingUtils.waitForSwing();

        assertThat(items(comboBox)).isEmpty();
        assertThat(comboBox.getValue()).isNull();
    }

    @Test
    void selectSubnetShouldSelectTrailingZeroOctets() {
        final ComboBox comboBox = createComboBox(A, A, B, C);
        comboBox.setText("192.168.0.0");

        comboBox.selectSubnet();
        swingUtils.waitForSwing();

        assertThat(comboBox.getTextComponent().getSelectedText()).isEqualTo("0.0");
    }

    @Test
    void selectAllShouldSelectEditorText() {
        final ComboBox comboBox = createComboBox(A, A, B, C);
        comboBox.setText("abc");

        comboBox.selectAll();

        assertThat(comboBox.getTextComponent().getSelectedText()).isEqualTo("abc");
    }

    @Test
    void listenerShouldBeNotifiedAboutSelectedItem() {
        final ComboBox comboBox = createComboBox(A, A, B, C);
        final WidgetListener widgetListener = mock(WidgetListener.class);
        when(widgetListener.isEnabled()).thenReturn(true);
        comboBox.addListeners(widgetListener);

        comboBox.setSelectedIndex(1);

        verify(widgetListener, timeout(5000).atLeastOnce()).check(B);
    }

    @Test
    void getDocumentShouldBeEditorDocument() {
        final ComboBox comboBox = createComboBox(A, A, B);

        assertThat(comboBox.getDocument()).isSameAs(comboBox.getTextComponent().getDocument());
    }

    private ComboBox createComboBox(final Value selectedValue, final Value... items) {
        return (ComboBox) widgetFactory.createInstance(Widget.Type.COMBOBOX, selectedValue, items, Widget.NO_REGEXP,
                100, Widget.NO_ABBRV, new AccessMode(AccessMode.RO, AccessMode.NORMAL), Widget.NO_BUTTON);
    }

    private static List<Value> items(final ComboBox comboBox) {
        final MComboBox<Value> cb = comboBox.getInternalComponent();
        final List<Value> items = new ArrayList<>();
        for (int i = 0; i < cb.getItemCount(); i++) {
            items.add(cb.getItemAt(i));
        }
        return items;
    }
}
