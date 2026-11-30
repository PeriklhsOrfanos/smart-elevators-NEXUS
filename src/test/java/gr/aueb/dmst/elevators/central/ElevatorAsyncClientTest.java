package gr.aueb.dmst.elevators.central;

import gr.aueb.dmst.elevators.elevator.ElevatorController;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ElevatorAsyncClientTest {

    @Test
    void waitsForCompletionBeforeNextMove() throws Exception {
        ElevatorController elevator =
            new ElevatorController('A', 1, 10, 40, 80);

        try {
            elevator.start(0);

            ElevatorClient client = client(
                elevator.getPort(),
                Duration.ofSeconds(3)
            );

            assertTrue(client.move('A', 4));
            assertEquals(4, elevator.getCurrentFloor());
            assertEquals("IDLE", elevator.getStatus());

            // The next command must be accepted after the stop.
            assertTrue(client.move('A', 2));
            assertEquals(2, elevator.getCurrentFloor());
            assertEquals("IDLE", elevator.getStatus());

        } finally {
            elevator.stop();
        }
    }

    @Test
    void waitsForSameFloorStop() throws Exception {
        ElevatorController elevator =
            new ElevatorController('A', 3, 10, 40, 80);

        try {
            elevator.start(0);

            ElevatorClient client = client(
                elevator.getPort(),
                Duration.ofSeconds(3)
            );

            assertTrue(client.move('A', 3));
            assertEquals(3, elevator.getCurrentFloor());
            assertEquals("IDLE", elevator.getStatus());

        } finally {
            elevator.stop();
        }
    }

    @Test
    void expiresWhenElevatorNeverBecomesIdle() throws Exception {
        try (StubElevator elevator = new StubElevator('A')) {
            elevator.movementBody = destination ->
                "{\"result\":\"MOVING\",\"destination\":"
                + destination + "}";

            elevator.statusBody =
                "{\"elevator\":\"A\","
                + "\"currentFloor\":2,"
                + "\"status\":\"MOVING_UP\"}";

            ElevatorClient client = client(
                elevator.endpoint().getPort(),
                Duration.ofMillis(500)
            );

            assertTimeoutPreemptively(
                Duration.ofSeconds(3),
                () -> assertFalse(client.move('A', 7))
            );

            assertTrue(
                elevator.requests.contains(
                    "GET /api/elevator/status"
                ),
                "The client should check movement status"
            );
        }
    }

    @Test
    void rejectsIdleAtWrongFloor() throws Exception {
        try (StubElevator elevator = new StubElevator('A')) {
            elevator.movementBody = destination ->
                "{\"result\":\"MOVING\",\"destination\":"
                + destination + "}";

            // The stub reports IDLE at floor 1, not destination 7.
            ElevatorClient client = client(
                elevator.endpoint().getPort(),
                Duration.ofSeconds(3)
            );

            assertFalse(client.move('A', 7));
        }
    }

    @Test
    void rejectsWrongMovingDestination() throws Exception {
        try (StubElevator elevator = new StubElevator('A')) {
            elevator.movementBody = destination ->
                "{\"result\":\"MOVING\",\"destination\":8}";

            elevator.statusBody =
                "{\"elevator\":\"A\","
                + "\"currentFloor\":7,"
                + "\"status\":\"IDLE\"}";

            ElevatorClient client = client(
                elevator.endpoint().getPort(),
                Duration.ofSeconds(3)
            );

            assertFalse(client.move('A', 7));

            // Reject the acknowledgement before polling status.
            assertEquals(1, elevator.requests.size());
        }
    }

    @Test
    void rejectsWrongStoppingFloor() throws Exception {
        try (StubElevator elevator = new StubElevator('A')) {
            elevator.movementBody = destination ->
                "{\"result\":\"STOPPING\",\"floor\":6}";

            elevator.statusBody =
                "{\"elevator\":\"A\","
                + "\"currentFloor\":7,"
                + "\"status\":\"IDLE\"}";

            ElevatorClient client = client(
                elevator.endpoint().getPort(),
                Duration.ofSeconds(3)
            );

            assertFalse(client.move('A', 7));
            assertEquals(1, elevator.requests.size());
        }
    }

    private ElevatorClient client(
            int elevatorPort,
            Duration completionTimeout) {

        CentralConfig config = new CentralConfig(
            2,
            10,
            0,
            List.of(
                URI.create("http://localhost:" + elevatorPort),
                URI.create("http://localhost:1")
            ),
            Duration.ofSeconds(1),
            Duration.ofSeconds(1),
            Duration.ofSeconds(1),
            completionTimeout,
            Duration.ofMillis(10)
        );

        return new ElevatorClient(config);
    }
}