package com.example.notification;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import java.util.Calendar;

public class MainActivity extends AppCompatActivity {

    Button btnPickTime, btnSetReminder;
    EditText etReminderMessage;
    TextView logl;

    int selectedHour = -1;
    int selectedMinute = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        btnPickTime = findViewById(R.id.btnPickTime);
        btnSetReminder = findViewById(R.id.btnSetReminder);
        etReminderMessage = findViewById(R.id.etReminderMessage);
        logl = findViewById(R.id.logl);

        if (!hasNotificationPermission()) {
            Intent intent = new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(intent);
            Toast.makeText(this, "Please enable notifications for reminders", Toast.LENGTH_LONG).show();
            return;
        }

        btnPickTime.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Calendar calendar = Calendar.getInstance();
                int hour = calendar.get(Calendar.HOUR_OF_DAY);
                int minute = calendar.get(Calendar.MINUTE);

                TimePickerDialog timePickerDialog = new TimePickerDialog(MainActivity.this,
                        (timePicker, hourOfDay, minute1) -> {
                            selectedHour = hourOfDay;
                            selectedMinute = minute1;
                            Toast.makeText(MainActivity.this, "Time Selected: " + hourOfDay + ":" + minute1, Toast.LENGTH_SHORT).show();
                        }, hour, minute, true);

                timePickerDialog.show();
            }
        });

        btnSetReminder.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                try {
                    String message = etReminderMessage.getText().toString().trim();
                    if (selectedHour == -1 || selectedMinute == -1 || message.isEmpty()) {
                        Toast.makeText(MainActivity.this, "Please select time and enter message", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // Check if permission is granted. If not, request it and return.
                    // The reminder will be set in onRequestPermissionsResult().
                    if (!hasNotificationPermission()) {
                        Toast.makeText(MainActivity.this, "Requesting Notification Permission...", Toast.LENGTH_SHORT).show();
                        requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1);
                        return; // Exit here. The reminder will be set after the permission is granted.
                    }
                    // Check Exact Alarm permission (Android 12+)
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                        if (alarmManager != null && !alarmManager.canScheduleExactAlarms()) {
                            Intent intent1 = new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                            intent1.setData(Uri.parse("package:" + getPackageName()));
                            startActivity(intent1);
                            Toast.makeText(MainActivity.this, "Please allow exact alarms in settings", Toast.LENGTH_LONG).show();
                            return;
                        }
                    }

                    // If permission is already granted, proceed with scheduling the reminder.
                    SharedPreferences prefs = getSharedPreferences("reminder_prefs", MODE_PRIVATE);
                    prefs.edit()
                            .putInt("hour", selectedHour)
                            .putInt("minute", selectedMinute)
                            .putString("message", message)
                            .apply();

                    scheduleReminder();
                    Toast.makeText(MainActivity.this, "Reminder Set Successfully!", Toast.LENGTH_SHORT).show();

                } catch (Exception e) {
                    e.printStackTrace();
                    Toast.makeText(MainActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    logl.setText(e.getMessage());
                }
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == 1) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Notification Permission Granted", Toast.LENGTH_SHORT).show();
                // Permission granted, now you can schedule the reminder
                scheduleReminder();
                Toast.makeText(MainActivity.this, "Reminder Set Successfully!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Notification Permission Denied. Reminders won’t work!", Toast.LENGTH_LONG).show();
            }
        }
    }

    private boolean hasNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            return checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
        }
        return true;
    }

    private void scheduleReminder() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, selectedHour);
        calendar.set(Calendar.MINUTE, selectedMinute);
        calendar.set(Calendar.SECOND, 0);

        if (calendar.before(Calendar.getInstance())) {
            calendar.add(Calendar.DAY_OF_MONTH, 1);
        }

        Log.d("DEBUG", "Scheduling reminder for: " + calendar.getTime());

        Intent intent = new Intent(this, ReminderReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }

        PendingIntent pendingIntent = PendingIntent.getBroadcast(this, 0, intent, flags);
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);

        if (alarmManager == null) {
            Log.e("DEBUG", "AlarmManager is NULL");
        } else {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
            Log.d("DEBUG", "AlarmManager.setExact() called successfully");
        }
    }
}