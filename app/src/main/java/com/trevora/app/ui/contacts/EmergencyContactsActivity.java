package com.trevora.app.ui.contacts;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.EmergencyContactEntity;
import com.trevora.app.data.repository.EmergencyContactRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Activity presenting the Emergency Contacts module:
 * View, Add, Edit, Delete, Call, SMS, Share Live GPS Location, filter by relationship category
 * (Family, Friends, Doctor, Police, Ambulance, Roadside Assistance), and sync with Firebase.
 */
public class EmergencyContactsActivity extends AppCompatActivity implements EmergencyContactAdapter.OnContactActionListener {

    private EditText etSearch;
    private RecyclerView rvContacts;
    private EmergencyContactAdapter adapter;
    private LinearLayout layoutEmpty;

    private String currentQuery = "";
    private String currentCategory = "All";

    public static Intent newIntent(Context context) {
        return new Intent(context, EmergencyContactsActivity.class);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_emergency_contacts);

        bindViews();
        setupCategoryChips();
        loadContactsData();
    }

    private void bindViews() {
        Toolbar toolbar = findViewById(R.id.toolbar_contacts);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        etSearch = findViewById(R.id.et_search_contacts);
        layoutEmpty = findViewById(R.id.layout_empty_contacts);

        rvContacts = findViewById(R.id.rv_emergency_contacts);
        rvContacts.setLayoutManager(new LinearLayoutManager(this));
        adapter = new EmergencyContactAdapter(this);
        adapter.setListener(this);
        rvContacts.setAdapter(adapter);

        FloatingActionButton fabAdd = findViewById(R.id.fab_add_emergency_contact);
        fabAdd.setOnClickListener(v -> showAddEditContactDialog(null));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentQuery = s.toString();
                adapter.filterAndSort(currentQuery, currentCategory);
                updateEmptyState();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void setupCategoryChips() {
        Chip chipAll = findViewById(R.id.chip_contact_all);
        Chip chipFamily = findViewById(R.id.chip_contact_family);
        Chip chipFriends = findViewById(R.id.chip_contact_friends);
        Chip chipDoctor = findViewById(R.id.chip_contact_doctor);
        Chip chipPolice = findViewById(R.id.chip_contact_police);
        Chip chipAmbulance = findViewById(R.id.chip_contact_ambulance);
        Chip chipRoadside = findViewById(R.id.chip_contact_roadside);

        if (chipAll != null) chipAll.setOnClickListener(v -> setCategoryFilter("All"));
        if (chipFamily != null) chipFamily.setOnClickListener(v -> setCategoryFilter(EmergencyContactEntity.CATEGORY_FAMILY));
        if (chipFriends != null) chipFriends.setOnClickListener(v -> setCategoryFilter(EmergencyContactEntity.CATEGORY_FRIENDS));
        if (chipDoctor != null) chipDoctor.setOnClickListener(v -> setCategoryFilter(EmergencyContactEntity.CATEGORY_DOCTOR));
        if (chipPolice != null) chipPolice.setOnClickListener(v -> setCategoryFilter(EmergencyContactEntity.CATEGORY_POLICE));
        if (chipAmbulance != null) chipAmbulance.setOnClickListener(v -> setCategoryFilter(EmergencyContactEntity.CATEGORY_AMBULANCE));
        if (chipRoadside != null) chipRoadside.setOnClickListener(v -> setCategoryFilter(EmergencyContactEntity.CATEGORY_ROADSIDE));
    }

    private void setCategoryFilter(String category) {
        currentCategory = category;
        adapter.filterAndSort(currentQuery, currentCategory);
        updateEmptyState();
    }

    private void loadContactsData() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String userId = user != null ? user.getUid() : "anonymous";

        EmergencyContactRepository.getInstance(this).getContacts(userId, new EmergencyContactRepository.Callback<List<EmergencyContactEntity>>() {
            @Override
            public void onSuccess(List<EmergencyContactEntity> result) {
                adapter.setContacts(result);
                adapter.filterAndSort(currentQuery, currentCategory);
                updateEmptyState();
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(EmergencyContactsActivity.this, "Failed to load contacts", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateEmptyState() {
        if (adapter.getItemCount() == 0) {
            layoutEmpty.setVisibility(View.VISIBLE);
            rvContacts.setVisibility(View.GONE);
        } else {
            layoutEmpty.setVisibility(View.GONE);
            rvContacts.setVisibility(View.VISIBLE);
        }
    }

    private void showAddEditContactDialog(@Nullable EmergencyContactEntity existingContact) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_edit_contact, null);
        TextView tvTitle = dialogView.findViewById(R.id.tv_dialog_contact_title);
        EditText etName = dialogView.findViewById(R.id.et_dialog_contact_name);
        Spinner spinnerCategory = dialogView.findViewById(R.id.spinner_dialog_contact_category);
        EditText etPhone = dialogView.findViewById(R.id.et_dialog_contact_phone);
        Spinner spinnerPriority = dialogView.findViewById(R.id.spinner_dialog_contact_priority);

        tvTitle.setText(existingContact == null ? "👤 Add Emergency Contact" : "✏️ Edit Contact");

        String[] categories = {
                EmergencyContactEntity.CATEGORY_FAMILY,
                EmergencyContactEntity.CATEGORY_FRIENDS,
                EmergencyContactEntity.CATEGORY_DOCTOR,
                EmergencyContactEntity.CATEGORY_POLICE,
                EmergencyContactEntity.CATEGORY_AMBULANCE,
                EmergencyContactEntity.CATEGORY_ROADSIDE
        };

        String[] priorities = {
                "High Priority (1)",
                "Medium Priority (2)",
                "Low Priority (3)"
        };

        ArrayAdapter<String> catAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categories);
        spinnerCategory.setAdapter(catAdapter);

        ArrayAdapter<String> prioAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, priorities);
        spinnerPriority.setAdapter(prioAdapter);

        if (existingContact != null) {
            etName.setText(existingContact.name);
            etPhone.setText(existingContact.phoneNumber);

            for (int i = 0; i < categories.length; i++) {
                if (categories[i].equalsIgnoreCase(existingContact.relationship)) {
                    spinnerCategory.setSelection(i);
                    break;
                }
            }
            spinnerPriority.setSelection(Math.max(0, existingContact.priority - 1));
        }

        new AlertDialog.Builder(this)
                .setView(dialogView)
                .setPositiveButton(existingContact == null ? "Add Contact" : "Save Changes", (dialog, which) -> {
                    String name = etName.getText().toString().trim();
                    String phone = etPhone.getText().toString().trim();

                    if (name.isEmpty() || phone.isEmpty()) {
                        Toast.makeText(this, "Name and Phone Number are required", Toast.LENGTH_SHORT).show();
                        return;
                    }

                    String category = categories[spinnerCategory.getSelectedItemPosition()];
                    int priority = spinnerPriority.getSelectedItemPosition() + 1;

                    FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                    String uid = user != null ? user.getUid() : "anonymous";

                    EmergencyContactEntity contact = existingContact != null ? existingContact : new EmergencyContactEntity();
                    contact.userId = uid;
                    contact.name = name;
                    contact.phoneNumber = phone;
                    contact.relationship = category;
                    contact.priority = priority;
                    contact.lastUpdatedMs = System.currentTimeMillis();

                    EmergencyContactRepository.getInstance(this).saveContact(contact, new EmergencyContactRepository.SimpleCallback() {
                        @Override
                        public void onSuccess() {
                            Toast.makeText(EmergencyContactsActivity.this, "Saved emergency contact " + name, Toast.LENGTH_SHORT).show();
                            loadContactsData();
                        }

                        @Override
                        public void onError(Exception e) {
                            Toast.makeText(EmergencyContactsActivity.this, "Error saving contact", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---- OnContactActionListener Callbacks -------------------------

    @Override
    public void onCallClick(EmergencyContactEntity contact) {
        if (contact.phoneNumber != null && !contact.phoneNumber.isEmpty()) {
            Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + contact.phoneNumber));
            startActivity(dialIntent);
        } else {
            Toast.makeText(this, "Phone number missing", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onSmsClick(EmergencyContactEntity contact) {
        if (contact.phoneNumber != null && !contact.phoneNumber.isEmpty()) {
            Intent smsIntent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + contact.phoneNumber));
            smsIntent.putExtra("sms_body", "🚨 EMERGENCY ALERT: Please contact me immediately!");
            startActivity(smsIntent);
        }
    }

    @Override
    public void onShareLocationClick(EmergencyContactEntity contact) {
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            try {
                android.location.LocationManager lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
                if (lm != null) {
                    android.location.Location loc = lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER);
                    if (loc == null) loc = lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER);
                    if (loc != null) {
                        double lat = loc.getLatitude();
                        double lon = loc.getLongitude();
                        String osmUrl = String.format(Locale.US, "https://www.openstreetmap.org/?mlat=%.6f&mlon=%.6f#map=16/%.6f/%.6f", lat, lon, lat, lon);
                        String text = String.format(Locale.US, "📍 EMERGENCY LOCATION SHARE for %s:\nCoordinates: %.6f, %.6f\nOpenStreetMap Link: %s",
                                contact.name, lat, lon, osmUrl);

                        Intent shareIntent = new Intent(Intent.ACTION_SEND);
                        shareIntent.setType("text/plain");
                        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Emergency Location Share");
                        shareIntent.putExtra(Intent.EXTRA_TEXT, text);
                        startActivity(Intent.createChooser(shareIntent, "Share Location with " + contact.name));
                        return;
                    }
                }
            } catch (SecurityException ignored) {}
        }
        Toast.makeText(this, "Location unavailable — enable GPS to share location", Toast.LENGTH_LONG).show();
    }

    @Override
    public void onEditClick(EmergencyContactEntity contact) {
        showAddEditContactDialog(contact);
    }

    @Override
    public void onDeleteClick(EmergencyContactEntity contact) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Emergency Contact")
                .setMessage("Remove " + contact.name + " from emergency contacts?")
                .setPositiveButton("Delete", (dialog, which) -> {
                    EmergencyContactRepository.getInstance(this).deleteContact(contact, new EmergencyContactRepository.SimpleCallback() {
                        @Override
                        public void onSuccess() {
                            Toast.makeText(EmergencyContactsActivity.this, "Contact removed", Toast.LENGTH_SHORT).show();
                            loadContactsData();
                        }

                        @Override
                        public void onError(Exception e) {
                            Toast.makeText(EmergencyContactsActivity.this, "Error deleting contact", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
