package lcmc.drbd.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.host.ui.DrbdVersions;

@ExtendWith(MockitoExtension.class)
class DrbdInstallationTest {
    private DrbdInstallation drbdInstallation;

    @BeforeEach
    void setUp() {
        drbdInstallation = new DrbdInstallation();
    }

    @Test
    void commandWithoutDataShouldBeUnchanged() {
        assertThat(drbdInstallation.replaceVarsInCommand("install @DRBDVERSION@ @BUILD@ @DRBDPACKAGES@")).isEqualTo(
                "install @DRBDVERSION@ @BUILD@ @DRBDPACKAGES@");
    }

    @Test
    void allVariablesShouldBeReplaced() {
        drbdInstallation.setDrbdToInstall(new DrbdVersions("drbd-km.rpm", "8.4.11", "drbd-utils.rpm", "9.5.0"));
        drbdInstallation.setDrbdBuildToInstall("2");
        drbdInstallation.setDrbdPackagesToInstall("drbd-utils drbd-dkms");

        final String command = drbdInstallation.replaceVarsInCommand(
                "get drbd-@DRBDVERSION@ utils-@DRBD-UTIL-VERSION@ build @BUILD@; install @DRBDPACKAGES@");

        assertThat(command).isEqualTo("get drbd-8.4.11 utils-9.5.0 build 2; install drbd-utils drbd-dkms");
    }

    @Test
    void missingVersionsShouldLeavePlaceholders() {
        drbdInstallation.setDrbdToInstall(new DrbdVersions(null, null, null, null));

        assertThat(drbdInstallation.replaceVarsInCommand("@DRBDVERSION@ @DRBD-UTIL-VERSION@")).isEqualTo(
                "@DRBDVERSION@ @DRBD-UTIL-VERSION@");
    }

    @ParameterizedTest
    @CsvSource({"true, true, true", "true, false, false", "false, true, false", "false, false, false"})
    void drbdShouldBeUpgradedOnlyIfUpgradeWasPlannedAndNewlyInstalled(final boolean willBeUpgraded,
            final boolean newlyInstalled, final boolean expected) {
        drbdInstallation.setDrbdWillBeUpgraded(willBeUpgraded);
        drbdInstallation.setDrbdWasNewlyInstalled(newlyInstalled);

        assertThat(drbdInstallation.isDrbdUpgraded()).isEqualTo(expected);
    }

    @Test
    void availableVersionsShouldBeNullUntilSet() {
        assertThat(drbdInstallation.getAvailableDrbdVersions()).isNull();

        drbdInstallation.setAvailableDrbdVersions(new String[]{"8.4.10", "8.4.11"});

        assertThat(drbdInstallation.getAvailableDrbdVersions()).containsExactly("8.4.10", "8.4.11");
    }

    @Test
    void upgradeShouldNotBeAvailableWithoutVersions() {
        assertThat(drbdInstallation.isDrbdUpgradeAvailable("8.4.10")).isFalse();

        drbdInstallation.setAvailableDrbdVersions(new String[]{"8.4.11"});

        assertThat(drbdInstallation.isDrbdUpgradeAvailable(null)).isFalse();
    }

    @ParameterizedTest
    @CsvSource({"8.4.10, true", "8.4.10 (api:1/proto:86-101), true", "8.4.11, false", "9.0.1, false"})
    void upgradeShouldBeAvailableIfNewerVersionExists(final String installedVersion, final boolean expected) {
        drbdInstallation.setAvailableDrbdVersions(new String[]{"8.3.16", "8.4.11"});

        assertThat(drbdInstallation.isDrbdUpgradeAvailable(installedVersion)).isEqualTo(expected);
    }

    @Test
    void invalidAvailableVersionShouldBeSkipped() {
        drbdInstallation.setAvailableDrbdVersions(new String[]{"x.y", "8.4.11"});

        assertThat(drbdInstallation.isDrbdUpgradeAvailable("8.4.10")).isTrue();
    }
}
