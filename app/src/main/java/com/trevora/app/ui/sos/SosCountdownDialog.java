package com.trevora.app.ui.sos;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.SosAlertEntity;
import com.trevora.app.data.repository.SosRepository;
import com.trevora.app.sos.EmergencyContactManager;
import java.util.List;
import java.util.Locale;
import android.Manifest;
import android.content.pm.PackageManager;
import androidx.core.content.ContextCompat;

/**
 * Dialog presenting the 5-Second Emergency SOS Countdown Timer with cancellation
 * and direct emergency calling functionality.
 */
public class SosCountdownDialog {

    public interface SosListener {
        void onSosTriggered(SosAlertEntity sosAlert);
        void onSosCancelled();
    }

    private final Context context;
    private final double lat;
    private final double lon;
    private final String address;
    private final String tripName;
    private final SosListener listener;

    private AlertDialog dialog;
    private CountDownTimer countDownTimer;
    private boolean isCancelled = false;

    public SosCountdownDialog(@NonNull Context context, double lat, double lon, String address, String tripName, SosListener listener) {
        this.context = context;
        this.lat = lat;
        this.lon = lon;
        this.address = address != null ? address : "Current GPS Location";
        this.tripName = tripName != null ? tripName : "No Active Trip";
        this.listener = listener;
    }

    public void show() {
        int battery = EmergencyContactManager.getBatteryPercentage(context);
        String network = EmergencyContactManager.getNetworkStatus(context);

        View view = LayoutInflater.from(context).inflate(R.layout.dialog_sos_countdown, null);
        TextView tvSeconds = view.findViewById(R.id.tv_sos_countdown_seconds);
        TextView tvSummary = view.findViewById(R.id.tv_sos_details_summary);
        Button btnCancel = view.findViewById(R.id.btn_cancel_sos);
        Button btnCall = view.findViewById(R.id.btn_call_emergency);

        String batteryStr = battery >= 0 ? (battery + "%") : "Unavailable";
        String netStr = network != null && !network.isEmpty() ? network : "Unavailable";

        tvSummary.setText(String.format(Locale.US,
                "📍 GPS Location: %.4f, %.4f (%s)\n🔋 Battery: %s • 📶 Network: %s\n🚗 Active Trip: %s",
                lat, lon, address, batteryStr, netStr, tripName));

        dialog = new AlertDialog.Builder(context)
                .setView(view)
                .setCancelable(false)
                .create();

        btnCancel.setOnClickListener(v -> cancelSos());

        btnCall.setOnClickListener(v -> {
            cancelSos();
            Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"));
            context.startActivity(dialIntent);
        });

        dialog.show();

        startCountdown(tvSeconds, battery, network);
    }

    private void startCountdown(TextView tvSeconds, int battery, String network) {
        countDownTimer = new CountDownTimer(5000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (isCancelled) return;
                long seconds = (millisUntilFinished / 1000) + 1;
                tvSeconds.setText(String.valueOf(seconds));
            }

            @Override
            public void onFinish() {
                if (isCancelled) return;
                tvSeconds.setText("0");
                executeSosDispatch(battery, network);
                if (dialog != null && dialog.isShowing()) {
                    dialog.dismiss();
                }
            }
        }.start();
    }

    private void cancelSos() {
        isCancelled = true;
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
        Toast.makeText(context, "❌ Emergency SOS Cancelled", Toast.LENGTH_SHORT).show();
        if (listener != null) listener.onSosCancelled();
    }

    private void executeSosDispatch(int battery, String network) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            showPermissionDeniedDialog();
            return;
        }

        List<String> contacts = EmergencyContactManager.getEmergencyContacts(context);
        String contactsJoined = String.join(", ", contacts);

        String payload = EmergencyContactManager.buildSosMessagePayload(lat, lon, address, tripName, battery, network);
        boolean sentSms = EmergencyContactManager.sendSmsBroadcast(context, contacts, payload);

        if (!sentSms) {
            Toast.makeText(context, "⚠️ SMS alert failed to send — verify emergency contacts have valid numbers and SMS permission is granted", Toast.LENGTH_LONG).show();
        }

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = user != null ? user.getUid() : "anonymous";

        String osmUrl = String.format(Locale.US, "https://www.openstreetmap.org/?mlat=%.6f&mlon=%.6f#map=16/%.6f/%.6f", lat, lon, lat, lon);

        SosAlertEntity alert = new SosAlertEntity(uid, lat, lon, address, osmUrl, battery, network, tripName, contactsJoined);
        alert.status = sentSms ? "SENT" : "FAILED";

        SosRepository.getInstance(context).saveSosAlert(alert, new SosRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                if (sentSms) {
                    Toast.makeText(context, "🚨 SOS Emergency Alert Sent to " + contacts.size() + " Contacts!", Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(context, "⚠️ Emergency SOS Alert Logged but SMS Send Failed", Toast.LENGTH_LONG).show();
                }
                if (listener != null) listener.onSosTriggered(alert);
            }

            @Override
            public void onError(Exception e) {
                Toast.makeText(context, "🚨 SOS Alert Logged (Local Cache)", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showPermissionDeniedDialog() {
        new AlertDialog.Builder(context)
                .setTitle("🚨 SMS Permission Required")
                .setMessage("Emergency SMS alerts cannot be sent because the SEND_SMS permission is not granted. Please allow SMS permissions in system Settings to notify your emergency contacts.")
                .setPositiveButton("Open Settings", (dialogInterface, i) -> {
                    try {
                        Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                        intent.setData(Uri.parse("package:" + context.getPackageName()));
                        context.startActivity(intent);
                    } catch (Exception ignored) {}
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
