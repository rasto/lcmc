package lcmc.cluster.ui.widget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.text.AbstractDocument;
import javax.swing.text.JTextComponent;

import org.junit.jupiter.api.Test;

import lcmc.cluster.domain.Clusters;
import lcmc.common.domain.AccessMode;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.common.ui.Access;
import lcmc.common.ui.utils.SwingUtils;
import lcmc.common.ui.utils.WidgetListener;

class TextfieldTest {
    private static final AccessMode READ_ONLY_MODE = new AccessMode(AccessMode.RO, AccessMode.NORMAL);

    private final SwingUtils swingUtils = new SwingUtils();
    private final Access access = new Access(new Clusters());
    private final WidgetFactory widgetFactory = HeadlessWidgetFactory.create(swingUtils, access);

    @Test
    void shouldShowInitialValue() {
        final Widget textfield = createTextfield(new StringValue("initial"), Widget.NO_REGEXP, Widget.NO_ABBRV,
                READ_ONLY_MODE);

        assertThat(textfield.getStringValue()).isEqualTo("initial");
        assertThat(textfield.getValue()).isEqualTo(new StringValue("initial"));
        assertThat(textfield.isEditable()).isTrue();
        assertThat(textfield.isNew()).isTrue();
    }

    @Test
    void emptyTextShouldHaveNoValue() {
        final Widget textfield = createTextfield(Widget.NO_DEFAULT);

        assertThat(textfield.getValue()).isNull();
        assertThat(textfield.getStringValue()).isEmpty();
    }

    @Test
    void setValueAndWaitShouldReplaceTextAndClearNewFlag() {
        final Widget textfield = createTextfield(new StringValue("old"));

        textfield.setValueAndWait(new StringValue("new"));

        assertThat(textfield.getStringValue()).isEqualTo("new");
        assertThat(textfield.isNew()).isFalse();
    }

    @Test
    void setValueAndWaitWithNullShouldClearText() {
        final Widget textfield = createTextfield(new StringValue("old"));

        textfield.setValueAndWait(null);

        assertThat(textfield.getValue()).isNull();
    }

    @Test
    void setValueShouldUpdateTextInSwingThread() {
        final Widget textfield = createTextfield(new StringValue("old"));

        textfield.setValue(new StringValue("later"));
        swingUtils.waitForSwing();

        assertThat(textfield.getStringValue()).isEqualTo("later");
    }

    @Test
    void abbreviationShouldBeExpandedWhenRegexpIsSet() {
        final Widget textfield = createTextfield(Widget.NO_DEFAULT, "^.*$", Map.of("i", "infinity"), READ_ONLY_MODE);

        textfield.setValueAndWait(new StringValue("i"));

        assertThat(textfield.getStringValue()).isEqualTo("infinity");
    }

    @Test
    void nothingSelectedPlaceholderInRegexpShouldBeReplaced() {
        final Widget textfield = createTextfield(Widget.NO_DEFAULT, "^(@NOTHING_SELECTED@|\\d+)$", Widget.NO_ABBRV,
                READ_ONLY_MODE);

        assertThat(textfield.getRegexp()).isEqualTo("^(" + Widget.NOTHING_SELECTED_DISPLAY + "|\\d+)$");
    }

    @Test
    void setEnabledShouldEnableAndDisableTextComponent() {
        final Textfield textfield = (Textfield) createTextfield(Widget.NO_DEFAULT);

        textfield.setEnabled(false);
        assertThat(textfield.getInternalComponent().isEnabled()).isFalse();

        textfield.setEnabled(true);
        assertThat(textfield.getInternalComponent().isEnabled()).isTrue();
    }

    @Test
    void widgetShouldBeDisabledWhenAccessModeIsNotMet() {
        final Textfield textfield = (Textfield) createTextfield(Widget.NO_DEFAULT, Widget.NO_REGEXP, Widget.NO_ABBRV,
                new AccessMode(AccessMode.ADMIN, AccessMode.ADVANCED));
        assertThat(textfield.getInternalComponent().isEnabled()).isFalse();

        access.setAdvancedMode(true);
        textfield.processAccessMode();

        assertThat(textfield.getInternalComponent().isEnabled()).isTrue();
    }

    @Test
    void enablePredicateShouldBeKeptWhenAccessChanges() {
        final Textfield textfield = (Textfield) createTextfield(Widget.NO_DEFAULT);
        textfield.setEnabled(false);

        textfield.processAccessMode();

        assertThat(textfield.getInternalComponent().isEnabled()).isFalse();
    }

    @Test
    void toolTipShouldExplainMissingAccessAndDisabledReason() {
        final Textfield textfield = (Textfield) createTextfield(Widget.NO_DEFAULT, Widget.NO_REGEXP, Widget.NO_ABBRV,
                new AccessMode(AccessMode.ADMIN, AccessMode.ADVANCED));
        textfield.setDisabledReason("in use");

        textfield.setToolTipText("tip");

        assertThat(textfield.getInternalComponent().getToolTipText())
                .isEqualTo("<html>tip<br>in use<br>editable in \"Advanced "
                           + AccessMode.OP_MODES_MAP.get(AccessMode.ADMIN) + "\" mode in use</html>");
    }

    @Test
    void toolTipShouldBePlainWhenAccessible() {
        final Textfield textfield = (Textfield) createTextfield(Widget.NO_DEFAULT);

        textfield.setToolTipText("tip");

        assertThat(textfield.getInternalComponent().getToolTipText()).isEqualTo("<html>tip</html>");
    }

    @Test
    void labelToolTipShouldContainDisabledTooltipWhenNotAccessible() {
        final Textfield textfield = (Textfield) createTextfield(Widget.NO_DEFAULT, Widget.NO_REGEXP, Widget.NO_ABBRV,
                new AccessMode(AccessMode.ADMIN, AccessMode.ADVANCED));
        final JLabel label = new JLabel("name");
        textfield.setLabel(label, "label tip");

        textfield.processAccessMode();

        assertThat(label.isEnabled()).isFalse();
        assertThat(label.getToolTipText()).contains("label tip").contains("editable in");
    }

    @Test
    void listenerShouldBeNotifiedAboutTypedText() {
        final Widget textfield = createTextfield(Widget.NO_DEFAULT);
        final WidgetListener widgetListener = mock(WidgetListener.class);
        when(widgetListener.isEnabled()).thenReturn(true);
        textfield.addListeners(widgetListener);

        textfield.setValueAndWait(new StringValue("typed"));

        verify(widgetListener, timeout(5000)).checkText("typed");
    }

    @Test
    void setValueNoListenersShouldDisableListenersWhileSetting() {
        final Widget textfield = createTextfield(Widget.NO_DEFAULT);
        final RecordingListener listener = new RecordingListener();
        textfield.addListeners(listener);

        textfield.setValueNoListeners(new StringValue("silent"));

        assertThat(textfield.getStringValue()).isEqualTo("silent");
        assertThat(listener.isEnabled()).isTrue();
        assertThat(listener.enabledStates).containsExactly(false, true);
    }

    @Test
    void cleanupShouldRemoveDocumentListeners() {
        final Widget textfield = createTextfield(Widget.NO_DEFAULT);
        final AbstractDocument document = (AbstractDocument) textfield.getDocument();
        final int listenersBefore = document.getDocumentListeners().length;
        textfield.addListeners(new RecordingListener());
        assertThat(document.getDocumentListeners()).hasSize(listenersBefore + 1);

        textfield.cleanup();

        assertThat(document.getDocumentListeners()).isEmpty();
    }

    @Test
    void selectAllShouldSelectWholeText() {
        final Textfield textfield = (Textfield) createTextfield(new StringValue("select me"));

        textfield.selectAll();

        assertThat(((JTextComponent) textfield.getInternalComponent()).getSelectedText()).isEqualTo("select me");
    }

    @Test
    void wrongValueShouldMarkLabelRedAndBackgroundAsError() {
        final Textfield textfield = (Textfield) createTextfield(Widget.NO_DEFAULT);
        final JLabel label = new JLabel("name");
        textfield.setLabel(label, null);

        textfield.wrongValue();
        swingUtils.waitForSwing();

        assertThat(label.getForeground()).isEqualTo(Color.RED);
        assertThat(textfield.getInternalComponent().getBackground()).isEqualTo(Widget.ERROR_VALUE_BACKGROUND);
    }

    @Test
    void setBackgroundShouldColorLabelByComparingWithSavedAndDefaultValue() {
        final Textfield textfield = (Textfield) createTextfield(new StringValue("value"));
        final JLabel label = new JLabel("name");
        textfield.setLabel(label, null);
        new JPanel().add(textfield);

        textfield.setBackground(new StringValue("default"), new StringValue("saved"), false);
        assertThat(label.getForeground()).isEqualTo(Widget.CHANGED_VALUE_COLOR);

        textfield.setBackground(new StringValue("value"), new StringValue("value"), false);
        assertThat(label.getForeground()).isEqualTo(Widget.DEFAULT_VALUE_COLOR);

        textfield.setBackground(new StringValue("default"), new StringValue("value"), false);
        assertThat(label.getForeground()).isEqualTo(Widget.SAVED_VALUE_COLOR);
        assertThat(textfield.getInternalComponent().getBackground()).isEqualTo(Color.WHITE);
    }

    @Test
    void setBackgroundShouldDoNothingWithoutParent() {
        final Textfield textfield = (Textfield) createTextfield(new StringValue("value"));
        final JLabel label = new JLabel("name");
        final Color labelColor = label.getForeground();
        textfield.setLabel(label, null);

        textfield.setBackground(new StringValue("default"), new StringValue("saved"), false);

        assertThat(label.getForeground()).isEqualTo(labelColor);
    }

    @Test
    void setVisibleShouldHideLabelAndCollapseHeight() {
        final Textfield textfield = (Textfield) createTextfield(Widget.NO_DEFAULT);
        final JLabel label = new JLabel("name");
        textfield.setLabel(label, null);

        textfield.setVisible(false);
        swingUtils.waitForSwing();

        assertThat(textfield.isVisible()).isFalse();
        assertThat(label.isVisible()).isFalse();
        assertThat(textfield.getPreferredSize().height).isZero();

        textfield.setVisible(true);
        swingUtils.waitForSwing();

        assertThat(label.isVisible()).isTrue();
        assertThat(textfield.getPreferredSize().height).isEqualTo(Widget.WIDGET_COMPONENT_HEIGHT);
    }

    @Test
    void setWidthShouldChangeWidgetAndComponentWidth() {
        final Textfield textfield = (Textfield) createTextfield(Widget.NO_DEFAULT);

        textfield.setWidth(250);

        assertThat(textfield.getPreferredSize().width).isEqualTo(250);
        assertThat(textfield.getInternalComponent().getPreferredSize().width).isEqualTo(250);
    }

    private Widget createTextfield(final Value value) {
        return createTextfield(value, Widget.NO_REGEXP, Widget.NO_ABBRV, READ_ONLY_MODE);
    }

    private Widget createTextfield(final Value value, final String regexp, final Map<String, String> abbreviations,
            final AccessMode accessMode) {
        return widgetFactory.createInstance(Widget.Type.TEXTFIELD, value, Widget.NO_ITEMS, regexp, 100, abbreviations,
                accessMode, Widget.NO_BUTTON);
    }

    private static final class RecordingListener extends WidgetListener {
        private final List<Boolean> enabledStates = new ArrayList<>();

        @Override
        public void setEnabled(final boolean enabled) {
            enabledStates.add(enabled);
            super.setEnabled(enabled);
        }

        @Override
        public void check(final Value value) {
        }
    }
}
