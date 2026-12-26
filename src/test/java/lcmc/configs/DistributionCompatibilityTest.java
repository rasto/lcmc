package lcmc.configs;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import lcmc.host.domain.parser.DistributionDetector;

/** Frozen lookup results for migrating away from the original Java bundles. */
class DistributionCompatibilityTest {
    private static final String PROFILES = "/lcmc/configs/distributions/profiles.csv";
    private static final String UNKNOWN = "unknown";

    private static DistributionDetector detect(String distro, String release, String arch) {
        final DistributionDetector detector = new DistributionDetector(null);
        detector.detect(List.of("Linux", arch, "3.10.0-1160.el7.x86_64", release, distro));
        return detector;
    }

    private static void overlay(Properties expected, String profile) throws IOException {
        final String path = "distributions/" + profile + ".properties";
        try (var stream = DistributionCompatibilityTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, path);
            expected.load(new InputStreamReader(stream, UTF_8));
        }
    }

    private static Properties expectedValues(String distro, String version) throws IOException {
        final Properties expected = new Properties();
        overlay(expected, "defaults");
        if (!UNKNOWN.equals(distro)) {
            overlay(expected, distro);
        }
        if (!UNKNOWN.equals(version)) {
            overlay(expected, distro + "_" + version);
        }
        return expected;
    }

    @ParameterizedTest(name = "{0} / {1} resolves to {2}")
    @CsvFileSource(resources = PROFILES)
    void resolvedConfiguration(String distro, String release, String version) throws IOException {
        final Properties expected = expectedValues(distro, version);
        // Use an unmapped architecture to exercise the plain keys, including suffixed keys verbatim.
        final DistributionDetector detector = detect(distro, release, "aarch64");
        assertEquals(distro, detector.getDistributionName());
        assertEquals(version, detector.getDistributionVersionString());
        assertEquals(expected.getProperty("distributiondir"), detector.getDistributionVersion());
        assertEquals("aarch64", detector.getArch());
        for (String key : expected.stringPropertyNames()) {
            if (key.endsWith("[0]")) {
                final String name = key.substring(0, key.length() - 3);
                final List<String> values = new ArrayList<>();
                while (expected.containsKey(name + "[" + values.size() + "]")) {
                    values.add(expected.getProperty(name + "[" + values.size() + "]"));
                }
                assertEquals(values, detector.getDistStrings(name), name);
                assertNull(detector.getDistString(name), name);
            } else if (!key.matches(".*\\[[0-9]+\\]")) {
                assertEquals(expected.getProperty(key), detector.getDistString(key), key);
            }
        }
        assertNull(detector.getDistString("missing.configuration.key"));
        assertEquals(List.of(), detector.getDistStrings("missing.configuration.key"));
        assertEquals(List.of(), detector.getDistStrings("Support"));
    }

    @ParameterizedTest(name = "{0} / {1} command sequence")
    @CsvFileSource(resources = PROFILES)
    void commandSequenceUsesReleaseOverridesBeforeConversion(String distro, String release, String version)
            throws IOException {
        final Properties expected = expectedValues(distro, version);
        final DistributionDetector detector = detect(distro, release, "x86_64");
        final String commands = expected.getProperty("Corosync.stopCorosync") + ";;;"
                + expected.getProperty("Corosync.startCorosync");
        assertEquals(commands.replace("@DMCSUDO@", "sudo "),
                detector.getDistCommand("Corosync.stopCorosync;;;Corosync.startCorosync",
                        command -> command.replace("@DMCSUDO@", "sudo "), false, false));
    }

    @ParameterizedTest(name = "{0} / {1} architecture overrides")
    @CsvFileSource(resources = PROFILES)
    void architectureOverrides(String distro, String release, String version) throws IOException {
        final Properties expected = expectedValues(distro, version);
        for (String cpu : List.of("x86_64", "i386", "i486", "i586", "i686")) {
            final DistributionDetector detector = detect(distro, release, cpu);
            final String arch = expected.getProperty("arch:" + cpu, cpu);
            assertEquals(arch, detector.getArch(), cpu);
            for (String key : List.of("HbPmInst.install", "PmInst.install", "libvirt.lxc.libpath",
                    "Openais.startOpenais", "Openais.reloadOpenais")) {
                final String value = expected.getProperty(key + "." + arch, expected.getProperty(key));
                assertEquals(value, detector.getDistString(key), cpu + " / " + key);
            }
        }
    }

    @ParameterizedTest(name = "{0} / {1} aliases and release rules")
    @CsvFileSource(resources = PROFILES)
    void distributionAndReleaseAliases(String distro, String release, String version) throws IOException {
        final Properties expected = expectedValues(distro, version);
        final DistributionDetector detector = detect(distro, release, "x86_64");
        for (String key : expected.stringPropertyNames()) {
            if (key.startsWith("version:")) {
                final String sample = key.substring("version:".length()).replace("*", " sample");
                assertEquals(expected.getProperty(key), detector.getDistVersionString(sample), key);
            } else if (key.startsWith("dist:")) {
                final String alias = key.substring("dist:".length());
                assertEquals(expected.getProperty(key), detector.getDistFromDistVersion(alias), key);
            }
        }
    }
}
