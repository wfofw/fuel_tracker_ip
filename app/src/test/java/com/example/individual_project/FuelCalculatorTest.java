package com.example.individual_project;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class FuelCalculatorTest {
    @Test public void calculatesLitersForDistance() {
        assertEquals(7.5, FuelCalculator.fuelLiters(150, 5), 0.0001);
    }

    @Test public void calculatesFullTripCost() {
        assertEquals(450.0, FuelCalculator.tripCost(150, 5, 60), 0.0001);
    }

    @Test public void splitsCostBetweenPassengers() {
        assertEquals(150.0, FuelCalculator.costPerPerson(450, 3), 0.0001);
    }

    @Test public void calculatesAverageConsumption() {
        assertEquals(8.0, FuelCalculator.averageConsumption(16, 200), 0.0001);
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsZeroDistance() {
        FuelCalculator.fuelLiters(0, 5);
    }
}
