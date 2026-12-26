package lcmc.logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import lcmc.cluster.domain.Cluster;
import lcmc.host.domain.Host;

@ExtendWith(MockitoExtension.class)
final class LoggerTest {
    @Mock
    private Host host;
    @Mock
    private Cluster cluster;

    private int originalDebugLevel;
    private boolean originalShowAppWarning;
    private boolean originalShowAppError;
    private PrintStream originalOut;
    private final ByteArrayOutputStream capturedOut = new ByteArrayOutputStream();
    private final Logger logger = new Logger("lcmc.test.LoggerUnderTest");

    @BeforeEach
    void setUp() {
        originalDebugLevel = LoggerFactory.getDebugLevel();
        originalShowAppWarning = LoggerFactory.getShowAppWarning();
        originalShowAppError = LoggerFactory.getShowAppError();
        originalOut = System.out;
        System.setOut(new PrintStream(capturedOut, true, StandardCharsets.UTF_8));
        LoggerFactory.setShowAppError(false);
    }

    @AfterEach
    void tearDown() {
        System.setOut(originalOut);
        LoggerFactory.setDebugLevel(originalDebugLevel);
        LoggerFactory.setShowAppWarning(originalShowAppWarning);
        LoggerFactory.setShowAppError(originalShowAppError);
    }

    @Test
    void sameClassShouldGetTheSameLoggerInstance() {
        assertThat(LoggerFactory.getLogger(LoggerTest.class)).isSameAs(LoggerFactory.getLogger(LoggerTest.class));
        assertThat(LoggerFactory.getLogger(LoggerTest.class)).isNotSameAs(LoggerFactory.getLogger(LoggerFactory.class));
    }

    @Test
    void infoShouldBePrintedAndBuffered() {
        final String message = uniqueMessage();

        logger.info(message);

        assertThat(printedOutput()).contains("INFO    : " + message);
        assertThat(LoggerFactory.getLogBuffer()).contains("INFO    : " + message + '\n');
    }

    @Test
    void debugMessageShouldContainPrefixElapsedSecondsAndClassName() {
        LoggerFactory.setDebugLevel(0);
        final String message = uniqueMessage();

        logger.debug(message);

        assertThat(bufferLinesContaining(message)).singleElement()
                                                   .asString()
                                                   .matches("DEBUG   : \\[\\d+s] lcmc\\.test\\.LoggerUnderTest: " + message);
    }

    @Test
    void messagesOneLevelAboveDebugLevelShouldBeBufferedButNotPrinted() {
        LoggerFactory.setDebugLevel(0);
        final String debugMessage = uniqueMessage();
        final String debug1Message = uniqueMessage();
        final String debug2Message = uniqueMessage();

        logger.debug(debugMessage);
        logger.debug1(debug1Message);
        logger.debug2(debug2Message);

        assertThat(printedOutput()).contains(debugMessage).doesNotContain(debug1Message).doesNotContain(debug2Message);
        assertThat(LoggerFactory.getLogBuffer()).contains("DEBUG(1): ", debugMessage, debug1Message).doesNotContain(debug2Message);
    }

    @Test
    void traceShouldBePrintedOnlyAtHighestDebugLevel() {
        LoggerFactory.setDebugLevel(2);
        final String bufferedOnly = uniqueMessage();
        logger.trace(bufferedOnly);

        LoggerFactory.setDebugLevel(3);
        final String printed = uniqueMessage();
        logger.trace(printed);

        assertThat(printedOutput()).doesNotContain(bufferedOnly).contains("TRACE   : ").contains(printed);
        assertThat(LoggerFactory.getLogBuffer()).contains(bufferedOnly, printed);
    }

    @Test
    void nothingShouldBeLoggedWhenDebugIsDisabled() {
        LoggerFactory.setDebugLevel(-1);
        final String debug1Message = uniqueMessage();

        logger.debug1(debug1Message);

        assertThat(LoggerFactory.getLogBuffer()).doesNotContain(debug1Message);
        assertThat(printedOutput()).isEmpty();
    }

    @Test
    void debugLevelShouldBeIncrementedAndDecremented() {
        LoggerFactory.setDebugLevel(1);

        LoggerFactory.incrementDebugLevel();
        assertThat(LoggerFactory.getDebugLevel()).isEqualTo(2);

        LoggerFactory.decrementDebugLevel();
        LoggerFactory.decrementDebugLevel();
        assertThat(LoggerFactory.getDebugLevel()).isEqualTo(0);
        assertThat(printedOutput()).contains("debug level: 2", "debug level: 0");
    }

    @Test
    void appWarningShouldBeLoggedOnlyOnce() {
        LoggerFactory.setShowAppWarning(true);
        final String message = uniqueMessage();

        logger.appWarning(message);
        logger.appWarning(message);

        assertThat(bufferLinesContaining(message)).containsExactly("WARN    : " + message);
    }

    @Test
    void appWarningWithExceptionShouldContainExceptionMessage() {
        LoggerFactory.setShowAppWarning(true);
        final String message = uniqueMessage();

        logger.appWarning(message, new IllegalStateException("broken pipe"));

        assertThat(bufferLinesContaining(message)).containsExactly("WARN    : " + message + ": broken pipe");
    }

    @Test
    void hiddenAppWarningShouldBeLoggedAsDebugMessage() {
        LoggerFactory.setShowAppWarning(false);
        LoggerFactory.setDebugLevel(0);
        final String message = uniqueMessage();

        logger.appWarning(message);

        assertThat(bufferLinesContaining(message)).singleElement()
                                                   .asString()
                                                   .startsWith("DEBUG   : ")
                                                   .endsWith("LoggerUnderTest: WARN    : " + message);
    }

    @Test
    void sshErrorShouldContainCommandClusterHostAndExitCode() {
        LoggerFactory.setShowAppWarning(true);
        when(host.getCluster()).thenReturn(cluster);
        when(cluster.getName()).thenReturn("cluster-a");
        when(host.getName()).thenReturn("node-1");
        final String command = uniqueMessage();

        logger.sshError(host, command, "permission denied", "stacktrace-here", 13);

        assertThat(LoggerFactory.getLogBuffer()).contains("'" + command + "' on host cluster-a / node-1\n",
                                                          " 13\npermission denied\nstacktrace-here");
    }

    @Test
    void sshErrorWithoutHostShouldNotMentionHost() {
        LoggerFactory.setShowAppWarning(true);
        final String command = uniqueMessage();

        logger.sshError(null, command, "answer", "", 1);

        assertThat(LoggerFactory.getLogBuffer()).contains("'" + command + "'\n");
    }

    @Test
    void appErrorShouldBePrintedWithBothMessagesAndExceptionOnlyOnce() {
        final String message = uniqueMessage();
        final Exception exception = new IllegalArgumentException("bad argument", new RuntimeException("root cause"));

        logger.appError(message, "details", exception);
        final String firstOutput = printedOutput();
        logger.appError(message, "details", exception);

        assertThat(firstOutput).contains("APPERROR: \nApplication error, switching to read-only mode.\n" + message,
                                         "=== error ===\ndetails\nbad argument",
                                         "caused by:\nroot cause");
        assertThat(printedOutput()).isEqualTo(firstOutput);
    }

    @Test
    void appErrorWithoutExceptionShouldPrintCurrentStackTrace() {
        final String message = uniqueMessage();

        logger.appError(message);

        assertThat(printedOutput()).contains(message, "java.lang.Throwable", LoggerTest.class.getName());
    }

    @Test
    void logBufferShouldKeepOnlyTheLatest200Messages() {
        final String prefix = uniqueMessage();
        for (int i = 0; i < 250; i++) {
            logger.info(prefix + '-' + i + '.');
        }

        final List<String> lines = Arrays.asList(LoggerFactory.getLogBuffer().split("\n"));

        assertThat(lines).hasSize(200);
        assertThat(lines.get(0)).isEqualTo("INFO    : " + prefix + "-50.");
        assertThat(lines.get(199)).isEqualTo("INFO    : " + prefix + "-249.");
    }

    private static String uniqueMessage() {
        return "msg-" + UUID.randomUUID();
    }

    private String printedOutput() {
        return capturedOut.toString(StandardCharsets.UTF_8);
    }

    private static List<String> bufferLinesContaining(final String text) {
        return Arrays.stream(LoggerFactory.getLogBuffer().split("\n")).filter(line -> line.contains(text)).collect(Collectors.toList());
    }
}
