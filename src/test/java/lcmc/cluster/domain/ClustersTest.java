package lcmc.cluster.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.Test;

import lcmc.common.domain.util.Tools;

class ClustersTest {
    private final Clusters clusters = new Clusters();

    @Test
    void addedClusterShouldBeInClustersUntilRemoved() {
        final Cluster cluster = newCluster("alpha");

        clusters.addCluster(cluster);
        assertThat(clusters.isClusterInClusters(cluster)).isTrue();

        clusters.removeCluster(cluster);
        assertThat(clusters.isClusterInClusters(cluster)).isFalse();
    }

    @Test
    void getClusterSetShouldBeSortedByNaturalNameOrder() {
        final Cluster cluster10 = newCluster("cluster10");
        final Cluster cluster2 = newCluster("cluster2");
        final Cluster alpha = newCluster("Alpha");
        clusters.addCluster(cluster10);
        clusters.addCluster(cluster2);
        clusters.addCluster(alpha);

        assertThat(clusters.getClusterSet()).containsExactly(alpha, cluster2, cluster10);
    }

    @Test
    void getClusterSetShouldReturnCopy() {
        final Cluster cluster = newCluster("alpha");
        clusters.addCluster(cluster);

        final Set<Cluster> clusterSet = clusters.getClusterSet();
        clusterSet.clear();

        assertThat(clusters.getClusterSet()).containsExactly(cluster);
    }

    @Test
    void isClusterNameShouldMatchExactName() {
        clusters.addCluster(newCluster("alpha"));

        assertThat(clusters.isClusterName("alpha")).isTrue();
        assertThat(clusters.isClusterName("beta")).isFalse();
    }

    @Test
    void getNextClusterNameShouldStartWithOneWhenNoClusterMatches() {
        clusters.addCluster(newCluster("other"));

        assertThat(clusters.getNextClusterName("Cluster")).isEqualTo("Cluster1");
    }

    @Test
    void getNextClusterNameShouldIncrementHighestIndex() {
        clusters.addCluster(newCluster("Cluster1"));
        clusters.addCluster(newCluster("Cluster7"));
        clusters.addCluster(newCluster("Cluster3"));
        clusters.addCluster(newCluster("MyCluster99"));
        clusters.addCluster(newCluster("Cluster5x"));

        assertThat(clusters.getNextClusterName("Cluster")).isEqualTo("Cluster8");
    }

    @Test
    void getDefaultClusterNameShouldUseLocalizedDefaultName() {
        final String defaultName = Tools.getString("Clusters.DefaultName");
        clusters.addCluster(newCluster(defaultName + "2"));

        assertThat(clusters.getDefaultClusterName()).isEqualTo(defaultName + "3");
    }

    private static Cluster newCluster(final String name) {
        final Cluster cluster = new Cluster(null, null, null);
        cluster.setName(name);
        return cluster;
    }
}
