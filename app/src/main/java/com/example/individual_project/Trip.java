package com.example.individual_project;

public class Trip {
    public long id;
    public double distanceKm;
    public double consumption;
    public double fuelPrice;
    public int passengers;
    public double totalCost;
    public long createdAt;
    public boolean synced;

    public Trip(long id, double distanceKm, double consumption, double fuelPrice,
                int passengers, double totalCost, long createdAt, boolean synced) {
        this.id = id;
        this.distanceKm = distanceKm;
        this.consumption = consumption;
        this.fuelPrice = fuelPrice;
        this.passengers = passengers;
        this.totalCost = totalCost;
        this.createdAt = createdAt;
        this.synced = synced;
    }
}
