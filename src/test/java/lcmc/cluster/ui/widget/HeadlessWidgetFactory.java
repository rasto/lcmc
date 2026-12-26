package lcmc.cluster.ui.widget;

import lcmc.common.ui.Access;
import lcmc.common.ui.utils.SwingUtils;

/** Builds a WidgetFactory without the Spring context, which needs a display. */
final class HeadlessWidgetFactory {
    private HeadlessWidgetFactory() {
    }

    static WidgetFactory create(final SwingUtils swingUtils, final Access access) {
        return new WidgetFactory(() -> new Label(swingUtils, access),
                                 () -> new ComboBox(swingUtils, access),
                                 () -> new Passwdfield(swingUtils, access),
                                 () -> new Textfield(swingUtils, access),
                                 () -> new TextfieldWithUnit(swingUtils, access),
                                 () -> new RadioGroup(swingUtils, access),
                                 () -> new Checkbox(swingUtils, access));
    }
}
