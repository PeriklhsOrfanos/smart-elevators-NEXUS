package gr.aueb.dmst.elevators.elevator;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

public class ElevatorController {

    private final char elevatorId;
    private final int numberOfFloors;
    private final Deque<Integer> pendingStops;

    private int currentFloor;
    private String status;

    private HttpServer server;

    public ElevatorController(
            char elevatorId,
            int initialFloor,
            int numberOfFloors) {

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

        this.elevatorId = elevatorId;
        this.currentFloor = initialFloor;
        this.numberOfFloors = numberOfFloors;
        this.pendingStops = new ArrayDeque<>();
        this.status = "IDLE";
    }

    public static void main(String[] args) {

        if (args.length != 4) {
            System.out.println(
                "Usage: ElevatorController <ID> <floor> <floors> <port>"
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

            ElevatorController elevator =
                new ElevatorController(id, floor, floors);

            elevator.start(port);

        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    public void start(int port) {

        try {
            server = HttpServer.create(
                new InetSocketAddress(port), 0
            );

            server.
