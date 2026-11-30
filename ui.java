import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.Scanner;

public class ui {

    private static final int MIN_FLOOR = 1;
    private static final int MAX_FLOOR = 200;

    private static volatile int currentFloor;
    private static volatile int destinationFloor;
    private static volatile String state = "IDLE";

    private static final long TRAVEL_TIME_PER_FLOOR = 1000;
    private static final long STOP_TIME = 3000;

    public static void main(String[] args) throws IOException {

        int installationFloor = 1;

        if (args.length > 0) {
            installationFloor = Integer.parseInt(args[0]);
        }

        if (installationFloor < MIN_FLOOR
                || installationFloor > MAX_FLOOR) {

            System.out.println(
                    "Installation floor must be between 1 and 200."
            );
            return;
        }

        currentFloor = installationFloor;
        destinationFloor = installationFloor;

        char elevatorLetter = 'A';

        System.out.println("================================");
        System.out.println("      NEXUS SMART ELEVATOR");
        System.out.println("================================");
        System.out.println("Elevator ID: " + elevatorLetter);
        System.out.println("Installation floor: "
                + installationFloor);
        System.out.println("Travel time per floor: "
                + (TRAVEL_TIME_PER_FLOOR / 1000)
                + " sec");
        System.out.println("Stop duration: "
                + (STOP_TIME / 1000)
                + " sec");
        System.out.println(
                "REST API: http://localhost:8080/api/elevator"
        );
        System.out.println("================================");

        HttpServer server =
                HttpServer.create(
                        new InetSocketAddress(8080),
                        0
                );

        server.createContext(
                "/api/elevator",
                new ElevatorHandler(elevatorLetter)
        );

        server.setExecutor(null);
        server.start();

        System.out.println(
                "REST Server started on port 8080."
        );

        Scanner scanner = new Scanner(System.in);

        while (true) {

            System.out.print(
                    "\nEnter destination floor (1-200) or 0 to exit: "
            );

            if (!scanner.hasNextInt()) {
                scanner.next();
                System.out.println(
                        "Please enter a valid number."
                );
                continue;
            }

            int requestedFloor = scanner.nextInt();

            if (requestedFloor == 0) {
                System.out.println("Shutting down...");
                server.stop(0);
                break;
            }

            if (requestedFloor < MIN_FLOOR
                    || requestedFloor > MAX_FLOOR) {

                System.out.println(
                        "Floor must be between 1 and 200."
                );
                continue;
            }

            if (requestedFloor == currentFloor) {

                System.out.println(
                        "Elevator already on floor "
                                + currentFloor
                );
                continue;
            }

            if (!state.equals("IDLE")) {

                System.out.println(
                        "Elevator is currently busy."
                );
                continue;
            }

            destinationFloor = requestedFloor;

            System.out.println("\nRequest accepted");
            System.out.println(
                    "Current floor: "
                            + currentFloor
            );
            System.out.println(
                    "Destination floor: "
                            + destinationFloor
            );

            moveElevator();
        }

        scanner.close();
    }

    private static void moveElevator() {

        new Thread(() -> {

            try {

                if (destinationFloor > currentFloor) {

                    state = "MOVING_UP";

                    while (currentFloor
                            < destinationFloor) {

                        Thread.sleep(
                                TRAVEL_TIME_PER_FLOOR
                        );

                        currentFloor++;

                        System.out.println(
                                "[UP] Floor "
                                        + currentFloor
                        );
                    }

                } else if (destinationFloor
                        < currentFloor) {

                    state = "MOVING_DOWN";

                    while (currentFloor
                            > destinationFloor) {

                        Thread.sleep(
                                TRAVEL_TIME_PER_FLOOR
                        );

                        currentFloor--;

                        System.out.println(
                                "[DOWN] Floor "
                                        + currentFloor
                        );
                    }
                }

                state = "STOPPED";

                System.out.println(
                        "Arrived at floor "
                                + currentFloor
                );

                Thread.sleep(STOP_TIME);

                state = "IDLE";

                System.out.println(
                        "Elevator available."
                );

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                state = "IDLE";
            }

        }).start();
    }

    static class ElevatorHandler
            implements HttpHandler {

        private final char elevatorLetter;

        public ElevatorHandler(
                char elevatorLetter
        ) {

            this.elevatorLetter =
                    elevatorLetter;
        }

        @Override
        public void handle(
                HttpExchange exchange
        ) throws IOException {

            String response =
                    "{\n" +
                    "  \"elevator\": \"" +
                    elevatorLetter +
                    "\",\n" +
                    "  \"current_floor\": " +
                    currentFloor +
                    ",\n" +
                    "  \"destination_floor\": " +
                    destinationFloor +
                    ",\n" +
                    "  \"state\": \"" +
                    state +
                    "\"\n" +
                    "}";

            exchange.getResponseHeaders()
                    .add(
                            "Content-Type",
                            "application/json"
                    );

            exchange.sendResponseHeaders(
                    200,
                    response.getBytes().length
            );

            OutputStream os =
                    exchange.getResponseBody();

            os.write(response.getBytes());

            os.close();
        }
    }
}