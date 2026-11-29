package gr.aueb.dmst.elevators.central;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CentralController {
    private final CentralConfig config;
    private final int numberOfElevators;
    private final int numberOfFloors;
    private final DispatchAlgorithm dispatchAlgorithm;
    private final ElevatorClient elevatorClient;
    private HttpServer server;

    public CentralController(int elevators, int floors) {
        this(new CentralConfig(elevators, floors));
    }

    public CentralController(int elevators, int floors, int[] elevatorPorts) {
        this(CentralConfig.fromPorts(elevators, floors, elevatorPorts));
    }

    public CentralController(CentralConfig config) {
        this.config = Objects.requireNonNull(config, "config");
        numberOfElevators = config.getElevators();
        numberOfFloors = config.getFloors();
        dispatchAlgorithm = new DispatchAlgorithm(numberOfElevators, numberOfFloors);
        elevatorClient = new ElevatorClient(config);
    }

    public static void main(String[] args) {
        try {
            new CentralController(CentralConfig.fromArgs(args)).start();
        } catch (IllegalArgumentException e) {
            System.err.println("Configuration error: " + e.getMessage());
        } catch (IllegalStateException e) {
            System.err.println("Startup error: " + e.getMessage());
        }
    }

    public void start() {
        start(config.getPort());
    }

    public void start(int port) {
        CentralConfig.validateServerPort(port);
        if (server != null) {
            throw new IllegalStateException("Central server is already running");
        }
        HttpServer candidate = null;
        try {
            candidate = HttpServer.create(new InetSocketAddress(port), 0);
            candidate.createContext("/api/health", this::handleHealth);
            candidate.createContext("/api/requests", this::handleRequest);
            candidate.start();
            server = candidate;
            System.out.println("NEXUS Central Controller started");
            System.out.println("Elevators: " + numberOfElevators);
            System.out.println("Floors: " + numberOfFloors);
            System.out.println("Port: " + server.getAddress().getPort());
        } catch (IOException | RuntimeException e) {
            if (candidate != null) {
                candidate.stop(0);
            }
            throw new IllegalStateException("Failed to start server on port " + port, e);
        }
    }

    public int getPort() {
        if (server == null) {
            throw new IllegalStateException("Central server has not started");
        }
        return server.getAddress().getPort();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
            server = null;
        }
    }

    private void handleHealth(HttpExchange exchange)
            throws IOException {

        if (!"GET".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405,
                "{\"error\":\"Method not allowed\"}");
            return;
        }

        sendResponse(exchange, 200, "{\"status\":\"UP\"}");
    }

    private synchronized void handleRequest(HttpExchange exchange)
            throws IOException {

        if (!"POST".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405,
                "{\"error\":\"Method not allowed\"}");
            return;
        }

        String body = new String(
            exchange.getRequestBody().readAllBytes(),
            StandardCharsets.UTF_8
        );

        int originFloor;
        int destinationFloor;

        try {
            originFloor = readInteger(body, "originFloor");
            destinationFloor =
                readInteger(body, "destinationFloor");

        } catch (IllegalArgumentException e) {
            sendResponse(exchange, 400,
                "{\"error\":\"Invalid request data\"}");
            return;
        }

        if (originFloor < 1 || originFloor > numberOfFloors
                || destinationFloor < 1
                || destinationFloor > numberOfFloors) {

            sendResponse(exchange, 400,
                "{\"error\":\"Invalid floor\"}");
            return;
        }

        if (originFloor == destinationFloor) {
            sendResponse(exchange, 400,
                "{\"error\":\"Origin and destination must differ\"}");
            return;
        }

        // Refresh positions of reachable, idle elevators.
        boolean[] available = refreshElevatorPositions();

        String assignedElevator;

        try {
            assignedElevator =
                dispatchAlgorithm.assignElevator(
                    originFloor, available
                );
        } catch (IllegalStateException e) {
            sendResponse(exchange, 503,
                "{\"error\":\"No available elevators\"}");
            return;
        }

        char elevatorId = assignedElevator.charAt(0);

        // First pick up the passenger.
        boolean pickupSuccess =
            elevatorClient.move(elevatorId, originFloor);

        if (!pickupSuccess) {
            sendResponse(exchange, 502,
                "{\"error\":\"Elevator pickup failed\"}");
            return;
        }

        dispatchAlgorithm.updateElevatorFloor(
            elevatorId, originFloor
        );

        // Then travel to the requested destination.
        boolean destinationSuccess =
            elevatorClient.move(elevatorId, destinationFloor);

        if (!destinationSuccess) {
            sendResponse(exchange, 502,
                "{\"error\":\"Elevator destination move failed\"}");
            return;
        }

        dispatchAlgorithm.updateElevatorFloor(
            elevatorId, destinationFloor
        );

        String response = String.format(
            "{\"assignedElevator\":\"%s\","
            + "\"originFloor\":%d,"
            + "\"destinationFloor\":%d,"
            + "\"result\":\"ARRIVED\"}",
            assignedElevator,
            originFloor,
            destinationFloor
        );

        System.out.println(
            "Request " + originFloor + " -> "
            + destinationFloor
            + " | Elevator " + assignedElevator
            + " | ARRIVED"
        );

        sendResponse(exchange, 200, response);
    }

    private boolean[] refreshElevatorPositions() {
        boolean[] available = new boolean[numberOfElevators];
        for (int i = 0; i < numberOfElevators; i++) {
            char id = (char) ('A' + i);
            OptionalInt floor = elevatorClient.getIdleFloor(id);
            if (Thread.currentThread().isInterrupted()) {
                break;
            }
            if (floor.isPresent()) {
                dispatchAlgorithm.updateElevatorFloor(id, floor.getAsInt());
                available[i] = true;
            }
        }
        return available;
    }

    private static int readInteger(String json, String field) {
        Pattern pattern = Pattern.compile(
            "\"" + field + "\"\\s*:\\s*(-?\\d+)"
        );

        Matcher matcher = pattern.matcher(json);

        if (!matcher.find()) {
            throw new IllegalArgumentException(
                "Missing integer: " + field
            );
        }

        return Integer.parseInt(matcher.group(1));
    }

    private static void sendResponse(
            HttpExchange exchange,
            int status,
            String response) throws IOException {

        byte[] bytes =
            response.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
            "Content-Type",
            "application/json; charset=UTF-8"
        );

        exchange.sendResponseHeaders(status, bytes.length);

        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
