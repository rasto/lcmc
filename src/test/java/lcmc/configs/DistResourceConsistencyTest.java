package lcmc.configs;

import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.ListResourceBundle;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cross-cutting consistency tests across all DistResource distribution families.
 * Validates package manager consistency, service management patterns, and structural integrity.
 */
class DistResourceConsistencyTest {

    /**
     * Helper to call the protected getContents() method via reflection.
     */
    private static Object[][] getContents(ListResourceBundle bundle) {
        try {
            Method method = bundle.getClass().getDeclaredMethod("getContents");
            method.setAccessible(true);
            return (Object[][]) method.invoke(bundle);
        } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {
            throw new RuntimeException("Failed to call getContents() on " + bundle.getClass().getSimpleName(), e);
        }
    }

    // --- Package manager consistency ---

    @Test
    void debianFamilyShouldUseAptGetOrDpkg() {
        List<ListResourceBundle> debianFamily = Arrays.asList(
                new DistResource_debian(),
                new DistResource_ubuntu()
        );

        for (ListResourceBundle bundle : debianFamily) {
            int checkedCommands = 0;
            Object[][] contents = getContents(bundle);
            for (Object[] entry : contents) {
                String key = (String) entry[0];
                if (key.contains("Inst.install.") && !key.contains("text") && !key.contains("staging")
                        && !key.contains("method") && !key.contains("files") && entry[1] instanceof String) {
                    String cmd = (String) entry[1];
                    if (!cmd.isEmpty()) {
                        checkedCommands++;
                        boolean usesDebian = cmd.contains("apt-get") || cmd.contains("dpkg")
                                || cmd.contains("wget") || cmd.contains("make install")
                                || cmd.contains("autogen.sh");
                        assertTrue(usesDebian,
                                bundle.getString("Support") + ": install command for " + key
                                        + " should use Debian tools: " + cmd.substring(0, Math.min(80, cmd.length())));
                    }
                }
            }
            assertTrue(checkedCommands > 0, bundle.getString("Support") + ": no install commands were checked");
        }
    }

    @Test
    void redhatFamilyShouldUseYumDnfOrRpm() {
        List<ListResourceBundle> redhatFamily = Arrays.asList(
                new DistResource_redhat(),
                new DistResource_fedora()
        );

        for (ListResourceBundle bundle : redhatFamily) {
            String support = bundle.getString("Support");
            int checkedCommands = 0;
            Object[][] contents = getContents(bundle);
            for (Object[] entry : contents) {
                String key = (String) entry[0];
                if (key.contains("Inst.install") && !key.contains("text") && !key.contains("staging")
                        && !key.contains("method") && entry[1] instanceof String) {
                    String cmd = (String) entry[1];
                    if (!cmd.isEmpty()) {
                        checkedCommands++;
                        boolean usesRedhat = cmd.contains("yum") || cmd.contains("dnf") || cmd.contains("rpm")
                                || cmd.contains("wget") || cmd.contains("make install");
                        assertTrue(usesRedhat, support + ": install command for " + key
                                + " should use RedHat tools: " + cmd);
                    }
                }
            }
            assertTrue(checkedCommands > 0, support + ": no install commands were checked");
        }
    }

    // --- Command placeholder validation ---

    @Test
    void commandPlaceholdersShouldBeWellFormed() {
        ListResourceBundle[] bundles = {
                new DistResource(),
                new DistResource_debian(),
                new DistResource_redhat(),
                new DistResource_ubuntu(),
                new DistResource_suse(),
                new DistResource_fedora()
        };

        for (ListResourceBundle bundle : bundles) {
            Object[][] contents = getContents(bundle);
            for (Object[] entry : contents) {
                String key = (String) entry[0];
                if (entry[1] instanceof String) {
                    String value = (String) entry[1];
                    int atCount = 0;
                    for (char c : value.toCharArray()) {
                        if (c == '@') atCount++;
                    }
                    assertEquals(0, atCount % 2,
                            bundle.getString("Support") + "." + key
                                    + ": @-placeholders should come in pairs (found " + atCount + " @ symbols)");
                }
            }
        }
    }

    // --- HbCheck.version commands should all use GUI-HELPER ---

    @Test
    void hbCheckVersionShouldUseGuiHelperInAllDistributions() {
        ListResourceBundle[] withHbCheck = {
                new DistResource(),
                new DistResource_debian(),
                new DistResource_redhat(),
                new DistResource_ubuntu(),
                new DistResource_suse(),
                new DistResource_fedora()
        };

        for (ListResourceBundle bundle : withHbCheck) {
            String cmd = bundle.getString("HbCheck.version");
            assertTrue(cmd.contains("@GUI-HELPER@") || cmd.contains("gui-helper"),
                    bundle.getString("Support") + ": HbCheck.version should use GUI-HELPER");
        }
    }

    // --- Version pattern mappings ---

    @Test
    void versionKeysInRedhatShouldMapAllMajorVersions() {
        DistResource_redhat redhat = new DistResource_redhat();
        Set<String> mappedVersions = new HashSet<>();
        Object[][] contents = redhat.getContents();
        for (Object[] entry : contents) {
            String key = (String) entry[0];
            if (key.startsWith("version:")) {
                mappedVersions.add((String) entry[1]);
            }
        }
        assertTrue(mappedVersions.contains("5"));
        assertTrue(mappedVersions.contains("6"));
        assertTrue(mappedVersions.contains("7"));
        assertTrue(mappedVersions.contains("8"));
        assertTrue(mappedVersions.contains("9"));
    }

    @Test
    void versionKeysInDebianShouldMapAllVersions() {
        DistResource_debian debian = new DistResource_debian();
        Set<String> mappedVersions = new HashSet<>();
        Object[][] contents = debian.getContents();
        for (Object[] entry : contents) {
            String key = (String) entry[0];
            if (key.startsWith("version:")) {
                mappedVersions.add((String) entry[1]);
            }
        }
        assertTrue(mappedVersions.contains("3"));
        assertTrue(mappedVersions.contains("ETCH"));
        assertTrue(mappedVersions.contains("LENNY"));
        assertTrue(mappedVersions.contains("SQUEEZE"));
        assertTrue(mappedVersions.contains("JESSIE"));
    }

    @Test
    void versionKeysInUbuntuShouldMapAllVersions() {
        DistResource_ubuntu ubuntu = new DistResource_ubuntu();
        Set<String> mappedVersions = new HashSet<>();
        Object[][] contents = ubuntu.getContents();
        for (Object[] entry : contents) {
            String key = (String) entry[0];
            if (key.startsWith("version:")) {
                mappedVersions.add((String) entry[1]);
            }
        }
        assertTrue(mappedVersions.contains("DAPPER"));
        assertTrue(mappedVersions.contains("HARDY"));
        assertTrue(mappedVersions.contains("INTREPID"));
        assertTrue(mappedVersions.contains("JAUNTY"));
        assertTrue(mappedVersions.contains("KARMIC"));
        assertTrue(mappedVersions.contains("LUCID"));
        assertTrue(mappedVersions.contains("VIVID"));
    }

    @Test
    void versionKeysInSuseShouldMapAllVersions() {
        DistResource_suse suse = new DistResource_suse();
        Set<String> mappedVersions = new HashSet<>();
        Object[][] contents = suse.getContents();
        for (Object[] entry : contents) {
            String key = (String) entry[0];
            if (key.startsWith("version:")) {
                mappedVersions.add((String) entry[1]);
            }
        }
        assertTrue(mappedVersions.contains("SLES9"));
        assertTrue(mappedVersions.contains("SLES10"));
        assertTrue(mappedVersions.contains("SLES11"));
        assertTrue(mappedVersions.contains("OPENSUSE11_1"));
        assertTrue(mappedVersions.contains("OPENSUSE11_2"));
        assertTrue(mappedVersions.contains("OPENSUSE11_3"));
        assertTrue(mappedVersions.contains("OPENSUSE11_4"));
        assertTrue(mappedVersions.contains("OPENSUSE13_1"));
        assertTrue(mappedVersions.contains("OPENSUSE15"));
    }

    // --- Corosync with Pacemaker start/stop should include delimiter ---

    @Test
    void corosyncStartWithPcmkShouldHaveSeparator() {
        ListResourceBundle[] withCorosync = {
                new DistResource(),
                new DistResource_redhat(),
                new DistResource_fedora()
        };
        for (ListResourceBundle bundle : withCorosync) {
            String cmd = bundle.getString("Corosync.startCorosyncWithPcmk");
            assertTrue(cmd.contains(";;;"),
                    bundle.getString("Support") + ": Corosync.startCorosyncWithPcmk should have ;;; separator");
        }
    }

    @Test
    void corosyncStopWithPcmkShouldStopPacemakerFirst() {
        ListResourceBundle[] withCorosync = {
                new DistResource(),
                new DistResource_redhat(),
                new DistResource_fedora()
        };
        for (ListResourceBundle bundle : withCorosync) {
            String cmd = bundle.getString("Corosync.stopCorosyncWithPcmk");
            int pacemakerIdx = cmd.indexOf("pacemaker");
            int corosyncIdx = cmd.indexOf("corosync");
            assertTrue(pacemakerIdx >= 0,
                    bundle.getString("Support") + ": Corosync.stopCorosyncWithPcmk should stop pacemaker");
            assertTrue(pacemakerIdx < corosyncIdx,
                    bundle.getString("Support")
                            + ": Corosync.stopCorosyncWithPcmk should stop pacemaker before corosync");
        }
    }

    // --- All classes should be final ---

    @Test
    void allClassesShouldBeFinalClasses() {
        Class<?>[] classes = {
                DistResource.class,
                DistResource_debian.class,
                DistResource_debian_3.class,
                DistResource_debian_ETCH.class,
                DistResource_debian_LENNY.class,
                DistResource_debian_SQUEEZE.class,
                DistResource_debian_JESSIE.class,
                DistResource_redhat.class,
                DistResource_redhat_5.class,
                DistResource_redhat_6.class,
                DistResource_redhat_7.class,
                DistResource_redhat_8.class,
                DistResource_redhat_9.class,
                DistResource_redhatenterpriseas.class,
                DistResource_redhatenterpriseas_4.class,
                DistResource_redhatenterpriseas_4_0.class,
                DistResource_redhatenterpriseserver.class,
                DistResource_redhatenterpriseserver_5.class,
                DistResource_redhatenterpriseserver_6.class,
                DistResource_redhatenterpriseserver_7.class,
                DistResource_ubuntu.class,
                DistResource_ubuntu_DAPPER.class,
                DistResource_ubuntu_HARDY.class,
                DistResource_ubuntu_INTREPID.class,
                DistResource_ubuntu_JAUNTY.class,
                DistResource_ubuntu_KARMIC.class,
                DistResource_ubuntu_LUCID.class,
                DistResource_ubuntu_VIVID.class,
                DistResource_suse.class,
                DistResource_suse_SLES9.class,
                DistResource_suse_SLES10.class,
                DistResource_suse_SLES11.class,
                DistResource_suse_OPENSUSE11_1.class,
                DistResource_suse_OPENSUSE11_2.class,
                DistResource_suse_OPENSUSE11_3.class,
                DistResource_suse_OPENSUSE11_4.class,
                DistResource_suse_OPENSUSE13_1.class,
                DistResource_suse_OPENSUSE15.class,
                DistResource_fedora.class,
                DistResource_openfiler.class,
                DistResource_openfiler_2.class
        };

        for (Class<?> clazz : classes) {
            assertTrue(java.lang.reflect.Modifier.isFinal(clazz.getModifiers()),
                    clazz.getSimpleName() + " should be a final class");
        }
    }
}
