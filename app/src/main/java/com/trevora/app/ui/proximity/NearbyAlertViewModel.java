package com.trevora.app.ui.proximity;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.trevora.app.data.local.entity.NearbyAlertEntity;
import com.trevora.app.data.repository.NearbyAlertRepository;
import com.trevora.app.location.TouristProximityDetector;

import java.util.List;

/**
 * ViewModel for In-App Nearby Tourist Alerts feature.
 */
public class NearbyAlertViewModel extends AndroidViewModel {

    private final NearbyAlertRepository repository;
    private final LiveData<List<NearbyAlertEntity>> activeAlerts;

    public NearbyAlertViewModel(@NonNull Application application) {
        super(application);
        repository = NearbyAlertRepository.getInstance(application);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String uid = user != null ? user.getUid() : "anonymous";
        activeAlerts = repository.getActiveAlertsForUser(uid);
    }

    public LiveData<List<NearbyAlertEntity>> getActiveAlerts() {
        return activeAlerts;
    }

    public void dismissAlert(String alertId) {
        if (alertId != null) {
            repository.dismissAlert(alertId);
        }
    }

    public double getProximityRadiusKm() {
        return TouristProximityDetector.getProximityRadiusKm(getApplication());
    }

    public void setProximityRadiusKm(double radiusKm) {
        TouristProximityDetector.setProximityRadiusKm(getApplication(), radiusKm);
    }
}
