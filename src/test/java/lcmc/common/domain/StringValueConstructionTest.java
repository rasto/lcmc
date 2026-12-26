package lcmc.common.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

final class StringValueConstructionTest {
    private final Unit megabytes = new Unit("M", "m", "MiByte", "MiBytes");

    @Test
    void emptyStringShouldMeanNothingSelected() {
        final StringValue value = new StringValue("");

        assertThat(value.isNothingSelected()).isTrue();
        assertThat(value.getValueForConfig()).isNull();
        assertThat(value.getValueForGui()).isEqualTo(Value.NOTHING_SELECTED);
        assertThat(value.toString()).isEqualTo(Value.NOTHING_SELECTED);
        assertThat(value.getNothingSelected()).isEqualTo(Value.NOTHING_SELECTED);
    }

    @Test
    void defaultConstructorShouldMeanNothingSelected() {
        final StringValue value = new StringValue();

        assertThat(value.isNothingSelected()).isTrue();
        assertThat(value.getValueForGui()).isEqualTo(Value.NOTHING_SELECTED);
        assertThat(value).isEqualTo(new StringValue(""));
    }

    @Test
    void singleStringShouldBeUsedForConfigAndGui() {
        final StringValue value = new StringValue("ext4");

        assertThat(value.isNothingSelected()).isFalse();
        assertThat(value.getValueForConfig()).isEqualTo("ext4");
        assertThat(value.getValueForGui()).isEqualTo("ext4");
        assertThat(value.toString()).isEqualTo("ext4");
        assertThat(value.getUnit()).isNull();
        assertThat(value.getValueForConfigWithUnit()).isEqualTo("ext4");
    }

    @Test
    void guiValueShouldBeSeparateFromConfigValue() {
        final StringValue value = new StringValue("ocf::heartbeat:IPaddr2", "IPaddr2");

        assertThat(value.getValueForConfig()).isEqualTo("ocf::heartbeat:IPaddr2");
        assertThat(value.getValueForGui()).isEqualTo("IPaddr2");
        assertThat(value.toString()).isEqualTo("IPaddr2");
    }

    @Test
    void guiValueShouldBeKeptEvenIfNothingIsSelected() {
        final StringValue value = new StringValue("", "-- none --");

        assertThat(value.isNothingSelected()).isTrue();
        assertThat(value.getValueForGui()).isEqualTo("-- none --");
    }

    @Test
    void unitShouldBeAppendedToConfigValue() {
        final StringValue value = new StringValue("10", megabytes);

        assertThat(value.getValueForConfig()).isEqualTo("10");
        assertThat(value.getValueForGui()).isEqualTo("10");
        assertThat(value.getUnit()).isSameAs(megabytes);
        assertThat(value.getValueForConfigWithUnit()).isEqualTo("10M");
    }

    @Test
    void emptyUnitShouldNotBeAppended() {
        final Unit emptyUnit = new Unit("", "", "", "");
        emptyUnit.setEmpty(true);

        assertThat(new StringValue("10", emptyUnit).getValueForConfigWithUnit()).isEqualTo("10");
    }

    @Test
    void valuesShouldBeEqualOnlyWithSameConfigValueAndUnit() {
        final StringValue value = new StringValue("10", "ten", megabytes);

        assertThat(value).isEqualTo(new StringValue("10", "different gui", megabytes));
        assertThat(value).hasSameHashCodeAs(new StringValue("10", "different gui", megabytes));
        assertThat(value).isNotEqualTo(new StringValue("10", "ten", null));
        assertThat(value).isNotEqualTo(new StringValue("11", "ten", megabytes));
        assertThat(value).isNotEqualTo(new StringValue("10", new Unit("G", "g", "GiByte", "GiBytes")));
        assertThat(value).isNotEqualTo(null);
        assertThat(value).isNotEqualTo("10");
    }

    @Test
    void nothingSelectedValuesShouldBeEqual() {
        assertThat(new StringValue(null)).isEqualTo(new StringValue(""));
        assertThat(new StringValue(null)).hasSameHashCodeAs(new StringValue(""));
        assertThat(new StringValue(null)).isNotEqualTo(new StringValue("a"));
    }

    @Test
    void valuesShouldBeCreatedFromStrings() {
        final Value[] values = StringValue.getValues(new String[]{"a", "", "c"});

        assertThat(values).containsExactly(new StringValue("a"), new StringValue(), new StringValue("c"));
    }

    @Test
    void valuesFromNullShouldBeNull() {
        assertThat(StringValue.getValues(null)).isNull();
    }

    @Test
    void configValueOfNullValueShouldBeNull() {
        assertThat(StringValue.getValueForConfig(null)).isNull();
        assertThat(StringValue.getValueForConfig(new StringValue("drbd"))).isEqualTo("drbd");
    }
}
