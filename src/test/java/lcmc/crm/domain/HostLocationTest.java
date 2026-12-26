package lcmc.crm.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HostLocationTest {

    @Test
    void gettersReturnConstructorArguments() {
        final HostLocation hostLocation = new HostLocation("100", "ne", "5", "Master");

        assertThat(hostLocation.getScore()).isEqualTo("100");
        assertThat(hostLocation.getOperation()).isEqualTo("ne");
        assertThat(hostLocation.getValue()).isEqualTo("5");
        assertThat(hostLocation.getRole()).isEqualTo("Master");
    }

    @Test
    void locationsWithSameScoreRoleAndOperatorAreEqual() {
        final HostLocation hostLocation = new HostLocation("INFINITY", "ne", null, "Started");

        assertThat(hostLocation.equals(new HostLocation("INFINITY", "ne", null, "Started"))).isTrue();
    }

    @Test
    void differentScoreIsNotEqual() {
        final HostLocation hostLocation = new HostLocation("100", "eq", null, null);

        assertThat(hostLocation.equals(new HostLocation("200", "eq", null, null))).isFalse();
    }

    @Test
    void nullScoreEqualsEmptyScoreButNotRealScore() {
        final HostLocation hostLocation = new HostLocation(null, "eq", null, null);

        assertThat(hostLocation.equals(new HostLocation("", "eq", null, null))).isTrue();
        assertThat(hostLocation.equals(new HostLocation("10", "eq", null, null))).isFalse();
    }

    @Test
    void nullRoleEqualsEmptyRoleButNotRealRole() {
        final HostLocation hostLocation = new HostLocation("10", "eq", null, null);

        assertThat(hostLocation.equals(new HostLocation("10", "eq", null, ""))).isTrue();
        assertThat(hostLocation.equals(new HostLocation("10", "eq", null, "Master"))).isFalse();
    }

    @Test
    void differentRoleIsNotEqual() {
        final HostLocation hostLocation = new HostLocation("10", "eq", null, "Master");

        assertThat(hostLocation.equals(new HostLocation("10", "eq", null, "Slave"))).isFalse();
    }

    @Test
    void missingOperatorIsTreatedAsEq() {
        final HostLocation withoutOperator = new HostLocation("10", null, null, null);

        assertThat(withoutOperator.equals(new HostLocation("10", "eq", null, null))).isTrue();
        assertThat(withoutOperator.equals(new HostLocation("10", "", null, null))).isTrue();
        assertThat(withoutOperator.equals(new HostLocation("10", "ne", null, null))).isFalse();
    }

    @Test
    void nonEqOperatorMustMatchExactly() {
        final HostLocation hostLocation = new HostLocation("10", "ne", null, null);

        assertThat(hostLocation.equals(new HostLocation("10", "ne", null, null))).isTrue();
        assertThat(hostLocation.equals(new HostLocation("10", "eq", null, null))).isFalse();
        assertThat(hostLocation.equals(new HostLocation("10", null, null, null))).isFalse();
    }

    @Test
    void valueIsIgnoredInComparison() {
        final HostLocation hostLocation = new HostLocation("10", "lte", "1", null);

        assertThat(hostLocation.equals(new HostLocation("10", "lte", "2", null))).isTrue();
    }

    @Test
    void emptyLocationIsConsideredEqualToNull() {
        assertThat(new HostLocation(null, "", null, "").equals(null)).isTrue();
        assertThat(new HostLocation("10", null, null, null).equals(null)).isFalse();
        assertThat(new HostLocation(null, "ne", null, null).equals(null)).isFalse();
        assertThat(new HostLocation(null, null, null, "Master").equals(null)).isFalse();
    }

    @Test
    void identicalLocationsHaveSameHashCode() {
        assertThat(new HostLocation("10", "ne", "x", "Master").hashCode())
                .isEqualTo(new HostLocation("10", "ne", "y", "Master").hashCode());
    }
}
