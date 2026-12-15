package com.example.individual_project;

/** Простые расчёты приложения. Все расстояния задаются в километрах,
 * расход — в литрах на 100 км, цена — в денежных единицах за литр. */
public final class FuelCalculator {
    private FuelCalculator() { }

    public static double fuelLiters(double distanceKm, double consumptionPer100Km) {
        validatePositive(distanceKm, "Расстояние должно быть больше нуля");
        validatePositive(consumptionPer100Km, "Расход должен быть больше нуля");
        return distanceKm * consumptionPer100Km / 100.0;
    }

    public static double tripCost(double distanceKm, double consumptionPer100Km, double pricePerLiter) {
        validatePositive(pricePerLiter, "Цена топлива должна быть больше нуля");
        return fuelLiters(distanceKm, consumptionPer100Km) * pricePerLiter;
    }

    public static double costPerPerson(double totalCost, int passengers) {
        if (totalCost < 0) throw new IllegalArgumentException("Стоимость не может быть отрицательной");
        if (passengers < 1) throw new IllegalArgumentException("Количество человек должно быть не меньше одного");
        return totalCost / passengers;
    }

    public static double averageConsumption(double fuelLiters, double distanceKm) {
        validatePositive(distanceKm, "Расстояние должно быть больше нуля");
        if (fuelLiters < 0) throw new IllegalArgumentException("Объём топлива не может быть отрицательным");
        return fuelLiters / distanceKm * 100.0;
    }

    private static void validatePositive(double value, String message) {
        if (!Double.isFinite(value) || value <= 0) throw new IllegalArgumentException(message);
    }
}
