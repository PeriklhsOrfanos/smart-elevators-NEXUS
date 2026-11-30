package gr.aueb.dmst.elevators.central;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.time.Duration;
import java.util.Optional;

/** HTTP communication using the existing NEXUS elevator wire formats. */
public final class ElevatorClient {
    private final CentralConfig config;
    private final HttpClient client;
    private record ElevatorStatus(int floor, String state) {
}

    public ElevatorClient(CentralConfig config) {
        this.config = Objects.requireNonNull(config, "config");
        this.client = HttpClient.newBuilder()
            .connectTimeout(config.getConnectTimeout())
            .build();
    }

    /** An absent value means unreachable, busy, or invalid status. */
    public OptionalInt getIdleFloor(char id) {
    Optional<ElevatorStatus> response =
        readStatus(id, config.getStatusTimeout());

    if (response.isEmpty()) {
        return OptionalInt.empty();
    }

    ElevatorStatus elevator = response.get();

    if (!"IDLE".equals(elevator.state())) {
        return OptionalInt.empty();
    }

    return OptionalInt.of(elevator.floor());
}

    private Optional<ElevatorStatus> readStatus(
        char id,
        Duration timeout) {

    int index = elevatorIndex(id);

    if (Thread.currentThread().isInterrupted()) {
        return Optional.empty();
    }

    try {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(
                config.getEndpoints()
                    .get(index)
                    .resolve("/api/elevator/status")
            )
            .timeout(timeout)
            .GET()
            .build();

        HttpResponse<String> response = client.send(
            request,
            HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 200) {
            return Optional.empty();
        }

        String body = response.body();
        String reportedId = readString(body, "elevator");
        int floor = readInteger(body, "currentFloor");
        String state = readString(body, "status");

        boolean knownState =
            "IDLE".equals(state)
            || "MOVING_UP".equals(state)
            || "MOVING_DOWN".equals(state)
            || "STOPPED".equals(state);

        if (!reportedId.equals(String.valueOf(id))
                || !validFloor(floor)
                || !knownState) {
            return Optional.empty();
        }

        return Optional.of(
            new ElevatorStatus(floor, state)
        );

    } catch (IOException | IllegalArgumentException e) {
        System.err.println(
            "Elevator " + id + " unavailable: "
            + e.getMessage()
        );
        return Optional.empty();

    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return Optional.empty();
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

    long startedAt = System.nanoTime();

    try {
        HttpRequest request = HttpRequest.newBuilder()
            .uri(
                config.getEndpoints()
                    .get(index)
                    .resolve("/api/elevator/move")
            )
            .timeout(shorter(
                config.getMovementTimeout(),
                config.getCompletionTimeout()
            ))
            .header("Content-Type", "text/plain")
            .POST(
                HttpRequest.BodyPublishers.ofString(
                    String.valueOf(destination)
                )
            )
            .build();

        HttpResponse<String> response = client.send(
            request,
            HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 200
                || remainingTime(startedAt).compareTo(Duration.ZERO) <= 0) {
            return false;
        }

        String body = response.body();
        String result = readString(body, "result");

        if ("ARRIVED".equals(result)) {
            // Compatibility with the original synchronous response.
            return readInteger(body, "floor") == destination;

        } else if ("MOVING".equals(result)) {
            if (readInteger(body, "destination") != destination) {
                return false;
            }

        } else if ("STOPPING".equals(result)) {
            if (readInteger(body, "floor") != destination) {
                return false;
            }

        } else {
            return false;
        }

        return waitForCompletion(id, destination, startedAt);

    } catch (IOException | IllegalArgumentException e) {
        System.err.println(
            "Movement error: " + e.getMessage()
        );
        return false;

    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        return false;
    }
}

private boolean waitForCompletion(
        char id,
        int destination,
        long startedAt) throws InterruptedException {

    while (!Thread.currentThread().isInterrupted()) {
        Duration remaining = remainingTime(startedAt);

        if (remaining.compareTo(Duration.ZERO) <= 0) {
            return false;
        }

        Optional<ElevatorStatus> response = readStatus(
            id,
            shorter(config.getStatusTimeout(), remaining)
        );

        if (response.isEmpty()) {
            return false;
        }

        remaining = remainingTime(startedAt);

        if (remaining.compareTo(Duration.ZERO) <= 0) {
            return false;
        }

        ElevatorStatus elevator = response.get();

        if ("IDLE".equals(elevator.state())) {
            return elevator.floor() == destination;
        }

        if ("STOPPED".equals(elevator.state())
                && elevator.floor() != destination) {
            return false;
        }

        Duration pause = shorter(
            config.getPollInterval(),
            remaining
        );

        Thread.sleep(
            pause.toMillis(),
            pause.toNanosPart() % 1_000_000
        );
    }

    return false;
}

private Duration remainingTime(long startedAt) {
    long elapsedNanos = System.nanoTime() - startedAt;

    return config.getCompletionTimeout()
        .minusNanos(elapsedNanos);
}

private static Duration shorter(
        Duration first,
        Duration second) {

    return first.compareTo(second) <= 0 ? first : second;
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
