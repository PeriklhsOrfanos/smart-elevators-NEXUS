package gr.aueb.dmst.elevators.central;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** HTTP communication using the existing NEXUS elevator wire formats. */
public final class ElevatorClient {
    private final CentralConfig config;
    private final HttpClient client;

    public ElevatorClient(CentralConfig config) {
        this.config = Objects.requireNonNull(config, "config");
        this.client = HttpClient.newBuilder()
            .connectTimeout(config.getConnectTimeout())
            .build();
    }

    /** An absent value means unreachable, busy, or invalid status. */
    public OptionalInt getIdleFloor(char id) {
        int index = elevatorIndex(id);
        if (Thread.currentThread().isInterrupted()) {
            return OptionalInt.empty();
        }
        HttpRequest request = HttpRequest.newBuilder()
            .uri(config.getEndpoints().get(index).resolve("/api/elevator/status"))
            .timeout(config.getStatusTimeout())
            .GET()
            .build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return OptionalInt.empty();
            }
            String body = response.body();
            String reportedId = readString(body, "elevator");
            int floor = readInteger(body, "currentFloor");
            String status = readString(body, "status");
            if (!reportedId.equals(String.valueOf(id)) || !validFloor(floor) || !status.equals("IDLE")) {
                return OptionalInt.empty();
            }
            return OptionalInt.of(floor);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Elevator " + id + " unavailable: " + e.getMessage());
            return OptionalInt.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return OptionalInt.empty();
        }
    }

    public boolean move(char id, int destination) {
        int index = elevatorIndex(id);
        if (!validFloor(destination)) {
            throw new IllegalArgumentException("Invalid destination floor");
        }
        if (Thread.currentThread().isInterrupted()) {
            return false;
        }
        HttpRequest request = HttpRequest.newBuilder()
            .uri(config.getEndpoints().get(index).resolve("/api/elevator/move"))
            .timeout(config.getMovementTimeout())
            .header("Content-Type", "text/plain")
            .POST(HttpRequest.BodyPublishers.ofString(String.valueOf(destination)))
            .build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200
                && "ARRIVED".equals(readString(response.body(), "result"))
                && readInteger(response.body(), "floor") == destination;
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Movement error: " + e.getMessage());
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private int elevatorIndex(char id) {
        int index = id - 'A';
        if (index < 0 || index >= config.getElevators()) {
            throw new IllegalArgumentException("Invalid elevator ID");
        }
        return index;
    }

    private boolean validFloor(int floor) {
        return floor >= 1 && floor <= config.getFloors();
    }

    private static int readInteger(String json, String field) {
        Matcher matcher = Pattern.compile("\"" + field + "\"\\s*:\\s*(-?\\d+)\\s*(?=[,}])").matcher(json);
        if (!matcher.find()) {
            throw new IllegalArgumentException("Missing integer: " + field);
        }
        return Integer.parseInt(matcher.group(1));
    }

    private static String readString(String json, String field) {
        Matcher matcher = Pattern.compile("\"" + field + "\"\\s*:\\s*\"([^\"]+)\"\\s*(?=[,}])").matcher(json);
        if (!matcher.find()) {
            throw new IllegalArgumentException("Missing string: " + field);
        }
        return matcher.group(1);
    }
}
