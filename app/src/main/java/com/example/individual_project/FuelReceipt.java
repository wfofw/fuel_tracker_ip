package com.example.individual_project;

public class FuelReceipt {
    public long id;
    public String station;
    public double liters;
    public double pricePerLiter;
    public double odometer;
    public double totalCost;
    public long createdAt;
    public boolean synced;

    public FuelReceipt(long id, String station, double liters, double pricePerLiter,
                       double odometer, double totalCost, long createdAt, boolean synced) {
        this.id = id;
        this.station = station;
        this.liters = liters;
        this.pricePerLiter = pricePerLiter;
        this.odometer = odometer;
        this.totalCost = totalCost;
        this.createdAt = createdAt;
        this.synced = synced;
    }
}
