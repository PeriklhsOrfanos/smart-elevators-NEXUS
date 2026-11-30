package gr.aueb.dmst.elevators.central;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Immutable operating parameters; endpoints are ordered by elevator ID (A, B, ...). */
public final class CentralConfig {
    private final int elevators;
    private final int floors;
    private final int port;
    private final List<URI> endpoints;
    private final Duration connectTimeout;
    private final Duration statusTimeout;
    private final Duration movementTimeout;
    private final Duration completionTimeout;
    private final Duration pollInterval;

    public CentralConfig(int elevators, int floors) {
        this(elevators, floors, 8080, defaultEndpoints(elevators),
            Duration.ofSeconds(2), Duration.ofSeconds(2), Duration.ofSeconds(3));
    }

   public CentralConfig(int elevators, int floors, int port, List<URI> endpoints,
        Duration connectTimeout, Duration statusTimeout, Duration movementTimeout) {
    this(
        elevators,
        floors,
        port,
        endpoints,
        connectTimeout,
        statusTimeout,
        movementTimeout,
        Duration.ofMinutes(4),
        Duration.ofMillis(100)
    );
}

public CentralConfig(int elevators, int floors, int port, List<URI> endpoints,
        Duration connectTimeout, Duration statusTimeout, Duration movementTimeout,
        Duration completionTimeout, Duration pollInterval) {

    if (elevators < 2 || elevators > 20) {
        throw new IllegalArgumentException(
            "Elevators must be between 2 and 20"
        );
    }

    if (floors < 3 || floors > 200) {
        throw new IllegalArgumentException(
            "Floors must be between 3 and 200"
        );
    }

    validateServerPort(port);

    if (endpoints == null || endpoints.size() != elevators) {
        throw new IllegalArgumentException(
            "One endpoint is required per elevator"
        );
    }

    List<URI> normalized = new ArrayList<>();
    Set<URI> unique = new HashSet<>();

    for (URI endpoint : endpoints) {
        URI value = normalizeEndpoint(endpoint);

        if (!unique.add(value)) {
            throw new IllegalArgumentException(
                "Duplicate elevator endpoint: " + value
            );
        }

        normalized.add(value);
    }

    this.elevators = elevators;
    this.floors = floors;
    this.port = port;
    this.endpoints = List.copyOf(normalized);
    this.connectTimeout = positiveTimeout(connectTimeout);
    this.statusTimeout = positiveTimeout(statusTimeout);
    this.movementTimeout = positiveTimeout(movementTimeout);
    this.completionTimeout = positiveTimeout(completionTimeout);
    this.pollInterval = positiveTimeout(pollInterval);
}

    public static CentralConfig fromPorts(int elevators, int floors, int[] ports) {
        if (ports == null || ports.length != elevators) {
            throw new IllegalArgumentException("Invalid elevator port configuration");
        }
        List<URI> endpoints = new ArrayList<>();
        for (int port : ports) {
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("Invalid elevator port");
            }
            endpoints.add(URI.create("http://localhost:" + port));
        }
        return new CentralConfig(elevators, floors, 8080, endpoints,
            Duration.ofSeconds(2), Duration.ofSeconds(2), Duration.ofSeconds(3));
    }

    /** Retains positional elevator/floor counts, with optional --name=value settings. */
    public static CentralConfig fromArgs(String[] args) {
        if (args == null) {
            throw new IllegalArgumentException("Arguments must not be null");
        }
        int elevators = 4;
        int floors = 10;
        int port = 8080;
        int positional = 0;
        List<URI> endpoints = null;
        Duration connect = Duration.ofSeconds(2);
        Duration status = Duration.ofSeconds(2);
        Duration movement = Duration.ofSeconds(3);
        Duration completion = Duration.ofMinutes(4);
        Duration polling = Duration.ofMillis(100);
        Set<String> options = new HashSet<>();
        for (String arg : args) {
            if (arg == null || arg.isBlank()) {
                throw new IllegalArgumentException("Empty argument");
            }
            if (!arg.startsWith("--")) {
                if (positional == 0) {
                    elevators = Integer.parseInt(arg);
                } else if (positional == 1) {
                    floors = Integer.parseInt(arg);
                } else {
                    throw new IllegalArgumentException("Expected at most two positional arguments");
                }
                positional++;
                continue;
            }
            int separator = arg.indexOf('=');
            if (separator < 0 || separator == arg.length() - 1) {
                throw new IllegalArgumentException("Expected --name=value: " + arg);
            }
            String name = arg.substring(0, separator);
            String value = arg.substring(separator + 1);
            if (!options.add(name)) {
                throw new IllegalArgumentException("Duplicate option: " + name);
            }
            switch (name) {
                case "--port" -> port = Integer.parseInt(value);
                case "--elevator-endpoints" -> {
                    endpoints = new ArrayList<>();
                    for (String endpoint : value.split(",", -1)) {
                        endpoints.add(URI.create(endpoint));
                    }
                }
                case "--connect-timeout-ms" -> connect = Duration.ofMillis(Long.parseLong(value));
                case "--status-timeout-ms" -> status = Duration.ofMillis(Long.parseLong(value));
                case "--movement-timeout-ms" -> movement = Duration.ofMillis(Long.parseLong(value));
                case "--completion-timeout-ms" ->
                    completion = Duration.ofMillis(Long.parseLong(value));
                case "--poll-interval-ms" ->
                    polling = Duration.ofMillis(Long.parseLong(value));
                default -> throw new IllegalArgumentException("Unknown option: " + name);
            }
        }
        return new CentralConfig(
    elevators,
    floors,
    port,
    endpoints == null ? defaultEndpoints(elevators) : endpoints,
    connect,
    status,
    movement,
    completion,
    polling
);
    }

    static void validateServerPort(int port) {
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Server port must be between 0 and 65535");
        }
    }

    private static Duration positiveTimeout(Duration timeout) {
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException("Timeouts must be positive");
        }
        return timeout;
    }

    private static List<URI> defaultEndpoints(int elevators) {
        if (elevators < 2 || elevators > 20) {
            throw new IllegalArgumentException("Elevators must be between 2 and 20");
        }
        List<URI> endpoints = new ArrayList<>();
        for (int i = 0; i < elevators; i++) {
            endpoints.add(URI.create("http://localhost:" + (8081 + i)));
        }
        return endpoints;
    }

    private static URI normalizeEndpoint(URI endpoint) {
        if (endpoint == null || endpoint.getScheme() == null || endpoint.getHost() == null) {
            throw new IllegalArgumentException("An absolute HTTP(S) elevator endpoint is required");
        }
        String scheme = endpoint.getScheme().toLowerCase(Locale.ROOT);
        String path = endpoint.getRawPath();
        int port = endpoint.getPort();
        if ((!scheme.equals("http") && !scheme.equals("https"))
                || endpoint.getRawUserInfo() != null || endpoint.getRawQuery() != null
                || endpoint.getRawFragment() != null
                || (path != null && !path.isEmpty() && !path.equals("/"))
                || port == 0 || port < -1 || port > 65535
                || endpoint.getRawAuthority().endsWith(":")) {
            throw new IllegalArgumentException("Invalid elevator endpoint: " + endpoint);
        }
        if ((scheme.equals("http") && port == 80) || (scheme.equals("https") && port == 443)) {
            port = -1;
        }
        try {
            return new URI(scheme, null, endpoint.getHost().toLowerCase(Locale.ROOT),
                port, null, null, null);
        } catch (URISyntaxException e) {
            throw new IllegalArgumentException("Invalid elevator endpoint", e);
        }
    }

    public int getElevators() { return elevators; }
    public int getFloors() { return floors; }
    public int getPort() { return port; }
    public List<URI> getEndpoints() { return endpoints; }
    public Duration getConnectTimeout() { return connectTimeout; }
    public Duration getStatusTimeout() { return statusTimeout; }
    public Duration getMovementTimeout() { return movementTimeout; }

    public Duration getCompletionTimeout() {
    return completionTimeout;
    }

    public Duration getPollInterval() {
    return pollInterval;
    }
}
