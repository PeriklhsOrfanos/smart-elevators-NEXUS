package gr.aueb.dmst.elevators.central;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntFunction;

/** Local protocol fixture; does not modify the teammate's elevator subsystem. */
final class StubElevator implements AutoCloseable {
    final HttpServer server;
    final List<String> requests = new CopyOnWriteArrayList<>();
    volatile int statusCode = 200;
    volatile int movementCode = 200;
    volatile String statusBody;
    volatile IntFunction<String> movementBody = floor -> "{\"result\":\"ARRIVED\",\"floor\":" + floor + "}";

    StubElevator(char id) throws IOException {
        statusBody = "{\"elevator\":\"" + id + "\",\"currentFloor\":1,\"status\":\"IDLE\"}";
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/api/elevator/status", exchange -> {
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            byte[] body = statusBody.getBytes(StandardCharsets.UTF_8);
            try (exchange) {
                exchange.sendResponseHeaders(statusCode, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.createContext("/api/elevator/move", exchange -> {
            String destination = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI()
                + " " + exchange.getRequestHeaders().getFirst("Content-Type") + " " + destination);
            byte[] body = movementBody.apply(Integer.parseInt(destination)).getBytes(StandardCharsets.UTF_8);
            try (exchange) {
                exchange.sendResponseHeaders(movementCode, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
    }

    URI endpoint() { return URI.create("http://localhost:" + server.getAddress().getPort()); }

    @Override
    public void close() { server.stop(0); }
}
