
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
package gr.aueb.dmst.elevators.elevator;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ElevatorControllerTest {

    @Test
    void createsValidElevator() {
        assertDoesNotThrow(
            () -> new ElevatorController('A', 1, 10)
        );
    }

    @Test
    void rejectsInvalidElevatorId() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new ElevatorController('Z', 1, 10)
        );
    }

    @Test
    void rejectsFloorBelowMinimum() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new ElevatorController('A', 0, 10)
        );
    }

    @Test
    void rejectsFloorAboveMaximum() {
        assertThrows(
            IllegalArgumentException.class,
            () -> new ElevatorController('B', 15, 10)
        );
    }
    @Test
    void maintainsQueueOrderAndStateTransitions() {
        ElevatorController elevator = new ElevatorController('A', 1, 10);

        assertEquals("IDLE", elevator.getStatus());
        assertTrue(elevator.getNextStops().isEmpty());

        assertTrue(elevator.addStop(5));
        assertTrue(elevator.addStop(2));
        assertFalse(elevator.addStop(5));
        assertTrue(elevator.addStop(8));

        assertEquals(List.of(5, 2, 8), elevator.getNextStops());
        assertEquals("MOVING_UP", elevator.getStatus());

        assertTrue(elevator.processNextStop());
        assertEquals(5, elevator.getCurrentFloor());
        assertEquals(List.of(2, 8), elevator.getNextStops());
        assertEquals("MOVING_DOWN", elevator.getStatus());

        assertTrue(elevator.processNextStop());
        assertEquals(2, elevator.getCurrentFloor());
        assertEquals(List.of(8), elevator.getNextStops());
        assertEquals("MOVING_UP", elevator.getStatus());

        assertTrue(elevator.processNextStop());
        assertEquals(8, elevator.getCurrentFloor());
        assertTrue(elevator.getNextStops().isEmpty());
        assertEquals("IDLE", elevator.getStatus());

        assertFalse(elevator.processNextStop());
        assertEquals("IDLE", elevator.getStatus());
    }

    @Test
    void rejectsInvalidStopRequests() {
        ElevatorController elevator = new ElevatorController('A', 1, 10);

        assertThrows(IllegalArgumentException.class, () -> elevator.addStop(0));
        assertThrows(IllegalArgumentException.class, () -> elevator.addStop(-3));
        assertThrows(IllegalArgumentException.class, () -> elevator.addStop(11));

        assertTrue(elevator.getNextStops().isEmpty());
        assertEquals("IDLE", elevator.getStatus());
    }

    @Test
    void exposesNextStopsAndRejectsInvalidHttpRequests() throws Exception {
        ElevatorController elevator = new ElevatorController('B', 2, 10);
        elevator.start(0);

        try {
            HttpClient client = HttpClient.newHttpClient();
            String baseUrl = "http://localhost:" + elevator.getPort();

            elevator.addStop(4);
            elevator.addStop(7);

            HttpRequest statusReq = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/elevator/status"))
                .GET()
                .build();

            HttpResponse<String> statusBefore =
                client.send(statusReq, HttpResponse.BodyHandlers.ofString());

            assertEquals(200, statusBefore.statusCode());
            assertTrue(statusBefore.body().contains("\"status\":\"MOVING_UP\""));
            assertTrue(statusBefore.body().contains("\"nextStops\":[4,7]"));

            HttpRequest outOfRangeReq = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/elevator/move"))
                .POST(HttpRequest.BodyPublishers.ofString("99"))
                .build();

            HttpResponse<String> outOfRangeResp =
                client.send(outOfRangeReq, HttpResponse.BodyHandlers.ofString());
            assertEquals(400, outOfRangeResp.statusCode());
            assertTrue(outOfRangeResp.body().contains("Floor out of range"));

            HttpRequest invalidBodyReq = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/api/elevator/move"))
                .POST(HttpRequest.BodyPublishers.ofString("abc"))
                .build();

            HttpResponse<String> invalidBodyResp =
                client.send(invalidBodyReq, HttpResponse.BodyHandlers.ofString());
            assertEquals(400, invalidBodyResp.statusCode());
            assertTrue(invalidBodyResp.body().contains("Invalid destination"));

            assertEquals(List.of(4, 7), elevator.getNextStops());

            elevator.processAllPendingStops();

            HttpResponse<String> statusAfter =
                client.send(statusReq, HttpResponse.BodyHandlers.ofString());

            assertEquals(200, statusAfter.statusCode());
            assertTrue(statusAfter.body().contains("\"currentFloor\":7"));
            assertTrue(statusAfter.body().contains("\"status\":\"IDLE\""));
            assertTrue(statusAfter.body().contains("\"nextStops\":[]"));
        } finally {
            elevator.stop();
        }
    }
}
