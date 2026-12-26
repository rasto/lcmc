package lcmc.common.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

final class ResourceValueTest {
    private final ResourceValue resourceValue = new ResourceValue("res0");

    @Test
    void nameShouldBeUsedAsStringRepresentation() {
        assertThat(resourceValue.getName()).isEqualTo("res0");
        assertThat(resourceValue.toString()).isEqualTo("res0");

        resourceValue.setName("res1");

        assertThat(resourceValue.toString()).isEqualTo("res1");
        assertThat(new ResourceValue().getName()).isNull();
    }

    @Test
    void valuesShouldBeStoredPerParameter() {
        resourceValue.setValue("size", new StringValue("10"));
        resourceValue.setDefaultValue("size", new StringValue("5"));
        resourceValue.setPreferredValue("size", new StringValue("7"));

        assertThat(resourceValue.getValue("size")).isEqualTo(new StringValue("10"));
        assertThat(resourceValue.getDefaultValue("size")).isEqualTo(new StringValue("5"));
        assertThat(resourceValue.getPreferredValue("size")).isEqualTo(new StringValue("7"));
        assertThat(resourceValue.getValue("other")).isNull();
        assertThat(resourceValue.getDefaultValue("other")).isNull();
        assertThat(resourceValue.getPreferredValue("other")).isNull();
    }

    @Test
    void possibleChoicesShouldBeEmptyWhenNotSet() {
        assertThat(resourceValue.getPossibleChoices("protocol")).isEmpty();
    }

    @Test
    void possibleChoicesShouldBeReplacedAndReturnedAsCopy() {
        resourceValue.setPossibleChoices("protocol", new Value[]{new StringValue("A")});
        final Value[] choices = new Value[]{new StringValue("B"), new StringValue("C")};
        resourceValue.setPossibleChoices("protocol", choices);

        final Value[] returned = resourceValue.getPossibleChoices("protocol");
        returned[0] = new StringValue("Z");

        assertThat(returned).isNotSameAs(choices);
        assertThat(resourceValue.getPossibleChoices("protocol")).containsExactly(new StringValue("B"), new StringValue("C"));
    }

    @Test
    void resourceShouldNotBeNewByDefault() {
        assertThat(resourceValue.isNew()).isFalse();

        resourceValue.setNew(true);

        assertThat(resourceValue.isNew()).isTrue();
    }
}
