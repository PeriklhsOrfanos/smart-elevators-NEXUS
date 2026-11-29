package gr.aueb.dmst.elevators.central;

import java.util.Arrays;

public class DispatchAlgorithm {
    private final int[] elevatorFloors;
    private final int numberOfFloors;

    public DispatchAlgorithm(int numberOfElevators, int numberOfFloors) {
        if (numberOfElevators < 2 || numberOfElevators > 20) {
            throw new IllegalArgumentException("Elevators must be between 2 and 20");
        }
        if (numberOfFloors < 3 || numberOfFloors > 200) {
            throw new IllegalArgumentException("Floors must be between 3 and 200");
        }
        this.numberOfFloors = numberOfFloors;
        elevatorFloors = new int[numberOfElevators];
        Arrays.fill(elevatorFloors, 1);
    }

    public String assignElevator(int requestedFloor) {
        validateFloor(requestedFloor, "Invalid requested floor");
        return selectElevator(requestedFloor, null);
    }

    public String assignElevator(int requestedFloor, boolean[] available) {
        validateFloor(requestedFloor, "Invalid requested floor");
        if (available == null || available.length != elevatorFloors.length) {
            throw new IllegalArgumentException("Invalid availability array");
        }
        return selectElevator(requestedFloor, available);
    }

    private String selectElevator(int requestedFloor, boolean[] available) {
        int bestElevator = -1;
        int shortestDistance = Integer.MAX_VALUE;
        for (int i = 0; i < elevatorFloors.length; i++) {
            if (available != null && !available[i]) {
                continue;
            }
            int distance = Math.abs(elevatorFloors[i] - requestedFloor);
            if (distance < shortestDistance) {
                shortestDistance = distance;
                bestElevator = i;
            }
        }
        if (bestElevator == -1) {
            throw new IllegalStateException("No available elevators");
        }
        return String.valueOf((char) ('A' + bestElevator));
    }

    public void updateElevatorFloor(char elevatorId, int floor) {
        int index = elevatorId - 'A';
        if (index < 0 || index >= elevatorFloors.length) {
            throw new IllegalArgumentException("Invalid elevator ID");
        }
        validateFloor(floor, "Invalid floor");
        elevatorFloors[index] = floor;
    }

    private void validateFloor(int floor, String message) {
        if (floor < 1 || floor > numberOfFloors) {
            throw new IllegalArgumentException(message);
        }
    }
}
