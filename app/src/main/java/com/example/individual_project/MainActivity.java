package com.example.individual_project;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.app.ActivityCompat;


import com.google.android.material.button.MaterialButton;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private static final String PREFS = "fuel_tracker_settings";
    private static final int REQUEST_NOTIFICATIONS = 51;
    private DatabaseHelper database;
    private SharedPreferences preferences;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private LinearLayout page;
    private String currentScreen = "home";
    private int backgroundColor, cardColor, textColor, secondaryTextColor;

    @Override protected void onCreate(Bundle savedInstanceState) {
        preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        applySavedTheme();
        super.onCreate(savedInstanceState);
        database = new DatabaseHelper(this);
        ReminderReceiver.createChannel(this);
        updatePalette();
        showScreen("home");

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (!currentScreen.equals("home")) showScreen("home");
                else finish();
            }
        });
    }

    private void applySavedTheme() {
        String theme = preferences.getString("theme", "system");
        int mode = "light".equals(theme) ? AppCompatDelegate.MODE_NIGHT_NO :
                "dark".equals(theme) ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        AppCompatDelegate.setDefaultNightMode(mode);
    }

    private void updatePalette() {
        boolean dark = (getResources().getConfiguration().uiMode & 0x30) == 0x20;
        backgroundColor = dark ? Color.rgb(15, 28, 27) : Color.rgb(244, 247, 245);
        cardColor = dark ? Color.rgb(29, 47, 44) : Color.WHITE;
        textColor = dark ? Color.rgb(239, 246, 243) : Color.rgb(28, 43, 39);
        secondaryTextColor = dark ? Color.rgb(174, 193, 186) : Color.rgb(98, 115, 108);
    }

    private void showScreen(String screen) {
        currentScreen = screen;
        updatePalette();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(backgroundColor);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(20), dp(14), dp(20), dp(14));
        toolbar.setBackgroundColor(cardColor);
        TextView brand = text("FUEL / TRACKER", 13, secondaryTextColor, true);
        toolbar.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView account = text(preferences.contains("token") ? "АККАУНТ" : "ВХОД", 12, textColor, true);
        account.setOnClickListener(v -> showScreen("auth"));
        toolbar.addView(account);
        root.addView(toolbar);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(18), dp(18), dp(24));
        scroll.addView(page);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        switch (screen) {
            case "home": buildHome(); break;
            case "calculator": buildCalculator(); break;
            case "receipt": buildReceipt(); break;
            case "trips": buildTrips(); break;
            case "receipts": buildReceipts(); break;
            case "stats": buildStats(); break;
            case "compare": buildCompare(); break;
            case "settings": buildSettings(); break;
            case "auth": buildAuth(); break;
            default: buildHome();
        }

        root.addView(buildBottomNavigation());
        setContentView(root);
    }

    private LinearLayout buildBottomNavigation() {
        LinearLayout nav = new LinearLayout(this);
        nav.setBackgroundColor(cardColor);
        nav.setPadding(dp(6), dp(8), dp(6), dp(8));
        String[][] items = {{"home", "Главная"}, {"calculator", "Расчёт"}, {"trips", "Поездки"}, {"settings", "Ещё"}};
        for (String[] item : items) {
            TextView button = text(item[1], 12, currentScreen.equals(item[0]) ? Color.rgb(23, 107, 91) : secondaryTextColor, true);
            button.setGravity(Gravity.CENTER);
            button.setPadding(dp(4), dp(8), dp(4), dp(8));
            button.setOnClickListener(v -> {
                if (item[0].equals("settings")) showScreen("settings"); else showScreen(item[0]);
            });
            nav.addView(button, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return nav;
    }

    private void buildHome() {
        heading("Расход под контролем");
        subtitle("Учитывайте поездки, заправки и затраты в одном месте.");
        List<Trip> trips = database.getTrips();
        double distance = 0, cost = 0, liters = 0;
        for (Trip trip : trips) {
            distance += trip.distanceKm;
            cost += trip.totalCost;
            liters += trip.distanceKm * trip.consumption / 100.0;
        }
        final double totalDistance = distance;
        final double totalCost = cost;
        final double totalLiters = liters;
        card(() -> {
            addText("ОБЩАЯ СТАТИСТИКА", 12, secondaryTextColor, true);
            addText(String.format(Locale.getDefault(), "%.0f км", totalDistance), 30, textColor, true);
            addText(String.format(Locale.getDefault(), "Затраты: %.2f", totalCost), 15, secondaryTextColor, false);
            addText(String.format(Locale.getDefault(), "Средний расход: %s л/100 км", totalDistance > 0 ? fmt(totalLiters / totalDistance * 100) : "—"), 14, secondaryTextColor, false);
        });
        heading("Быстрые действия");
        actionCard("Рассчитать поездку", "Стоимость топлива и долю на человека", "calculator");
        actionCard("Добавить заправку", "Сохранить чек и показания одометра", "receipt");
        actionCard("История заправок", "Просмотреть сохранённые чеки", "receipts");
        actionCard("Статистика", "Суммарные расходы и пробег", "stats");
        actionCard("Сравнить поездки", "Сопоставить два варианта маршрута", "compare");
        if (trips.isEmpty()) subtitle("Начните с расчёта первой поездки. Записи сохраняются на устройстве.");
    }

    private void buildCalculator() {
        heading("Новая поездка");
        subtitle("Введите расстояние, средний расход и цену топлива.");
        EditText distance = field("Расстояние, км", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText consumption = field("Расход, л / 100 км", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText price = field("Цена за литр", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText passengers = field("Количество человек", InputType.TYPE_CLASS_NUMBER);
        passengers.setText("1");
        page.addView(distance); page.addView(consumption); page.addView(price); page.addView(passengers);
        TextView result = text("Результат расчёта появится здесь.", 16, textColor, true);
        page.addView(result, marginParams(-1, -2, 0, 12, 0, 12));
        addButton("Рассчитать и сохранить", v -> {
            try {
                double d = number(distance), c = number(consumption), p = number(price);
                int persons = Integer.parseInt(passengers.getText().toString().trim());
                if (persons < 1) throw new IllegalArgumentException("Количество человек должно быть не меньше одного");
                double liters = FuelCalculator.fuelLiters(d, c);
                double total = FuelCalculator.tripCost(d, c, p);
                double share = FuelCalculator.costPerPerson(total, persons);
                result.setText(String.format(Locale.getDefault(), "Топливо: %.2f л\nВсего: %.2f\nНа человека: %.2f", liters, total, share));
                database.addTrip(new Trip(0, d, c, p, persons, total, System.currentTimeMillis(), false));
                toast("Поездка сохранена на устройстве");
            } catch (Exception e) { toast(errorText(e)); }
        });
    }

    private void buildReceipt() {
        heading("Новая заправка");
        subtitle("Запишите данные из чека и текущий пробег.");
        EditText station = field("АЗС / название (необязательно)", InputType.TYPE_CLASS_TEXT);
        EditText liters = field("Заправлено, литров", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText price = field("Цена за литр", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText odometer = field("Пробег на одометре, км", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        page.addView(station); page.addView(liters); page.addView(price); page.addView(odometer);
        addButton("Сохранить заправку", v -> {
            try {
                double l = number(liters), p = number(price), odo = number(odometer);
                if (l <= 0 || p <= 0 || odo < 0) throw new IllegalArgumentException("Проверьте введённые значения");
                database.addReceipt(new FuelReceipt(0, station.getText().toString().trim(), l, p, odo,
                        l * p, System.currentTimeMillis(), false));
                toast("Заправка сохранена"); showScreen("receipts");
            } catch (Exception e) { toast(errorText(e)); }
        });
    }

    private void buildTrips() {
        heading("История поездок");
        List<Trip> trips = database.getTrips();
        if (trips.isEmpty()) { subtitle("Пока нет сохранённых поездок."); addButton("Рассчитать поездку", v -> showScreen("calculator")); return; }
        for (Trip trip : trips) {
            card(() -> {
                addText(date(trip.createdAt), 12, secondaryTextColor, false);
                addText(String.format(Locale.getDefault(), "%.1f км · %.1f л/100 км", trip.distanceKm, trip.consumption), 17, textColor, true);
                addText(String.format(Locale.getDefault(), "%.2f · %.2f на человека", trip.totalCost, trip.totalCost / trip.passengers), 14, secondaryTextColor, false);
                addText(trip.synced ? "Синхронизировано" : "Сохранено локально", 11, secondaryTextColor, false);
                addButton("Удалить", v -> { database.deleteTrip(trip.id); showScreen("trips"); });
            });
        }
    }

    private void buildReceipts() {
        heading("История заправок");
        List<FuelReceipt> receipts = database.getReceipts();
        if (receipts.isEmpty()) { subtitle("Пока нет сохранённых заправок."); addButton("Добавить заправку", v -> showScreen("receipt")); return; }
        for (FuelReceipt receipt : receipts) {
            card(() -> {
                addText(date(receipt.createdAt), 12, secondaryTextColor, false);
                addText(receipt.station == null || receipt.station.isEmpty() ? "Заправка" : receipt.station, 17, textColor, true);
                addText(String.format(Locale.getDefault(), "%.2f л × %.2f = %.2f", receipt.liters, receipt.pricePerLiter, receipt.totalCost), 14, secondaryTextColor, false);
                addText(String.format(Locale.getDefault(), "Одометр: %.0f км", receipt.odometer), 13, secondaryTextColor, false);
                addText(receipt.synced ? "Синхронизировано" : "Сохранено локально", 11, secondaryTextColor, false);
                addButton("Удалить", v -> { database.deleteReceipt(receipt.id); showScreen("receipts"); });
            });
        }
    }

    private void buildStats() {
        heading("Статистика");
        List<Trip> trips = database.getTrips();
        List<FuelReceipt> receipts = database.getReceipts();
        double distance = 0, tripCost = 0, fuel = 0, receiptCost = 0;
        for (Trip t : trips) { distance += t.distanceKm; tripCost += t.totalCost; fuel += t.distanceKm * t.consumption / 100.0; }
        for (FuelReceipt r : receipts) receiptCost += r.totalCost;
        metric("Количество поездок", String.valueOf(trips.size()));
        metric("Количество заправок", String.valueOf(receipts.size()));
        metric("Общий пробег", fmt(distance) + " км");
        metric("Расход топлива по поездкам", fmt(fuel) + " л");
        metric("Средний расход", distance > 0 ? fmt(fuel / distance * 100) + " л/100 км" : "—");
        metric("Стоимость поездок", fmt(tripCost));
        metric("Стоимость заправок", fmt(receiptCost));
        subtitle("Статистика рассчитывается по локальным записям. Суммы поездок и чеков показываются отдельно, чтобы не складывать потенциально пересекающиеся расходы.");
    }

    private void buildCompare() {
        heading("Сравнение вариантов");
        subtitle("Сравните затраты на одном расстоянии для двух автомобилей.");
        EditText distance = field("Общее расстояние, км", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText ownConsumption = field("Ваш расход, л/100 км", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText otherConsumption = field("Расход второго автомобиля, л/100 км", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText price = field("Цена топлива за литр", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        page.addView(distance); page.addView(ownConsumption); page.addView(otherConsumption); page.addView(price);
        TextView result = text("Введите данные для сравнения.", 16, textColor, true);
        page.addView(result);
        addButton("Сравнить", v -> {
            try {
                double d = number(distance), p = number(price);
                double own = FuelCalculator.tripCost(d, number(ownConsumption), p);
                double other = FuelCalculator.tripCost(d, number(otherConsumption), p);
                String cheaper = own < other ? "Ваш вариант" : own > other ? "Второй автомобиль" : "Затраты одинаковы";
                result.setText(String.format(Locale.getDefault(), "Ваш вариант: %.2f\nВторой автомобиль: %.2f\nРазница: %.2f\nЭкономичнее: %s", own, other, Math.abs(own - other), cheaper));
            } catch (Exception e) { toast(errorText(e)); }
        });
    }

    private void buildSettings() {
        heading("Дополнительно");
        actionCard("История заправок", "Все добавленные чеки", "receipts");
        actionCard("Статистика", "Показатели по вашим записям", "stats");
        actionCard("Сравнение", "Сравнить расход двух автомобилей", "compare");
        actionCard("Аккаунт и синхронизация", "Вход, регистрация и отправка данных на сервер", "auth");
        card(() -> {
            addText("ВНЕШНИЙ ВИД", 12, secondaryTextColor, true);
            addText("Сейчас: " + preferences.getString("theme", "system"), 15, textColor, false);
            addButton("Переключить тему", v -> {
                String current = preferences.getString("theme", "system");
                String next = "system".equals(current) ? "dark" : "dark".equals(current) ? "light" : "system";
                preferences.edit().putString("theme", next).apply();
                applySavedTheme(); recreate();
            });
        });
        card(() -> {
            addText("НАПОМИНАНИЯ", 12, secondaryTextColor, true);
            addText("Локальное уведомление через 7 дней.", 14, secondaryTextColor, false);
            addButton("Включить напоминание", v -> scheduleReminder());
        });
        card(() -> {
            addText("СИНХРОНИЗАЦИЯ", 12, secondaryTextColor, true);
            addText("Записи сохраняются локально. После входа их можно отправить на сервер.", 14, secondaryTextColor, false);
            addButton("Синхронизировать сейчас", v -> syncAll());
        });
    }

    private void buildAuth() {
        heading("Аккаунт");
        subtitle("Учётная запись нужна только для синхронизации с сервером. Без входа приложение продолжает работать локально.");
        EditText email = field("Электронная почта", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText password = field("Пароль (не менее 8 символов)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        page.addView(email); page.addView(password);
        addButton("Войти", v -> authenticate(email, password, false));
        addButton("Зарегистрироваться", v -> authenticate(email, password, true));
        addButton("Синхронизировать сохранённые записи", v -> syncAll());
        String state = preferences.contains("token") ? "Вы вошли. Токен сохранён на устройстве." : "Вы работаете без аккаунта.";
        subtitle(state);
        EditText server = field("Адрес API", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        server.setText(preferences.getString("server_url", "http://10.0.2.2:8000"));
        page.addView(server);
        addButton("Сохранить адрес сервера", v -> {
            String url = server.getText().toString().trim();
            if (!url.startsWith("http://") && !url.startsWith("https://")) { toast("Укажите полный URL сервера"); return; }
            preferences.edit().putString("server_url", url).apply(); toast("Адрес сервера сохранён");
        });
        if (preferences.contains("token")) addButton("Выйти из аккаунта", v -> {
            preferences.edit().remove("token").apply(); toast("Вы вышли из аккаунта"); showScreen("auth");
        });
    }

    private void authenticate(EditText emailField, EditText passwordField, boolean register) {
        String email = emailField.getText().toString().trim();
        String password = passwordField.getText().toString();
        if (email.isEmpty() || password.length() < 8) { toast("Введите email и пароль не короче 8 символов"); return; }
        String url = preferences.getString("server_url", "http://10.0.2.2:8000");
        toast("Подключение к серверу…");
        executor.execute(() -> {
            try {
                String token = ApiClient.authenticate(url, email, password, register);
                preferences.edit().putString("token", token).apply();
                runOnUiThread(() -> { toast(register ? "Аккаунт создан" : "Вход выполнен"); showScreen("auth"); });
            } catch (Exception e) { runOnUiThread(() -> toast("Ошибка подключения: " + e.getMessage())); }
        });
    }

    private void syncAll() {
        String token = preferences.getString("token", null);
        if (token == null) { toast("Сначала войдите или зарегистрируйтесь"); showScreen("auth"); return; }
        String url = preferences.getString("server_url", "http://10.0.2.2:8000");
        toast("Синхронизация запущена…");
        executor.execute(() -> {
            int uploaded = 0;
            try {
                for (Trip trip : database.getUnsyncedTrips()) { ApiClient.uploadTrip(url, token, trip); database.markTripSynced(trip.id); uploaded++; }
                for (FuelReceipt receipt : database.getUnsyncedReceipts()) { ApiClient.uploadReceipt(url, token, receipt); database.markReceiptSynced(receipt.id); uploaded++; }
                final int count = uploaded;
                runOnUiThread(() -> { toast("Отправлено записей: " + count); showScreen(currentScreen); });
            } catch (Exception e) {
                runOnUiThread(() -> toast("Синхронизация прервана: " + e.getMessage()));
            }
        });
    }

    private void scheduleReminder() {
        if (Build.VERSION.SDK_INT >= 33 && ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
            return;
        }
        AlarmManager alarm = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(this, ReminderReceiver.class);
        PendingIntent pending = PendingIntent.getBroadcast(this, 1001, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long triggerAt = System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000;
        if (alarm != null) alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending);
        toast("Напоминание запланировано на 7 дней");
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) scheduleReminder();
        else if (requestCode == REQUEST_NOTIFICATIONS) toast("Разрешение на уведомления не выдано");
    }

    private void actionCard(String title, String description, String target) {
        card(() -> {
            addText(title, 17, textColor, true);
            addText(description, 13, secondaryTextColor, false);
            addButton("Открыть", v -> showScreen(target));
        });
    }

    private void metric(String label, String value) {
        card(() -> { addText(label, 13, secondaryTextColor, false); addText(value, 21, textColor, true); });
    }

    private void heading(String value) { addText(value, 26, textColor, true); }
    private void subtitle(String value) { addText(value, 14, secondaryTextColor, false); }

    private void addText(String value, int size, int color, boolean bold) {
        TextView view = text(value, size, color, bold);
        page.addView(view, marginParams(-1, -2, 0, 0, 0, 10));
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value); view.setTextSize(size); view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private EditText field(String hint, int inputType) {
        EditText input = new EditText(this);
        input.setSingleLine(true); input.setTextSize(15); input.setHint(hint); input.setInputType(inputType);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        input.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(23, 107, 91)));
        input.setTextColor(textColor); input.setHintTextColor(secondaryTextColor);
        LinearLayout.LayoutParams params = marginParams(-1, -2, 0, 0, 0, 12);
        input.setLayoutParams(params);
        return input;
    }

    private void card(Runnable content) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(16), dp(15), dp(16), dp(12));
        GradientDrawable cardBackground = new GradientDrawable();
        cardBackground.setColor(cardColor);
        cardBackground.setCornerRadius(dp(18));
        box.setBackground(cardBackground);
        LinearLayout oldPage = page; page = box; content.run(); page = oldPage;
        page.addView(box, marginParams(-1, -2, 0, 0, 0, 12));
    }

    private void addButton(String label, View.OnClickListener listener) {
        MaterialButton button = new MaterialButton(this);
        button.setText(label); button.setTextSize(13); button.setCornerRadius(dp(12));
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(23, 107, 91)));
        button.setTextColor(Color.WHITE); button.setOnClickListener(listener);
        page.addView(button, marginParams(-1, -2, 0, 4, 0, 10));
    }

    private LinearLayout.LayoutParams marginParams(int width, int height, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return params;
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }
    private double number(EditText field) {
        String value = field.getText().toString().trim().replace(',', '.');
        if (value.isEmpty()) throw new IllegalArgumentException("Заполните все обязательные поля");
        double parsed = Double.parseDouble(value);
        if (!Double.isFinite(parsed)) throw new IllegalArgumentException("Некорректное число");
        return parsed;
    }
    private String fmt(double value) { return String.format(Locale.getDefault(), "%.2f", value); }
    private String date(long timestamp) { return new SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(new Date(timestamp)); }
    private String errorText(Exception e) { return e.getMessage() == null ? "Проверьте введённые данные" : e.getMessage(); }
    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }

    @Override protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
        if (database != null) database.close();
    }
}
