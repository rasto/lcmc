package lcmc.crm.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

class RscSetConnectionDataTest {

    @Test
    void rscIdsAreReturnedAsCopy() {
        final CrmXml.RscSet rscSet = rscSet("set1", "a", "b");

        rscSet.getRscIds().add("c");

        assertThat(rscSet.getRscIds()).containsExactly("a", "b");
    }

    @Test
    void addedRscIdIsVisible() {
        final CrmXml.RscSet rscSet = rscSet("set1");
        assertThat(rscSet.isRscIdsEmpty()).isTrue();

        rscSet.addRscId("a");

        assertThat(rscSet.isRscIdsEmpty()).isFalse();
        assertThat(rscSet.getRscIds()).containsExactly("a");
    }

    @Test
    void subsetRequiresNonEmptySetContainedInOther() {
        final CrmXml.RscSet small = rscSet("s", "a");
        final CrmXml.RscSet big = rscSet("b", "a", "b");

        assertThat(small.isSubsetOf(big)).isTrue();
        assertThat(big.isSubsetOf(small)).isFalse();
        assertThat(small.isSubsetOf(null)).isFalse();
        assertThat(rscSet("empty").isSubsetOf(big)).isFalse();
    }

    @Test
    void rscSetEqualityIgnoresOrderOfIds() {
        final CrmXml.RscSet rscSet = rscSet("s1", "a", "b");

        assertThat(rscSet.equals(rscSet("s2", "b", "a"))).isTrue();
        assertThat(rscSet.equals(rscSet("s3", "a"))).isFalse();
        assertThat(rscSet.equals(rscSet("s4", "a", "c"))).isFalse();
        assertThat(rscSet.equals((CrmXml.RscSet) null)).isFalse();
    }

    @Test
    void sequentialAndRequireAllDefaultToTrue() {
        final CrmXml.RscSet defaults = new CrmXml.RscSet("s", new ArrayList<>(), null, null, null, null);
        final CrmXml.RscSet explicitTrue = new CrmXml.RscSet("s", new ArrayList<>(), "true", "true", null, null);
        final CrmXml.RscSet explicitFalse = new CrmXml.RscSet("s", new ArrayList<>(), "false", "false", null, null);

        assertThat(defaults.isSequential()).isTrue();
        assertThat(defaults.isRequireAll()).isTrue();
        assertThat(explicitTrue.isSequential()).isTrue();
        assertThat(explicitTrue.isRequireAll()).isTrue();
        assertThat(explicitFalse.isSequential()).isFalse();
        assertThat(explicitFalse.isRequireAll()).isFalse();
    }

    @Test
    void rscSetAttributesAndStringRepresentation() {
        final CrmXml.RscSet rscSet = new CrmXml.RscSet("set1", new ArrayList<>(Arrays.asList("a", "b")), "false", "true",
                "start", "Master");

        assertThat(rscSet.getId()).isEqualTo("set1");
        assertThat(rscSet.getSequential()).isEqualTo("false");
        assertThat(rscSet.getRequireAll()).isEqualTo("true");
        assertThat(rscSet.getOrderAction()).isEqualTo("start");
        assertThat(rscSet.getColocationRole()).isEqualTo("Master");
        assertThat(rscSet.toString()).isEqualTo("rscset id: set1 ids: [a, b]");
    }

    @Test
    void connectionsWithEqualSetsAndSameTypeAreEqual() {
        final RscSetConnectionData data = new RscSetConnectionData(rscSet("1", "a"), rscSet("2", "b"), "ord1", 0, false);

        assertThat(data.equals(new RscSetConnectionData(rscSet("x", "a"), rscSet("y", "b"), "ord2", 1, false))).isTrue();
        assertThat(data.equals(new RscSetConnectionData(rscSet("x", "a"), rscSet("y", "b"), "col1", 0, true))).isFalse();
        assertThat(data.equals(new RscSetConnectionData(rscSet("x", "a"), null, "ord1", 0, false))).isFalse();
    }

    @Test
    void connectionsWithBothSecondSetsNullAreEqual() {
        final RscSetConnectionData data = new RscSetConnectionData(rscSet("1", "a"), null, "ord1", 0, false);

        assertThat(data.equals(new RscSetConnectionData(rscSet("2", "a"), null, "ord1", 0, false))).isTrue();
    }

    @Test
    void danglingConnectionEqualsItsReversedCounterpart() {
        final RscSetConnectionData data = new RscSetConnectionData(rscSet("1", "a"), null, "col1", 0, true);

        assertThat(data.equalsAlthoughReversed(new RscSetConnectionData(null, rscSet("2", "a"), "col1", 0, true))).isTrue();
        assertThat(data.equalsAlthoughReversed(new RscSetConnectionData(null, rscSet("2", "b"), "col1", 0, true))).isFalse();
        assertThat(data.equalsAlthoughReversed(new RscSetConnectionData(null, rscSet("2", "a"), "ord1", 0, false)))
                .isFalse();
    }

    @Test
    void fullConnectionIsNotConsideredReversed() {
        final RscSetConnectionData data = new RscSetConnectionData(rscSet("1", "a"), rscSet("2", "b"), "col1", 0, true);

        assertThat(data.equalsAlthoughReversed(new RscSetConnectionData(rscSet("2", "b"), rscSet("1", "a"), "col1", 0, true)))
                .isFalse();
    }

    @Test
    void sameTypeConnectionsCanSharePlaceholderOnlyWhenEqual() {
        final RscSetConnectionData data = new RscSetConnectionData(rscSet("1", "a"), rscSet("2", "b"), "ord1", 0, false);

        assertThat(data.canUseSamePlaceholder(new RscSetConnectionData(rscSet("3", "a"), rscSet("4", "b"), "ord2", 0, false)))
                .isTrue();
        assertThat(data.canUseSamePlaceholder(new RscSetConnectionData(rscSet("3", "a"), rscSet("4", "c"), "ord2", 0, false)))
                .isFalse();
    }

    @Test
    void orderAndColocationWithSubsetSetsCanSharePlaceholder() {
        final RscSetConnectionData order =
                new RscSetConnectionData(rscSet("1", "a", "b"), rscSet("2", "c"), "ord1", 0, false);
        final RscSetConnectionData colocation =
                new RscSetConnectionData(rscSet("3", "a"), rscSet("4", "c"), "col1", 0, true);

        assertThat(order.canUseSamePlaceholder(colocation)).isTrue();
    }

    @Test
    void orderAndColocationWithReversedSubsetSetsCanSharePlaceholder() {
        final RscSetConnectionData order = new RscSetConnectionData(rscSet("1", "a"), null, "ord1", 0, false);
        final RscSetConnectionData colocation = new RscSetConnectionData(null, rscSet("2", "a"), "col1", 0, true);

        assertThat(order.canUseSamePlaceholder(colocation)).isTrue();
    }

    @Test
    void orderAndColocationWithDisjointSetsCannotSharePlaceholder() {
        final RscSetConnectionData order = new RscSetConnectionData(rscSet("1", "a"), null, "ord1", 0, false);
        final RscSetConnectionData colocation = new RscSetConnectionData(rscSet("2", "x"), null, "col1", 0, true);

        assertThat(order.canUseSamePlaceholder(colocation)).isFalse();
    }

    @Test
    void reverseSwapsSets() {
        final CrmXml.RscSet first = rscSet("1", "a");
        final CrmXml.RscSet second = rscSet("2", "b");
        final RscSetConnectionData data = new RscSetConnectionData(first, second, "ord1", 3, false);

        data.reverse();

        assertThat(data.getRscSet1()).isSameAs(second);
        assertThat(data.getRscSet2()).isSameAs(first);
        assertThat(data.getConnectionPos()).isEqualTo(3);
        assertThat(data.isColocation()).isFalse();
    }

    @Test
    void connectionIsEmptyWhenSetsAreMissingOrEmpty() {
        assertThat(new RscSetConnectionData(null, null, "c", 0, true).isEmpty()).isTrue();
        assertThat(new RscSetConnectionData(rscSet("1"), null, "c", 0, true).isEmpty()).isTrue();
        assertThat(new RscSetConnectionData(rscSet("1"), rscSet("2", "a"), "c", 0, true).isEmpty()).isFalse();
        assertThat(new RscSetConnectionData(rscSet("1", "a"), null, "c", 0, true).isEmpty()).isFalse();
    }

    @Test
    void constraintIdCanBeChanged() {
        final RscSetConnectionData data = new RscSetConnectionData(null, null, "old", 0, true);

        data.setConstraintId("new");

        assertThat(data.getConstraintId()).isEqualTo("new");
    }

    @Test
    void stringRepresentationDescribesTypeAndSets() {
        final RscSetConnectionData colocation = new RscSetConnectionData(rscSet("1", "a"), null, "col1", 0, true);
        final RscSetConnectionData order = new RscSetConnectionData(null, rscSet("2", "b"), "ord1", 0, false);

        assertThat(colocation.toString()).isEqualTo(
                "rsc set conn id: col1 (colocation)\n   (rscset1: rscset id: 1 ids: [a]) \n   (rscset2: null) ");
        assertThat(order.toString()).isEqualTo(
                "rsc set conn id: ord1 (order)\n   (rscset1: null) \n   (rscset2: rscset id: 2 ids: [b]) ");
    }

    private static CrmXml.RscSet rscSet(final String id, final String... rscIds) {
        return new CrmXml.RscSet(id, new ArrayList<>(Arrays.asList(rscIds)), null, null, null, null);
    }
}
