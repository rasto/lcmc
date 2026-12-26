package lcmc.common.domain.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import javax.imageio.ImageIO;
import javax.swing.border.TitledBorder;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.domain.Cluster;
import lcmc.cluster.infrastructure.ssh.Ssh;
import lcmc.common.domain.StringValue;
import lcmc.common.domain.Value;
import lcmc.common.ui.main.MainPresenter;
import lcmc.crm.ui.resource.ServiceInfo;
import lcmc.host.domain.Host;
import lcmc.logger.LoggerFactory;

@ExtendWith(MockitoExtension.class)
final class ToolsHelpersTest {
    @Mock
    private MainPresenter mainPresenter;
    @Mock
    private Cluster cluster1;
    @Mock
    private Cluster cluster2;
    @Mock
    private Host host1;
    @Mock
    private Host host2;
    @Mock
    private Ssh ssh1;
    @Mock
    private Ssh ssh2;
    @Mock
    private ServiceInfo serviceInfo1;
    @Mock
    private ServiceInfo serviceInfo2;
    @Mock
    private ServiceInfo serviceInfo3;

    private boolean originalShowAppError;
    private String originalOsName;

    @BeforeEach
    void setUp() {
        originalShowAppError = LoggerFactory.getShowAppError();
        originalOsName = System.getProperty("os.name");
        LoggerFactory.setShowAppError(false);
    }

    @AfterEach
    void tearDown() {
        LoggerFactory.setShowAppError(originalShowAppError);
        System.setProperty("os.name", originalOsName);
    }

    @Test
    void stackTraceOfNullShouldBeEmpty() {
        assertThat(Tools.getStackTrace(null)).isEmpty();
    }

    @Test
    void stackTraceShouldContainMessagesFramesAndCause() {
        final Exception exception = new IllegalStateException("outer", new IllegalArgumentException("inner"));

        final String stackTrace = Tools.getStackTrace(exception);

        assertThat(stackTrace).startsWith("\nouter\n" + exception.getStackTrace()[0]);
        assertThat(stackTrace).contains("\n\ncaused by:\ninner\n");
        assertThat(stackTrace).contains(ToolsHelpersTest.class.getName());
    }

    @ParameterizedTest
    @CsvSource(value = {"Removing of PV:/dev/sdb1 failed.|BlockDevInfo.PVRemove.Failed|/dev/sdb1",
                        "Creating of PV:sdc failed.|BlockDevInfo.PVCreate.Failed|sdc"}, delimiter = '|')
    void placeholderShouldBeReplaced(final String expected, final String key, final String replacement) {
        assertThat(Tools.getString(key, replacement)).isEqualTo(expected);
    }

    @Test
    void placeholdersShouldBeReplacedInOrder() {
        assertThat(Tools.getString("BlockDevInfo.PVRemove.Failed", new String[]{"sda", "unused"})).isEqualTo("Removing of PV:sda failed.");
    }

    @Test
    void unknownStringKeyShouldBeReturnedAsIs() {
        assertThat(Tools.getString("Unknown.Key.For.Test")).isEqualTo("Unknown.Key.For.Test");
        assertThat(Tools.getString("Unknown.Key.For.Test", "x")).isEqualTo("Unknown.Key.For.Test");
    }

    @Test
    void unknownDefaultsShouldFallBack() {
        assertThat(Tools.getDefault("Unknown.Default.For.Test")).isEqualTo("Unknown.Default.For.Test");
        assertThat(Tools.getDefaultInt("Unknown.Default.For.Test")).isZero();
        assertThat(Tools.getDefaultColor("Unknown.Default.For.Test")).isEqualTo(Color.WHITE);
    }

    @Test
    void releaseShouldBeReadFromReleaseProperties() {
        assertThat(Tools.getRelease()).isNotBlank().matches("\\d+(\\.\\d+)+.*");
    }

    @Test
    void singleQuotesShouldBeEscapedForShell() {
        assertThat(Tools.escapeSingleQuotes("echo 'a b'\nls", 1)).isEqualTo("echo '\\''a b'\\''\nls");
    }

    @Test
    void singleQuotesShouldNotBeEscapedWithZeroCount() {
        assertThat(Tools.escapeSingleQuotes("echo 'a'", 0)).isEqualTo("echo 'a'");
        assertThat(Tools.escapeSingleQuotes(null, 1)).isNull();
    }

    @Test
    void colorShouldBeBrightened() {
        assertThat(Tools.brighterColor(new Color(100, 50, 10), 2)).isEqualTo(new Color(200, 100, 20));
    }

    @Test
    void brightenedColorShouldBeCappedAt255() {
        assertThat(Tools.brighterColor(new Color(200, 130, 128), 2)).isEqualTo(new Color(255, 255, 255));
    }

    @Test
    void colorShouldBeDarkened() {
        assertThat(Tools.brighterColor(new Color(101, 51, 11), 0.5)).isEqualTo(new Color(50, 25, 5));
    }

    @Test
    void intersectionOfTwoSetsShouldBeSorted() {
        final Optional<Set<String>> intersection = Tools.getIntersection(Optional.of(Set.of("c", "a", "b")), Optional.of(Set.of("b", "c", "d")));

        assertThat(intersection).hasValueSatisfying(set -> assertThat(set).containsExactly("b", "c"));
    }

    @Test
    void missingSetShouldNotRestrictIntersection() {
        final Optional<Set<String>> setA = Optional.of(Set.of("a"));
        final Optional<Set<String>> setB = Optional.of(Set.of("b"));

        assertThat(Tools.getIntersection(setA, Optional.empty())).isSameAs(setA);
        assertThat(Tools.getIntersection(Optional.empty(), setB)).isSameAs(setB);
        assertThat(Tools.getIntersection(Optional.empty(), Optional.empty())).isEmpty();
        assertThat(Tools.getIntersection(setA, setB)).hasValueSatisfying(set -> assertThat(set).isEmpty());
    }

    @Test
    void serviceListsShouldBeEqualRegardlessOfOrder() {
        assertThat(Tools.serviceInfoListEquals(List.of(serviceInfo1, serviceInfo2), List.of(serviceInfo2, serviceInfo1))).isTrue();
        final List<ServiceInfo> list = List.of(serviceInfo1);
        assertThat(Tools.serviceInfoListEquals(list, list)).isTrue();
        assertThat(Tools.serviceInfoListEquals(null, null)).isTrue();
    }

    @Test
    void differentServiceListsShouldNotBeEqual() {
        assertThat(Tools.serviceInfoListEquals(List.of(serviceInfo1, serviceInfo2), List.of(serviceInfo1, serviceInfo3))).isFalse();
        assertThat(Tools.serviceInfoListEquals(List.of(serviceInfo1), List.of(serviceInfo1, serviceInfo2))).isFalse();
        assertThat(Tools.serviceInfoListEquals(List.of(serviceInfo1), null)).isFalse();
        assertThat(Tools.serviceInfoListEquals(null, List.of(serviceInfo1))).isFalse();
    }

    @Test
    void defaultValueShouldBeFirstCommonFileSystem() {
        final Value defaultValue = new StringValue();

        final Value[] values = Tools.getCommonFileSystemsWithDefault(new TreeSet<>(Set.of("xfs", "ext4")), defaultValue);

        assertThat(values).containsExactly(defaultValue, new StringValue("ext4"), new StringValue("xfs"));
        assertThat(values[0]).isSameAs(defaultValue);
    }

    @Test
    void valuesShouldBeComparedByConfigValue() {
        assertThat(Tools.areEqual(new StringValue("a", "A"), new StringValue("a", "other"))).isTrue();
        assertThat(Tools.areEqual(new StringValue("a"), new StringValue("b"))).isFalse();
        assertThat(Tools.areEqual((Value) null, (Value) null)).isTrue();
    }

    @Test
    void nullValueShouldEqualNothingSelected() {
        assertThat(Tools.areEqual(new StringValue(), (Value) null)).isTrue();
        assertThat(Tools.areEqual((Value) null, new StringValue(""))).isTrue();
        assertThat(Tools.areEqual(new StringValue("a"), (Value) null)).isFalse();
        assertThat(Tools.areEqual((Value) null, new StringValue("a"))).isFalse();
    }

    @Test
    void objectsShouldBeComparedNullSafe() {
        assertThat(Tools.areEqual("a", "a")).isTrue();
        assertThat(Tools.areEqual("a", "b")).isFalse();
        assertThat(Tools.areEqual(null, "b")).isFalse();
        assertThat(Tools.areEqual("a", null)).isFalse();
        assertThat(Tools.areEqual((String) null, null)).isTrue();
    }

    @Test
    void linuxShouldBeDetectedFromOsName() {
        System.setProperty("os.name", "Linux");

        assertThat(Tools.isLinux()).isTrue();
        assertThat(Tools.isWindows()).isFalse();
        assertThat(Tools.getUnixPath("C:\\dir\\file")).isEqualTo("C:\\dir\\file");
    }

    @Test
    void windowsPathShouldBeConvertedToUnixPath() {
        System.setProperty("os.name", "Windows 10");

        assertThat(Tools.isWindows()).isTrue();
        assertThat(Tools.isLinux()).isFalse();
        assertThat(Tools.getUnixPath("C:\\Users\\lcmc\\file.drbdg")).isEqualTo("/Users/lcmc/file.drbdg");
        assertThat(Tools.getUnixPath("dir\\file")).isEqualTo("dir/file");
        assertThat(Tools.getUnixPath("C")).isEqualTo("C");
    }

    @Test
    void unixPathOfNullShouldBeNull() {
        assertThat(Tools.getUnixPath(null)).isNull();
    }

    @Test
    void interruptedSleepShouldKeepInterruptedFlag() {
        Thread.currentThread().interrupt();
        try {
            final long start = System.nanoTime();

            Tools.sleep(10_000);

            assertThat(Thread.currentThread().isInterrupted()).isTrue();
            assertThat(System.nanoTime() - start).isLessThan(5_000_000_000L);
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void floatSleepShouldWaitAtLeastGivenMilliseconds() {
        final long start = System.nanoTime();

        Tools.sleep(20.7f);

        assertThat(System.nanoTime() - start).isGreaterThanOrEqualTo(20_000_000L);
    }

    @Test
    void resourceFileShouldBeRead() {
        assertThat(Tools.readFile("/help-progs/lcmc-gui-helper/Main.pl")).startsWith("#!/usr/bin/perl");
    }

    @Test
    void missingResourceFileShouldBeNull() {
        assertThat(Tools.readFile("/not/existing/file.txt")).isNull();
        assertThat(Tools.readFile(null)).isNull();
    }

    @Test
    void fileShouldBeLoaded(@TempDir final Path tempDir) throws IOException {
        final Path file = tempDir.resolve("config.drbdg");
        Files.writeString(file, "<drbdgui>č</drbdgui>", StandardCharsets.UTF_8);

        assertThat(Tools.loadFile(mainPresenter, file.toString(), true)).isEqualTo("<drbdgui>č</drbdgui>");
        verify(mainPresenter, never()).infoDialog(anyString(), anyString(), any());
    }

    @Test
    void missingFileShouldShowErrorDialog(@TempDir final Path tempDir) {
        final String filename = tempDir.resolve("missing.drbdg").toString();

        assertThat(Tools.loadFile(mainPresenter, filename, true)).isNull();
        verify(mainPresenter).infoDialog(eq("Load Error"), eq("The file " + filename + " failed to load"), any());
    }

    @Test
    void missingFileShouldNotShowErrorDialogWhenNotRequested(@TempDir final Path tempDir) {
        assertThat(Tools.loadFile(mainPresenter, tempDir.resolve("missing.drbdg").toString(), false)).isNull();
        verify(mainPresenter, never()).infoDialog(anyString(), anyString(), any());
    }

    @Test
    void allSelectedClustersShouldBeStopped() {
        Tools.stopClusters(List.of(cluster1, cluster2));

        verify(cluster1).removeClusterAndDisconnect();
        verify(cluster2).removeClusterAndDisconnect();
    }

    @Test
    void configShouldBeCreatedOnAllHosts() {
        when(host1.getSSH()).thenReturn(ssh1);
        when(host2.getSSH()).thenReturn(ssh2);

        Tools.createConfigOnAllHosts(new Host[]{host1, host2}, "config", "drbd.conf", "/etc/", "0600", true);

        verify(ssh1).createConfig("config", "drbd.conf", "/etc/", "0600", true, null, null);
        verify(ssh2).createConfig("config", "drbd.conf", "/etc/", "0600", true, null, null);
    }

    @Test
    void borderShouldHaveLeftJustifiedTitle() {
        final TitledBorder border = Tools.getBorder("Title");

        assertThat(border.getTitle()).isEqualTo("Title");
        assertThat(border.getTitleJustification()).isEqualTo(TitledBorder.LEFT);
    }

    @Test
    void imageShouldBeWritten(@TempDir final Path tempDir) throws IOException {
        final BufferedImage image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(1, 1, Color.RED.getRGB());
        final Path file = tempDir.resolve("graph.png");

        Tools.writeImage(file.toString(), image, "png");

        final BufferedImage readImage = ImageIO.read(file.toFile());
        assertThat(readImage.getWidth()).isEqualTo(3);
        assertThat(readImage.getHeight()).isEqualTo(2);
        assertThat(readImage.getRGB(1, 1)).isEqualTo(Color.RED.getRGB());
    }

    @Test
    void failedImageWriteShouldNotThrow(@TempDir final Path tempDir) {
        final Path file = tempDir.resolve("missing-dir").resolve("graph.png");

        Tools.writeImage(file.toString(), new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png");

        assertThat(file).doesNotExist();
    }
}
