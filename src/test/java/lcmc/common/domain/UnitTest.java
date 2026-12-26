package lcmc.common.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

final class UnitTest {
    private final Unit seconds = new Unit("s", "S", "second", "seconds");

    @Test
    void unitShouldBePluralByDefault() {
        assertThat(seconds.isPlural()).isTrue();
        assertThat(seconds.toString()).isEqualTo("seconds");
    }

    @Test
    void singularUnitShouldUseSingularName() {
        seconds.setPlural(false);

        assertThat(seconds.isPlural()).isFalse();
        assertThat(seconds.toString()).isEqualTo("second");
    }

    @Test
    void emptyUnitShouldBeShownAsEmptyString() {
        seconds.setEmpty(true);

        assertThat(seconds.isEmpty()).isTrue();
        assertThat(seconds.toString()).isEmpty();
        assertThat(seconds.getShortName()).isEmpty();
        assertThat(seconds.getValueForConfig()).isEqualTo("s");
    }

    @Test
    void unitShouldExposeShortNameForConfigAndNameForGui() {
        assertThat(seconds.getShortName()).isEqualTo("s");
        assertThat(seconds.getValueForConfig()).isEqualTo("s");
        assertThat(seconds.getValueForConfigWithUnit()).isEqualTo("s");
        assertThat(seconds.getValueForGui()).isEqualTo("second");
        assertThat(seconds.getUnit()).isNull();
        assertThat(seconds.isNothingSelected()).isFalse();
        assertThat(seconds.getNothingSelected()).isEqualTo(Value.NOTHING_SELECTED);
    }

    @Test
    void unitWithoutShortNameShouldMeanNothingSelected() {
        assertThat(new Unit(null, null, "none", "none").isNothingSelected()).isTrue();
    }

    @Test
    void unitsShouldBeEqualByName() {
        final Unit sameName = new Unit("sec", "SEC", "second", "secs");

        assertThat(seconds).isEqualTo(sameName);
        assertThat(seconds).hasSameHashCodeAs(sameName);
        assertThat(seconds).isNotEqualTo(new Unit("s", "S", "minute", "minutes"));
        assertThat(seconds).isNotEqualTo(null);
        assertThat(seconds).isNotEqualTo(new StringValue("s"));
        assertThat(new Unit("s", "S", null, null)).isEqualTo(new Unit("x", "X", null, null));
        assertThat(new Unit("s", "S", null, null)).isNotEqualTo(seconds);
    }
}
