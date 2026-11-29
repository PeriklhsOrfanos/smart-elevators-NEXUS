package gr.aueb.dmst.elevators.elevator;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ElevatorController {

    public static final long DEFAULT_TRAVEL_DURATION_MS = 1000L;
    public static final long DEFAULT_STOP_DURATION_MS = 2000L;

    private final char elevatorId;
    private final int numberOfFloors;
    private final long travelDurationPerFloorMs;
    private final long stopDurationMs;

    private int currentFloor;
    private String status;

    private HttpServer server;
    private ScheduledExecutorService scheduler;

    public ElevatorController(
            char elevatorId,
            int initialFloor,
            int numberOfFloors) {
        this(
            elevatorId,
            initialFloor,
            numberOfFloors,
            DEFAULT_TRAVEL_DURATION_MS,
            DEFAULT_STOP_DURATION_MS
        );
    }

    public ElevatorController(
            char elevatorId,
            int initialFloor,
            int numberOfFloors,
            long travelDurationPerFloorMs,
            long stopDurationMs) {

        if (elevatorId < 'A' || elevatorId > 'T') {
            throw new IllegalArgumentException(
                "Elevator ID must be between A and T"
            );
        }

        if (numberOfFloors < 3 || numberOfFloors > 200) {
            throw new IllegalArgumentException(
                "Invalid number of floors"
            );
        }

        if (initialFloor < 1 || initialFloor > numberOfFloors) {
            throw new IllegalArgumentException(
                "Invalid initial floor"
            );
        }

        if (travelDurationPerFloorMs < 0 || stopDurationMs < 0) {
            throw new IllegalArgumentException(
                "Durations must be non-negative"
            );
        }

        this.elevatorId = elevatorId;
        this.currentFloor = initialFloor;
        this.numberOfFloors = numberOfFloors;
        this.travelDurationPerFloorMs = travelDurationPerFloorMs;
        this.stopDurationMs = stopDurationMs;
        this.status = "IDLE";
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
    }

    public static void main(String[] args) {

        if (args.length != 4 && args.length != 6) {
            System.out.println(
                "Usage: ElevatorController <ID> <floor> <floors> <port> [<travelMs> <stopMs>]"
            );
            return;
        }

        try {
            if (args[0].length() != 1) {
                throw new IllegalArgumentException("Invalid elevator ID");
            }

            char id = args[0].charAt(0);
            int floor = Integer.parseInt(args[1]);
            int floors = Integer.parseInt(args[2]);
            int port = Integer.parseInt(args[3]);

            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("Invalid port");
            }

            long travelMs = args.length == 6
                ? Long.parseLong(args[4])
                : DEFAULT_TRAVEL_DURATION_MS;
            long stopMs = args.length == 6
                ? Long.parseLong(args[5])
                : DEFAULT_STOP_DURATION_MS;

            ElevatorController elevator =
                new ElevatorController(id, floor, floors, travelMs, stopMs);

            elevator.start(port);

        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    public void start(int port) {

        try {
            if (scheduler == null || scheduler.isShutdown()) {
                scheduler = Executors.newSingleThreadScheduledExecutor();
            }

            server = HttpServer.create(
                new InetSocketAddress(port), 0
            );

            server.createContext(
                "/api/elevator/status", this::handleStatus
            );

            server.createContext(
                "/api/elevator/move", this::handleMove
            );

            server.start();

            System.out.println("NEXUS Elevator " + elevatorId);
            System.out.println("Initial floor: " + currentFloor);
            System.out.println("Server port: " + port);

        } catch (IOException e) {
            System.err.println(
                "Server error: " + e.getMessage()
            );
        }
    }

    public int getPort() {
        if (server == null) {
            throw new IllegalStateException(
                "Elevator server has not started"
            );
        }

        return server.getAddress().getPort();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
    }

    public synchronized int getCurrentFloor() {
        return currentFloor;
    }

    public synchronized String getStatus() {
        return status;
    }

    public long getTravelDurationPerFloorMs() {
        return travelDurationPerFloorMs;
    }

    public long getStopDurationMs() {
        return stopDurationMs;
    }

    private synchronized void handleStatus(HttpExchange exchange)
            throws IOException {

        if (!"GET".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405,
                "{\"error\":\"Method not allowed\"}");
            return;
        }

        String response = String.format(
            "{\"elevator\":\"%s\",\"currentFloor\":%d,\"status\":\"%s\"}",
            elevatorId, currentFloor, status
        );

        sendResponse(exchange, 200, response);
    }

    private synchronized void handleMove(HttpExchange exchange)
            throws IOException {

        if (!"POST".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405,
                "{\"error\":\"Method not allowed\"}");
            return;
        }

        String body = new String(
            exchange.getRequestBody().readAllBytes(),
            StandardCharsets.UTF_8
        ).trim();

        int destination;

        try {
            destination = Integer.parseInt(body);
        } catch (NumberFormatException e) {
            sendResponse(exchange, 400,
                "{\"error\":\"Invalid destination\"}");
            return;
        }

        if (destination < 1 || destination > numberOfFloors) {
            sendResponse(exchange, 400,
                "{\"error\":\"Floor out of range\"}");
            return;
        }

        if (!"IDLE".equals(status)) {
            sendResponse(exchange, 409,
                "{\"error\":\"Elevator is currently busy\"}");
            return;
        }

        if (destination == currentFloor) {
            status = "STOPPED";
            scheduleStopCompletion();
            sendResponse(exchange, 200,
                "{\"result\":\"STOPPING\",\"floor\":" + currentFloor + "}");
            return;
        }

        int direction = destination > currentFloor ? 1 : -1;
        status = direction > 0 ? "MOVING_UP" : "MOVING_DOWN";

        System.out.println(
            "Elevator " + elevatorId + ": "
            + currentFloor + " -> " + destination
        );

        scheduleNextStep(destination, direction);

        sendResponse(exchange, 200,
            "{\"result\":\"MOVING\",\"destination\":" + destination + "}");
    }

    private void scheduleNextStep(int destination, int direction) {
        scheduler.schedule(() -> {
            synchronized (this) {
                currentFloor += direction;
                if (currentFloor == destination) {
                    status = "STOPPED";
                    scheduleStopCompletion();
                } else {
                    scheduleNextStep(destination, direction);
                }
            }
        }, travelDurationPerFloorMs, TimeUnit.MILLISECONDS);
    }

    private void scheduleStopCompletion() {
        scheduler.schedule(() -> {
            synchronized (this) {
                status = "IDLE";
            }
        }, stopDurationMs, TimeUnit.MILLISECONDS);
    }

    private void sendResponse(
            HttpExchange exchange,
            int code,
            String response) throws IOException {

        byte[] bytes =
            response.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
            "Content-Type",
            "application/json; charset=UTF-8"
        );

        exchange.sendResponseHeaders(code, bytes.length);

        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}