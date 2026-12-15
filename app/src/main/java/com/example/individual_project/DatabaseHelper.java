package com.example.individual_project;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** Локальная SQLite-база. Приложение сначала сохраняет данные здесь,
 * поэтому основные функции доступны без подключения к интернету. */
public class DatabaseHelper extends SQLiteOpenHelper {
    private static final String DB_NAME = "fuel_tracker.db";
    private static final int DB_VERSION = 1;

    public DatabaseHelper(Context context) {
        super(context, DB_NAME, null, DB_VERSION);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE trips (id INTEGER PRIMARY KEY AUTOINCREMENT, distance REAL NOT NULL, " +
                "consumption REAL NOT NULL, fuel_price REAL NOT NULL, passengers INTEGER NOT NULL, " +
                "total_cost REAL NOT NULL, created_at INTEGER NOT NULL, synced INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE receipts (id INTEGER PRIMARY KEY AUTOINCREMENT, station TEXT, liters REAL NOT NULL, " +
                "price_per_liter REAL NOT NULL, odometer REAL NOT NULL, total_cost REAL NOT NULL, " +
                "created_at INTEGER NOT NULL, synced INTEGER NOT NULL DEFAULT 0)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // При изменении схемы здесь добавляются миграции.
    }

    public long addTrip(Trip trip) {
        ContentValues values = new ContentValues();
        values.put("distance", trip.distanceKm);
        values.put("consumption", trip.consumption);
        values.put("fuel_price", trip.fuelPrice);
        values.put("passengers", trip.passengers);
        values.put("total_cost", trip.totalCost);
        values.put("created_at", trip.createdAt);
        values.put("synced", trip.synced ? 1 : 0);
        return getWritableDatabase().insert("trips", null, values);
    }

    public long addReceipt(FuelReceipt receipt) {
        ContentValues values = new ContentValues();
        values.put("station", receipt.station);
        values.put("liters", receipt.liters);
        values.put("price_per_liter", receipt.pricePerLiter);
        values.put("odometer", receipt.odometer);
        values.put("total_cost", receipt.totalCost);
        values.put("created_at", receipt.createdAt);
        values.put("synced", receipt.synced ? 1 : 0);
        return getWritableDatabase().insert("receipts", null, values);
    }

    public List<Trip> getTrips() {
        List<Trip> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM trips ORDER BY created_at DESC", null)) {
            while (c.moveToNext()) result.add(readTrip(c));
        }
        return result;
    }

    public List<FuelReceipt> getReceipts() {
        List<FuelReceipt> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM receipts ORDER BY created_at DESC", null)) {
            while (c.moveToNext()) result.add(readReceipt(c));
        }
        return result;
    }

    public List<Trip> getUnsyncedTrips() {
        List<Trip> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM trips WHERE synced=0 ORDER BY id", null)) {
            while (c.moveToNext()) result.add(readTrip(c));
        }
        return result;
    }

    public List<FuelReceipt> getUnsyncedReceipts() {
        List<FuelReceipt> result = new ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT * FROM receipts WHERE synced=0 ORDER BY id", null)) {
            while (c.moveToNext()) result.add(readReceipt(c));
        }
        return result;
    }

    public void markTripSynced(long id) {
        ContentValues values = new ContentValues(); values.put("synced", 1);
        getWritableDatabase().update("trips", values, "id=?", new String[]{String.valueOf(id)});
    }

    public void markReceiptSynced(long id) {
        ContentValues values = new ContentValues(); values.put("synced", 1);
        getWritableDatabase().update("receipts", values, "id=?", new String[]{String.valueOf(id)});
    }

    public void deleteTrip(long id) { getWritableDatabase().delete("trips", "id=?", new String[]{String.valueOf(id)}); }
    public void deleteReceipt(long id) { getWritableDatabase().delete("receipts", "id=?", new String[]{String.valueOf(id)}); }

    private Trip readTrip(Cursor c) {
        return new Trip(c.getLong(c.getColumnIndexOrThrow("id")), c.getDouble(c.getColumnIndexOrThrow("distance")),
                c.getDouble(c.getColumnIndexOrThrow("consumption")), c.getDouble(c.getColumnIndexOrThrow("fuel_price")),
                c.getInt(c.getColumnIndexOrThrow("passengers")), c.getDouble(c.getColumnIndexOrThrow("total_cost")),
                c.getLong(c.getColumnIndexOrThrow("created_at")), c.getInt(c.getColumnIndexOrThrow("synced")) == 1);
    }

    private FuelReceipt readReceipt(Cursor c) {
        return new FuelReceipt(c.getLong(c.getColumnIndexOrThrow("id")), c.getString(c.getColumnIndexOrThrow("station")),
                c.getDouble(c.getColumnIndexOrThrow("liters")), c.getDouble(c.getColumnIndexOrThrow("price_per_liter")),
                c.getDouble(c.getColumnIndexOrThrow("odometer")), c.getDouble(c.getColumnIndexOrThrow("total_cost")),
                c.getLong(c.getColumnIndexOrThrow("created_at")), c.getInt(c.getColumnIndexOrThrow("synced")) == 1);
    }
}
