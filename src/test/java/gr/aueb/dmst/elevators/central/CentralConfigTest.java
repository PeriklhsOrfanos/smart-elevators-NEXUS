package gr.aueb.dmst.elevators.central;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class CentralConfigTest {
    @ParameterizedTest
    @CsvSource({"2,3", "20,200"})
    void supportsAssignmentBoundaries(int elevators, int floors) {
        CentralConfig config = new CentralConfig(elevators, floors);
        assertEquals(elevators, config.getEndpoints().size());
        assertEquals(floors, config.getFloors());
        assertEquals(URI.create("http://localhost:" + (8080 + elevators)),
            config.getEndpoints().get(elevators - 1));
    }

    @Test
    void preservesDefaultsAndPositionalArguments() {
        CentralConfig config = CentralConfig.fromArgs(new String[0]);
        assertEquals(4, config.getElevators());
        assertEquals(10, config.getFloors());
        assertEquals(8080, config.getPort());
        assertEquals(Duration.ofSeconds(2), config.getConnectTimeout());
        assertEquals(Duration.ofSeconds(2), config.getStatusTimeout());
        assertEquals(Duration.ofSeconds(3), config.getMovementTimeout());
        assertEquals(2, CentralConfig.fromArgs(new String[]{"2", "3"}).getElevators());
        assertEquals(3, CentralConfig.fromArgs(new String[]{"2", "3"}).getFloors());
    }

    @Test
    void parsesCustomEndpointsPortAndTimeouts() {
        CentralConfig config = CentralConfig.fromArgs(new String[]{"2", "200", "--port=0",
            "--elevator-endpoints=http://host-a:9001,https://host-b:9443/",
            "--connect-timeout-ms=125", "--status-timeout-ms=250", "--movement-timeout-ms=500"});
        assertEquals(0, config.getPort());
        assertEquals(URI.create("https://host-b:9443"), config.getEndpoints().get(1));
        assertEquals(Duration.ofMillis(125), config.getConnectTimeout());
        assertEquals(Duration.ofMillis(250), config.getStatusTimeout());
        assertEquals(Duration.ofMillis(500), config.getMovementTimeout());
    }

    @ParameterizedTest
    @CsvSource({"1,10", "21,10", "2,2", "2,201"})
    void rejectsUnsupportedCounts(int elevators, int floors) {
        assertThrows(IllegalArgumentException.class, () -> new CentralConfig(elevators, floors));
    }

    @ParameterizedTest
    @ValueSource(strings = {"relative", "ftp://localhost:80", "http://localhost:0", "http://localhost:65536",
        "http://localhost:-2", "http://localhost:", "http://localhost/api", "http://localhost?x=1",
        "http://user@localhost", "http://localhost#fragment", "http:///missing-host"})
    void rejectsInvalidEndpoints(String endpoint) {
        assertThrows(IllegalArgumentException.class, () -> configuration(
            List.of(URI.create(endpoint), URI.create("http://other:9002"))));
    }

    @Test
    void rejectsDuplicatesIncludingEquivalentDefaultPorts() {
        assertThrows(IllegalArgumentException.class, () -> configuration(
            List.of(URI.create("HTTP://LOCALHOST:80/"), URI.create("http://localhost"))));
        assertThrows(IllegalArgumentException.class,
            () -> CentralConfig.fromPorts(2, 10, new int[]{9001, 9001}));
    }

    @Test
    void rejectsMissingEndpointsAndInvalidPortArrays() {
        assertThrows(IllegalArgumentException.class, () -> configuration(null));
        assertThrows(IllegalArgumentException.class, () -> configuration(List.of()));
        List<URI> withNull = new ArrayList<>();
        withNull.add(null);
        withNull.add(URI.create("http://localhost:9002"));
        assertThrows(IllegalArgumentException.class, () -> configuration(withNull));
        assertThrows(IllegalArgumentException.class, () -> CentralConfig.fromPorts(2, 10, null));
        assertThrows(IllegalArgumentException.class, () -> CentralConfig.fromPorts(2, 10, new int[]{9001}));
        assertThrows(IllegalArgumentException.class, () -> CentralConfig.fromPorts(2, 10, new int[]{0, 9002}));
        assertThrows(IllegalArgumentException.class, () -> CentralConfig.fromPorts(2, 10, new int[]{9001, 65536}));
    }

    @ParameterizedTest
    @ValueSource(strings = {"--port=-1", "--port=65536", "--port=no", "--unknown=1", "--port",
        "--port=", "--status-timeout-ms=0", "--movement-timeout-ms=-1", "--connect-timeout-ms=0",
        "--status-timeout-ms=99999999999999999999999"})
    void rejectsInvalidOptions(String arg) {
        assertThrows(IllegalArgumentException.class, () -> CentralConfig.fromArgs(new String[]{arg}));
    }

    @Test
    void rejectsDuplicateExcessAndNullArguments() {
        assertThrows(IllegalArgumentException.class, () -> CentralConfig.fromArgs(new String[]{"--port=0", "--port=1"}));
        assertThrows(IllegalArgumentException.class, () -> CentralConfig.fromArgs(new String[]{"2", "10", "3"}));
        assertThrows(IllegalArgumentException.class, () -> CentralConfig.fromArgs(null));
        assertThrows(IllegalArgumentException.class, () -> CentralConfig.fromArgs(new String[]{null}));
    }

    @Test
    void validatesAllTimeoutsAndProtectsEndpointStorage() {
        List<URI> endpoints = new ArrayList<>(new CentralConfig(2, 10).getEndpoints());
        Duration valid = Duration.ofSeconds(1);
        assertThrows(IllegalArgumentException.class, () -> new CentralConfig(2, 10, 0, endpoints, null, valid, valid));
        assertThrows(IllegalArgumentException.class, () -> new CentralConfig(2, 10, 0, endpoints, valid, Duration.ZERO, valid));
        assertThrows(IllegalArgumentException.class, () -> new CentralConfig(2, 10, 0, endpoints, valid, valid, Duration.ofMillis(-1)));
        CentralConfig config = configuration(endpoints);
        endpoints.clear();
        assertEquals(2, config.getEndpoints().size());
        assertThrows(UnsupportedOperationException.class, () -> config.getEndpoints().clear());
        int[] ports = {9001, 9002};
        CentralConfig fromPorts = CentralConfig.fromPorts(2, 10, ports);
        ports[0] = 1234;
        assertEquals(9001, fromPorts.getEndpoints().get(0).getPort());
    }

    private CentralConfig configuration(List<URI> endpoints) {
        return new CentralConfig(2, 10, 0, endpoints,
            Duration.ofSeconds(2), Duration.ofSeconds(2), Duration.ofSeconds(3));
    }
}
