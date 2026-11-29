package gr.aueb.dmst.elevators.central;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class ElevatorClientTest {
    @Test
    void usesExistingMethodsPathsAndPlainTextMovement() throws Exception {
        try (StubElevator elevator = new StubElevator('A')) {
            ElevatorClient client = client(elevator.endpoint());
            assertEquals(1, client.getIdleFloor('A').orElseThrow());
            assertTrue(client.move('A', 7));
            assertEquals(List.of("GET /api/elevator/status", "POST /api/elevator/move text/plain 7"), elevator.requests);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "not-json", "{\"elevator\":\"B\",\"currentFloor\":1,\"status\":\"IDLE\"}",
        "{\"elevator\":\"A\",\"currentFloor\":0,\"status\":\"IDLE\"}",
        "{\"elevator\":\"A\",\"currentFloor\":11,\"status\":\"IDLE\"}",
        "{\"elevator\":\"A\",\"currentFloor\":1,\"status\":\"MOVING_UP\"}",
        "{\"elevator\":\"A\",\"currentFloor\":1.5,\"status\":\"IDLE\"}",
        "{\"elevator\":\"A\",\"currentFloor\":999999999999,\"status\":\"IDLE\"}"})
    void excludesInvalidOrBusyElevators(String body) throws Exception {
        try (StubElevator elevator = new StubElevator('A')) {
            elevator.statusBody = body;
            assertTrue(client(elevator.endpoint()).getIdleFloor('A').isEmpty());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "not-json", "{\"result\":\"FAILED\",\"floor\":7}",
        "{\"result\":\"ARRIVED\",\"floor\":6}", "{\"result\":\"ARRIVED\",\"floor\":7.5}"})
    void rejectsInvalidMovementAcknowledgements(String body) throws Exception {
        try (StubElevator elevator = new StubElevator('A')) {
            elevator.movementBody = floor -> body;
            assertFalse(client(elevator.endpoint()).move('A', 7));
        }
    }

    @Test
    void handlesHttpErrorsAndConnectionFailure() throws Exception {
        URI stoppedEndpoint;
        try (StubElevator elevator = new StubElevator('A')) {
            stoppedEndpoint = elevator.endpoint();
            elevator.statusCode = 503;
            elevator.movementCode = 500;
            ElevatorClient client = client(stoppedEndpoint);
            assertTrue(client.getIdleFloor('A').isEmpty());
            assertFalse(client.move('A', 7));
        }
        ElevatorClient client = client(stoppedEndpoint);
        assertTrue(client.getIdleFloor('A').isEmpty());
        assertFalse(client.move('A', 7));
    }

    @Test
    void validatesIdentifiersAndDestinationBeforeSending() throws Exception {
        try (StubElevator elevator = new StubElevator('A')) {
            ElevatorClient client = client(elevator.endpoint());
            assertThrows(IllegalArgumentException.class, () -> client.getIdleFloor('@'));
            assertThrows(IllegalArgumentException.class, () -> client.getIdleFloor('C'));
            assertThrows(IllegalArgumentException.class, () -> client.move('Z', 7));
            assertThrows(IllegalArgumentException.class, () -> client.move('A', 0));
            assertThrows(IllegalArgumentException.class, () -> client.move('A', 11));
            assertTrue(elevator.requests.isEmpty());
        }
    }

    @Test
    void preservesInterruptionAndDoesNotSendCommands() throws Exception {
        try (StubElevator elevator = new StubElevator('A')) {
            ElevatorClient client = client(elevator.endpoint());
            try {
                Thread.currentThread().interrupt();
                assertTrue(client.getIdleFloor('A').isEmpty());
                assertFalse(client.move('A', 7));
                assertTrue(Thread.currentThread().isInterrupted());
                assertTrue(elevator.requests.isEmpty());
            } finally {
                Thread.interrupted();
            }
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void appliesConfiguredStatusAndMovementTimeouts(boolean movement) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch entered = new CountDownLatch(1);
        server.createContext("/", exchange -> {
            try (exchange) {
                entered.countDown();
                try {
                    release.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        });
        server.start();
        try {
            URI endpoint = URI.create("http://localhost:" + server.getAddress().getPort());
            CentralConfig config = new CentralConfig(2, 10, 0,
                List.of(endpoint, URI.create("http://localhost:1")),
                Duration.ofSeconds(2), Duration.ofMillis(300), Duration.ofMillis(300));
            ElevatorClient client = new ElevatorClient(config);
            if (movement) {
                assertFalse(client.move('A', 7));
            } else {
                assertTrue(client.getIdleFloor('A').isEmpty());
            }
            assertTrue(entered.await(2, TimeUnit.SECONDS), "Request should reach the delayed server");
            assertFalse(Thread.currentThread().isInterrupted());
        } finally {
            release.countDown();
            server.stop(0);
        }
    }

    private ElevatorClient client(URI endpoint) {
        return new ElevatorClient(new CentralConfig(2, 10, 0,
            List.of(endpoint, URI.create("http://localhost:1")),
            Duration.ofSeconds(2), Duration.ofSeconds(2), Duration.ofSeconds(3)));
    }
}
