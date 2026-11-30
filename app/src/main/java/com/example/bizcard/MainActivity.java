package com.example.bizcard;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.database.DatabaseReference;

public class MainActivity extends AppCompatActivity {

    public static final String KEY_KEY = "key";
    public static final String KEY_NAME = "name";
    public static final String KEY_JOB = "job";
    public static final String KEY_PHONE = "phone";
    public static final String KEY_SITE = "site";

    public static final String CHANNEL_ID = "cards_channel";
    private static final int NOTIF_ID = 201;
    private static final int PERM_REQUEST = 1001;

    private EditText etName, etJob, etPhone, etSite;
    private Button btnCreate;
    private String editKey = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        etName = findViewById(R.id.etName);
        etJob = findViewById(R.id.etJob);
        etPhone = findViewById(R.id.etPhone);
        etSite = findViewById(R.id.etSite);

        btnCreate = findViewById(R.id.btnCreate);
        Button btnAbout = findViewById(R.id.btnAbout);

        btnCreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                saveCard();
            }
        });

        btnAbout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AboutActivity.class));
            }
        });

        // זיהוי מצב עריכה (גרסה 3.0)
        editKey = getIntent().getStringExtra(KEY_KEY);
        if (editKey != null) {
            etName.setText(getIntent().getStringExtra(KEY_NAME));
            etJob.setText(getIntent().getStringExtra(KEY_JOB));
            etPhone.setText(getIntent().getStringExtra(KEY_PHONE));
            etSite.setText(getIntent().getStringExtra(KEY_SITE));
            btnCreate.setText("שמור שינויים");
            setTitle("עריכת כרטיס");
        }

        // שלב 1 ו-2: יצירת ערוץ ההתראות ובקשת הרשאה בפתיחת האפליקציה
        createNotificationChannel();
        askNotificationPermission();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_list) {
            startActivity(new Intent(this, CardsListActivity.class));
            return true;
        } else if (id == R.id.action_reset) {
            clearForm();
            return true;
        } else if (id == R.id.action_about) {
            startActivity(new Intent(this, AboutActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void saveCard() {
        String name  = etName.getText().toString().trim();
        String job   = etJob.getText().toString().trim();
        String phone = etPhone.getText().toString().trim();
        String site  = etSite.getText().toString().trim();

        if (name.isEmpty()) {
            Toast.makeText(this, "חובה למלא שם", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!FirebaseConfig.isConfigured()) {
            Toast.makeText(this, "חסרים ערכים ב-FirebaseConfig.java", Toast.LENGTH_LONG).show();
            return;
        }

        final Card card = new Card(name, job, phone, site);
        DatabaseReference ref = CardsDb.cards(this);

        if (editKey == null) {
            // ===== הוספה (Create) =====
            String key = ref.push().getKey();
            if (key == null) {
                Toast.makeText(this, "שגיאה ביצירת מפתח בענן", Toast.LENGTH_SHORT).show();
                return;
            }
            card.setKey(key);
            btnCreate.setEnabled(false);

            ref.child(key).setValue(card)
                    .addOnSuccessListener(new OnSuccessListener<Void>() {
                        @Override
                        public void onSuccess(Void unused) {
                            btnCreate.setEnabled(true);
                            Toast.makeText(MainActivity.this, "נשמר בענן", Toast.LENGTH_SHORT).show();
                            notifyCardSaved(card); // שלב 3 (TODO 7): שליחת התראה אחרי אישור מהענן
                            clearForm();
                            openCard(card);
                        }
                    })
                    .addOnFailureListener(new OnFailureListener() {
                        @Override
                        public void onFailure(@NonNull Exception e) {
                            btnCreate.setEnabled(true);
                            Toast.makeText(MainActivity.this, "השמירה נכשלה: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
        } else {
            // ===== עדכון (Update) =====
            card.setKey(editKey);
            btnCreate.setEnabled(false);

            ref.child(editKey).setValue(card)
                    .addOnSuccessListener(new OnSuccessListener<Void>() {
                        @Override
                        public void onSuccess(Void unused) {
                            btnCreate.setEnabled(true);
                            Toast.makeText(MainActivity.this, "הכרטיס עודכן", Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    })
                    .addOnFailureListener(new OnFailureListener() {
                        @Override
                        public void onFailure(@NonNull Exception e) {
                            btnCreate.setEnabled(true);
                            Toast.makeText(MainActivity.this, "העדכון נכשל: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    });
        }
    }

    private void openCard(Card c) {
        Intent intent = new Intent(this, CardActivity.class);
        intent.putExtra(KEY_KEY, c.getKey());
        intent.putExtra(KEY_NAME, c.getName());
        intent.putExtra(KEY_JOB, c.getJob());
        intent.putExtra(KEY_PHONE, c.getPhone());
        intent.putExtra(KEY_SITE, c.getSite());
        startActivity(intent);
    }

    private void clearForm() {
        etName.setText("");
        etJob.setText("");
        etPhone.setText("");
        etSite.setText("");
        etName.requestFocus();
    }

    // שלב 1 (TODO 1): יוצרת את ערוץ ההתראות. קוראים לה פעם אחת, בפתיחת האפליקציה
    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "כרטיסים חדשים",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    // שלב 2 (TODO 2): מבקשת מהמשתמש רשות להציג התראות (אנדרואיד 13+)
    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        PERM_REQUEST
                );
            }
        }
    }

    // שלב 3 ו-4 (TODO 3-6, 8-10): בונה ושולחת התראה על כרטיס שנשמר בענן
    private void notifyCardSaved(Card c) {
        // שלב 4: הכנת ה-Intent ו-PendingIntent לפתיחת הכרטיס בלחיצה על ההתראה
        Intent intent = new Intent(this, CardActivity.class);
        intent.putExtra(KEY_KEY, c.getKey());
        intent.putExtra(KEY_NAME, c.getName());
        intent.putExtra(KEY_JOB, c.getJob());
        intent.putExtra(KEY_PHONE, c.getPhone());
        intent.putExtra(KEY_SITE, c.getSite());
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);

        PendingIntent pi = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder =
                new NotificationCompat.Builder(this, CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.ic_dialog_email)
                        .setContentTitle("הכרטיס נשמר בענן")
                        .setContentText("הכרטיס של " + c.getName())
                        .setContentIntent(pi)
                        .setAutoCancel(true);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "אין הרשאה להצגת התראות", Toast.LENGTH_LONG).show();
            return;
        }

        NotificationManagerCompat.from(this).notify(NOTIF_ID, builder.build());
    }
}
