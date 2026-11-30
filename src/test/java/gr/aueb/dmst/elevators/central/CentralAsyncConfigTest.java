package gr.aueb.dmst.elevators.central;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class CentralAsyncConfigTest {

    @Test
    void preservesDefaultsForExistingConstructors() {
        CentralConfig defaults = new CentralConfig(2, 10);

        assertEquals(
            Duration.ofMinutes(4),
            defaults.getCompletionTimeout()
        );
        assertEquals(
            Duration.ofMillis(100),
            defaults.getPollInterval()
        );

        CentralConfig legacy = new CentralConfig(
            2,
            10,
            0,
            defaults.getEndpoints(),
            Duration.ofSeconds(2),
            Duration.ofSeconds(2),
            Duration.ofSeconds(3)
        );

        assertEquals(
            defaults.getCompletionTimeout(),
            legacy.getCompletionTimeout()
        );
        assertEquals(
            defaults.getPollInterval(),
            legacy.getPollInterval()
        );
    }

    @Test
    void acceptsCustomCompletionTimeoutAndPollInterval() {
        CentralConfig config = configuration(
            Duration.ofSeconds(5),
            Duration.ofMillis(20)
        );

        assertEquals(
            Duration.ofSeconds(5),
            config.getCompletionTimeout()
        );
        assertEquals(
            Duration.ofMillis(20),
            config.getPollInterval()
        );

        // The HTTP request timeout remains a separate setting.
        assertEquals(
            Duration.ofSeconds(3),
            config.getMovementTimeout()
        );
    }

    @Test
    void rejectsInvalidCompletionTimeouts() {
        Duration[] invalidValues = {
            null,
            Duration.ZERO,
            Duration.ofMillis(-1)
        };

        for (Duration invalid : invalidValues) {
            assertThrows(
                IllegalArgumentException.class,
                () -> configuration(
                    invalid,
                    Duration.ofMillis(100)
                )
            );
        }
    }

    @Test
    void rejectsInvalidPollIntervals() {
        Duration[] invalidValues = {
            null,
            Duration.ZERO,
            Duration.ofMillis(-1)
        };

        for (Duration invalid : invalidValues) {
            assertThrows(
                IllegalArgumentException.class,
                () -> configuration(
                    Duration.ofSeconds(5),
                    invalid
                )
            );
        }
    }

    @Test
void parsesAsyncSettingsFromCommandLine() {
    CentralConfig config = CentralConfig.fromArgs(new String[]{
        "2",
        "10",
        "--movement-timeout-ms=750",
        "--completion-timeout-ms=5000",
        "--poll-interval-ms=20"
    });

    assertEquals(
        Duration.ofMillis(750),
        config.getMovementTimeout()
    );
    assertEquals(
        Duration.ofMillis(5000),
        config.getCompletionTimeout()
    );
    assertEquals(
        Duration.ofMillis(20),
        config.getPollInterval()
    );
}

@Test
void preservesAsyncCommandLineDefaults() {
    CentralConfig config = CentralConfig.fromArgs(new String[0]);

    assertEquals(
        Duration.ofMinutes(4),
        config.getCompletionTimeout()
    );
    assertEquals(
        Duration.ofMillis(100),
        config.getPollInterval()
    );
}

@Test
void rejectsInvalidAsyncCommandLineSettings() {
    String[] invalidOptions = {
        "--completion-timeout-ms=0",
        "--completion-timeout-ms=-1",
        "--completion-timeout-ms=abc",
        "--poll-interval-ms=0",
        "--poll-interval-ms=-1",
        "--poll-interval-ms=abc"
    };

    for (String option : invalidOptions) {
        assertThrows(
            IllegalArgumentException.class,
            () -> CentralConfig.fromArgs(new String[]{option})
        );
    }
}

    private CentralConfig configuration(
            Duration completionTimeout,
            Duration pollInterval) {

        CentralConfig defaults = new CentralConfig(2, 10);

        return new CentralConfig(
            2,
            10,
            0,
            defaults.getEndpoints(),
            Duration.ofSeconds(2),
            Duration.ofSeconds(2),
            Duration.ofSeconds(3),
            completionTimeout,
            pollInterval
        );
    }
}