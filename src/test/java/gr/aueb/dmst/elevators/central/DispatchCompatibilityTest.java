package gr.aueb.dmst.elevators.central;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DispatchCompatibilityTest {
    @Test
    void overloadsAgreeForEveryFloorAndPreserveFirstAvailableTie() {
        DispatchAlgorithm algorithm = new DispatchAlgorithm(3, 10);
        algorithm.updateElevatorFloor('A', 2);
        algorithm.updateElevatorFloor('B', 6);
        algorithm.updateElevatorFloor('C', 6);
        for (int floor = 1; floor <= 10; floor++) {
            assertEquals(algorithm.assignElevator(floor),
                algorithm.assignElevator(floor, new boolean[]{true, true, true}));
        }
        assertEquals("A", algorithm.assignElevator(4));
        assertEquals("B", algorithm.assignElevator(6, new boolean[]{false, true, true}));
        assertEquals("C", algorithm.assignElevator(6, new boolean[]{false, false, true}));
    }

    @Test
    void rejectsUnavailableAndInvalidInputs() {
        DispatchAlgorithm algorithm = new DispatchAlgorithm(2, 10);
        assertThrows(IllegalStateException.class, () -> algorithm.assignElevator(1, new boolean[]{false, false}));
        assertThrows(IllegalArgumentException.class, () -> algorithm.assignElevator(1, null));
        assertThrows(IllegalArgumentException.class, () -> algorithm.assignElevator(1, new boolean[]{true}));
        assertThrows(IllegalArgumentException.class, () -> algorithm.assignElevator(0));
        assertThrows(IllegalArgumentException.class, () -> algorithm.assignElevator(11, new boolean[]{true, true}));
    }
}
