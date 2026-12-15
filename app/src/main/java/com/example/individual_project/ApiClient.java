package com.example.individual_project;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Небольшой HTTP-клиент без дополнительных сетевых библиотек. */
public final class ApiClient {
    private ApiClient() { }

    public static String authenticate(String baseUrl, String email, String password, boolean register) throws Exception {
        JSONObject body = new JSONObject();
        body.put("email", email);
        body.put("password", password);
        JSONObject response = request(baseUrl, register ? "/auth/register" : "/auth/login", body, null);
        return response.getString("access_token");
    }

    public static void uploadTrip(String baseUrl, String token, Trip trip) throws Exception {
        JSONObject body = new JSONObject();
        body.put("distance_km", trip.distanceKm);
        body.put("consumption", trip.consumption);
        body.put("fuel_price", trip.fuelPrice);
        body.put("passengers", trip.passengers);
        body.put("total_cost", trip.totalCost);
        body.put("created_at", trip.createdAt);
        request(baseUrl, "/trips", body, token);
    }

    public static void uploadReceipt(String baseUrl, String token, FuelReceipt receipt) throws Exception {
        JSONObject body = new JSONObject();
        body.put("station", receipt.station == null ? "" : receipt.station);
        body.put("liters", receipt.liters);
        body.put("price_per_liter", receipt.pricePerLiter);
        body.put("odometer", receipt.odometer);
        body.put("total_cost", receipt.totalCost);
        body.put("created_at", receipt.createdAt);
        request(baseUrl, "/receipts", body, token);
    }

    private static JSONObject request(String baseUrl, String path, JSONObject body, String token) throws Exception {
        String cleanUrl = baseUrl.trim().replaceAll("/+$", "");
        HttpURLConnection connection = (HttpURLConnection) new URL(cleanUrl + path).openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        connection.setRequestProperty("Accept", "application/json");
        if (token != null && !token.isEmpty()) connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setDoOutput(true);
        byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream output = connection.getOutputStream()) { output.write(bytes); }

        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
        StringBuilder text = new StringBuilder();
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line; while ((line = reader.readLine()) != null) text.append(line);
            }
        }
        connection.disconnect();
        if (status < 200 || status >= 300) throw new Exception("Сервер вернул " + status + ": " + text);
        if (text.length() == 0) return new JSONObject();
        return new JSONObject(text.toString());
    }
}
