package lcmc.common.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

final class AccessModeTest {
    @Test
    void operatingModesShouldBeOrderedFromReadOnlyToGod() {
        assertThat(AccessMode.OP_MODES_MAP.keySet()).containsExactly(AccessMode.RO, AccessMode.OP, AccessMode.ADMIN, AccessMode.GOD);
        assertThat(AccessMode.OP_MODES_MAP.get(AccessMode.RO)).isEqualTo(AccessMode.OP_MODE_READONLY);
        assertThat(AccessMode.OP_MODES_MAP.get(AccessMode.GOD)).isEqualTo(AccessMode.OP_MODE_GOD);
    }

    @Test
    void accessTypeMapShouldBeInverseOfOperatingModesMap() {
        assertThat(AccessMode.ACCESS_TYPE_MAP).hasSameSizeAs(AccessMode.OP_MODES_MAP);
        for (final Map.Entry<AccessMode.Type, String> entry : AccessMode.OP_MODES_MAP.entrySet()) {
            assertThat(AccessMode.ACCESS_TYPE_MAP.get(entry.getValue())).isEqualTo(entry.getKey());
        }
    }

    @Test
    void neverShouldNotBeSelectableOperatingMode() {
        assertThat(AccessMode.OP_MODES_MAP).doesNotContainKey(AccessMode.NEVER);
    }

    @Test
    void advancedModeShouldBeReported() {
        final AccessMode advanced = new AccessMode(AccessMode.ADMIN, AccessMode.ADVANCED);
        final AccessMode normal = new AccessMode(AccessMode.RO, AccessMode.NORMAL);

        assertThat(advanced.isAdvancedMode()).isTrue();
        assertThat(advanced.getType()).isEqualTo(AccessMode.Type.ADMIN);
        assertThat(normal.isAdvancedMode()).isFalse();
        assertThat(normal.getType()).isEqualTo(AccessMode.Type.RO);
    }
}
