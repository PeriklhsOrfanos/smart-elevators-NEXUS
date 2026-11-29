package gr.aueb.dmst.elevators.central;

import org.junit.jupiter.api.Test;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CentralControllerTest {
    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void supportsEphemeralConfiguredPortStopAndRestart() throws Exception {
        CentralConfig defaults = new CentralConfig(2, 10);
        CentralController central = new CentralController(new CentralConfig(2, 10, 0,
            defaults.getEndpoints(), defaults.getConnectTimeout(), defaults.getStatusTimeout(), defaults.getMovementTimeout()));
        assertThrows(IllegalStateException.class, central::getPort);
        assertThrows(IllegalArgumentException.class, () -> central.start(-1));
        assertThrows(IllegalArgumentException.class, () -> central.start(65536));
        central.stop();
        try {
            central.start();
            assertTrue(central.getPort() > 0);
            assertThrows(IllegalStateException.class, () -> central.start(0));
            assertEquals("{\"status\":\"UP\"}", send(central, "/api/health", "GET", "").body());
            central.stop();
            central.stop();
            assertThrows(IllegalStateException.class, central::getPort);
            central.start(0);
            assertEquals(200, send(central, "/api/health", "GET", "").statusCode());
        } finally {
            central.stop();
        }
    }

    @Test
    void reportsBindFailureAndAllowsSubsequentStartup() throws Exception {
        CentralController central = new CentralController(2, 10);
        try {
            try (ServerSocket occupied = new ServerSocket(0)) {
                assertThrows(IllegalStateException.class, () -> central.start(occupied.getLocalPort()));
                assertThrows(IllegalStateException.class, central::getPort);
            }
            central.start(0);
            assertTrue(central.getPort() > 0);
        } finally {
            central.stop();
        }
    }

    @Test
    void preservesHealthMethodsAndPassengerValidation() throws Exception {
        CentralController central = new CentralController(2, 10);
        central.start(0);
        try {
            assertEquals(405, send(central, "/api/health", "POST", "").statusCode());
            assertEquals(405, send(central, "/api/requests", "GET", "").statusCode());
            assertError(central, "{}", 400, "Invalid request data");
            assertError(central, "{\"originFloor\":0,\"destinationFloor\":3}", 400, "Invalid floor");
            assertError(central, "{\"originFloor\":3,\"destinationFloor\":3}", 400, "Origin and destination must differ");
        } finally {
            central.stop();
        }
    }

    @Test
    void preservesSequentialPickupDestinationAndArrivalResponse() throws Exception {
        try (StubElevator a = new StubElevator('A'); StubElevator b = new StubElevator('B')) {
            CentralController central = central(a, b);
            central.start(0);
            try {
                HttpResponse<String> response = send(central, "/api/requests", "POST", passenger());
                assertEquals(200, response.statusCode());
                assertEquals("{\"assignedElevator\":\"A\",\"originFloor\":2,\"destinationFloor\":7,\"result\":\"ARRIVED\"}", response.body());
                assertEquals("application/json; charset=UTF-8", response.headers().firstValue("Content-Type").orElseThrow());
                assertEquals(List.of("GET /api/elevator/status", "POST /api/elevator/move text/plain 2", "POST /api/elevator/move text/plain 7"), a.requests);
                assertEquals(List.of("GET /api/elevator/status"), b.requests);
            } finally {
                central.stop();
            }
        }
    }

    @Test
    void preserves503AndBoth502FailurePaths() throws Exception {
        try (StubElevator a = new StubElevator('A'); StubElevator b = new StubElevator('B')) {
            CentralController central = central(a, b);
            central.start(0);
            try {
                a.statusBody = "{}";
                b.statusCode = 503;
                assertError(central, passenger(), 503, "No available elevators");
                a.statusBody = "{\"elevator\":\"A\",\"currentFloor\":1,\"status\":\"IDLE\"}";
                a.movementCode = 500;
                assertError(central, passenger(), 502, "Elevator pickup failed");
                a.movementCode = 200;
                a.movementBody = floor -> "{\"result\":\"ARRIVED\",\"floor\":" + (floor == 7 ? 6 : floor) + "}";
                assertError(central, passenger(), 502, "Elevator destination move failed");
            } finally {
                central.stop();
            }
        }
    }

    private CentralController central(StubElevator a, StubElevator b) {
        return new CentralController(new CentralConfig(2, 10, 0, List.of(a.endpoint(), b.endpoint()),
            Duration.ofSeconds(2), Duration.ofSeconds(2), Duration.ofSeconds(3)));
    }

    private String passenger() { return "{\"originFloor\":2,\"destinationFloor\":7}"; }

    private void assertError(CentralController central, String body, int status, String message) throws Exception {
        HttpResponse<String> response = send(central, "/api/requests", "POST", body);
        assertEquals(status, response.statusCode());
        assertEquals("{\"error\":\"" + message + "\"}", response.body());
    }

    private HttpResponse<String> send(CentralController central, String path, String method, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("http://localhost:" + central.getPort() + path))
            .timeout(Duration.ofSeconds(10))
            .method(method, HttpRequest.BodyPublishers.ofString(body)).build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
