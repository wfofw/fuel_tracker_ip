package com.example.individual_project;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.individual_project.R;

public class ReminderReceiver extends BroadcastReceiver {
    public static final String CHANNEL_ID = "fuel_reminders";

    @Override public void onReceive(Context context, Intent intent) {
        createChannel(context);
        NotificationCompat.Builder notification = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Расход топлива")
                .setContentText("Пора проверить пробег и записать новую заправку.")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true);
        try {
            NotificationManagerCompat.from(context).notify(1001, notification.build());
        } catch (SecurityException ignored) {
            // На Android 13+ уведомления могут быть запрещены пользователем.
        }
    }

    public static void createChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Напоминания о топливе",
                    NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("Напоминания о записи пробега и заправок");
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }
}
