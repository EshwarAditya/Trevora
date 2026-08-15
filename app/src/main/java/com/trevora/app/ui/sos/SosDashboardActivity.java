package com.trevora.app.ui.sos;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.SosAlertEntity;
import com.trevora.app.data.repository.SosRepository;
import com.trevora.app.sos.EmergencyContactManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import android.Manifest;
import android.content.pm.PackageManager;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

/**
 * Emergency SOS Dashboard Activity providing immediate SOS alert triggers,
 * 5-second countdown launch, contact configuration, and SOS history timeline.
 */
public class SosDashboardActivity extends AppCompatActivity {

    private static final int REQUEST_CODE_SEND_SMS = 1001;

    private EditText etContacts;
    private RecyclerView rvHistory;
    private SosHistoryAdapter historyAdapter;

    public static Intent newIntent(Context context) {
        return new Intent(context, SosDashboardActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sos_dashboard);

        bindViews();
        loadEmergencyContacts();
        loadSosHistory();
        checkAndRequestSmsPermission();
    }

    private void checkAndRequestSmsPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.SEND_SMS}, REQUEST_CODE_SEND_SMS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CODE_SEND_SMS) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "✅ SMS Permission Granted for Emergency Alerts", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "⚠️ SMS Permission is required to send emergency alerts to contacts", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void bindViews() {
        Toolbar toolbar = findViewById(R.id.toolbar_sos);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        etContacts = findViewById(R.id.et_sos_contacts);
        rvHistory = findViewById(R.id.rv_sos_history);
        rvHistory.setLayoutManager(new LinearLayoutManager(this));
        historyAdapter = new SosHistoryAdapter();
        rvHistory.setAdapter(historyAdapter);

        Button btnTrigger = findViewById(R.id.btn_trigger_sos_main);
        btnTrigger.setOnClickListener(v -> triggerSosCountdown());

        Button btnCall112 = findViewById(R.id.btn_call_112);
        btnCall112.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"));
            startActivity(intent);
        });

        Button btnCall108 = findViewById(R.id.btn_call_108);
        btnCall108.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:108"));
            startActivity(intent);
        });

        Button btnSaveContacts = findViewById(R.id.btn_save_sos_contacts);
        btnSaveContacts.setOnClickListener(v -> saveContacts());
    }

    private void loadEmergencyContacts() {
        List<String> contacts = EmergencyContactManager.getEmergencyContacts(this);
        etContacts.setText(String.join(", ", contacts));
    }

    private void saveContacts() {
        String input = etContacts.getText().toString().trim();
        if (!input.isEmpty()) {
            List<String> list = Arrays.asList(input.split("\\s*,\\s*"));
            EmergencyContactManager.saveEmergencyContacts(this, list);
            Toast.makeText(this, "Emergency contacts saved", Toast.LENGTH_SHORT).show();
        }
    }

    private void triggerSosCountdown() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.SEND_SMS}, REQUEST_CODE_SEND_SMS);
            Toast.makeText(this, "⚠️ SEND_SMS permission is required before sending Emergency SOS alerts", Toast.LENGTH_LONG).show();
        }

        double lat = Double.NaN;
        double lon = Double.NaN;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            try {
                android.location.LocationManager lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
                if (lm != null) {
                    android.location.Location loc = lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER);
                    if (loc == null) loc = lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER);
                    if (loc != null) {
                        lat = loc.getLatitude();
                        lon = loc.getLongitude();
                    }
                }
            } catch (SecurityException ignored) {}
        }
        if (Double.isNaN(lat) || Double.isNaN(lon)) {
            Toast.makeText(this, "Location unavailable — please check GPS signal and try again", Toast.LENGTH_LONG).show();
            return;
        }

        String activeTripName = "No Active Trip";
        if (com.trevora.app.location.LocationRepository.getInstance().isTracking()) {
            com.trevora.app.data.local.entity.TripEntity lastTrip = com.trevora.app.trip.TripRepository.getInstance(this).getLastSavedTrip();
            if (lastTrip != null && lastTrip.title != null && !lastTrip.title.isEmpty()) {
                activeTripName = lastTrip.title;
            } else {
                activeTripName = "Active Trip Session";
            }
        }

        String locationAddress = String.format(Locale.US, "%.4f, %.4f", lat, lon);
        try {
            android.location.Geocoder geocoder = new android.location.Geocoder(this, Locale.getDefault());
            List<android.location.Address> addresses = geocoder.getFromLocation(lat, lon, 1);
            if (addresses != null && !addresses.isEmpty()) {
                String line = addresses.get(0).getAddressLine(0);
                if (line != null && !line.isEmpty()) {
                    locationAddress = line;
                }
            }
        } catch (Exception ignored) {}

        SosCountdownDialog dialog = new SosCountdownDialog(
                this,
                lat, lon,
                locationAddress,
                activeTripName,
                new SosCountdownDialog.SosListener() {
                    @Override
                    public void onSosTriggered(SosAlertEntity sosAlert) {
                        loadSosHistory();
                    }

                    @Override
                    public void onSosCancelled() {}
                }
        );
        dialog.show();
    }

    private void loadSosHistory() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = user != null ? user.getUid() : "anonymous";

        SosRepository.getInstance(this).getSosHistory(uid, new SosRepository.Callback<List<SosAlertEntity>>() {
            @Override
            public void onSuccess(List<SosAlertEntity> result) {
                historyAdapter.setItems(result);
            }

            @Override
            public void onError(Exception e) {}
        });
    }

    private static class SosHistoryAdapter extends RecyclerView.Adapter<SosHistoryAdapter.SosViewHolder> {

        private final List<SosAlertEntity> items = new ArrayList<>();

        public void setItems(List<SosAlertEntity> newItems) {
            items.clear();
            if (newItems != null) items.addAll(newItems);
            notifyDataSetChanged();
        }

        @NonNull
        @Override
        public SosViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(android.R.layout.simple_list_item_2, parent, false);
            return new SosViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull SosViewHolder holder, int position) {
            SosAlertEntity item = items.get(position);
            holder.text1.setText("🚨 SOS Alert - " + (item.dateString != null ? item.dateString : "Sent"));
            holder.text1.setTextColor(android.graphics.Color.parseColor("#DC2626"));
            holder.text1.setTypeface(null, android.graphics.Typeface.BOLD);

            holder.text2.setText("📍 " + (item.address != null ? item.address : "") +
                    " • 🔋 " + item.batteryLevel + "% • 📶 " + item.networkType + " • 🚗 " + item.tripName);
            holder.text2.setTextColor(android.graphics.Color.parseColor("#475569"));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }

        static class SosViewHolder extends RecyclerView.ViewHolder {
            TextView text1, text2;
            public SosViewHolder(@NonNull View itemView) {
                super(itemView);
                text1 = itemView.findViewById(android.R.id.text1);
                text2 = itemView.findViewById(android.R.id.text2);
            }
        }
    }
}
