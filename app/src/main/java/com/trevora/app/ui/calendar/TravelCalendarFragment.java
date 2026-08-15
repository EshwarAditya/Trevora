package com.trevora.app.ui.calendar;

import android.os.Bundle;
import android.view.GestureDetector;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AnimationUtils;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.trevora.app.R;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.trip.TripRepository;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * TravelCalendarFragment providing a Material Calendar interface with green trip indicators,
 * today's highlighted circle, swipe month navigation, single vs multi-trip bottom sheet tap handling,
 * and complete Trip Details dialog.
 */
public class TravelCalendarFragment extends Fragment implements CalendarDayAdapter.OnDayClickListener, TripListAdapter.OnTripClickListener {

    private TextView tvMonthYear;
    private ImageButton btnPrevMonth;
    private ImageButton btnNextMonth;

    private View cardCalendarContainer;
    private RecyclerView rvCalendarGrid;
    private CalendarDayAdapter calendarDayAdapter;

    private TextView tvSelectedDateTitle;
    private RecyclerView rvDayTrips;
    private TripListAdapter tripListAdapter;

    private View layoutEmptyTrips;
    private ProgressBar progressLoading;

    private Calendar currentCalendar;
    private String selectedDateString; // "yyyy-MM-dd"
    private final Set<String> tripDatesSet = new HashSet<>();

    private TripRepository tripRepository;
    private GestureDetector gestureDetector;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_travel_calendar, container, false);

        tripRepository = TripRepository.getInstance(requireContext());
        currentCalendar = Calendar.getInstance();

        tvMonthYear = view.findViewById(R.id.tv_month_year);
        btnPrevMonth = view.findViewById(R.id.btn_prev_month);
        btnNextMonth = view.findViewById(R.id.btn_next_month);

        View btnBackCalendar = view.findViewById(R.id.btn_back_calendar);
        if (btnBackCalendar != null) {
            btnBackCalendar.setOnClickListener(v -> {
                try {
                    androidx.navigation.Navigation.findNavController(v).navigateUp();
                } catch (Exception e) {
                    requireActivity().onBackPressed();
                }
            });
        }

        View btnCalendarNotif = view.findViewById(R.id.btn_calendar_notif);
        if (btnCalendarNotif != null) {
            btnCalendarNotif.setOnClickListener(v ->
                    startActivity(new android.content.Intent(requireContext(), com.trevora.app.ui.proximity.TouristAlertSettingsActivity.class)));
        }

        cardCalendarContainer = view.findViewById(R.id.rv_calendar_grid).getParent() != null
                ? (View) view.findViewById(R.id.rv_calendar_grid).getParent()
                : view;

        rvCalendarGrid = view.findViewById(R.id.rv_calendar_grid);
        tvSelectedDateTitle = view.findViewById(R.id.tv_selected_date_title);
        rvDayTrips = view.findViewById(R.id.rv_day_trips);
        layoutEmptyTrips = view.findViewById(R.id.layout_empty_trips);
        progressLoading = view.findViewById(R.id.progress_loading);

        // Setup Calendar 7-column Grid RecyclerView
        rvCalendarGrid.setLayoutManager(new GridLayoutManager(requireContext(), 7));
        calendarDayAdapter = new CalendarDayAdapter(requireContext(), this);
        rvCalendarGrid.setAdapter(calendarDayAdapter);

        // Setup Selected Day Trips RecyclerView
        rvDayTrips.setLayoutManager(new LinearLayoutManager(requireContext()));
        tripListAdapter = new TripListAdapter(requireContext(), this);
        rvDayTrips.setAdapter(tripListAdapter);

        // Month Navigation Buttons
        btnPrevMonth.setOnClickListener(v -> navigatePreviousMonth());
        btnNextMonth.setOnClickListener(v -> navigateNextMonth());

        // Attach Swipe Gesture Detection to Calendar Grid
        setupSwipeNavigation();

        // Set default selected date to today
        selectedDateString = TripEntity.formatDateString(System.currentTimeMillis());

        // Sync from Firestore & load Room DB cache
        loadTripDatesAndCalendar();
        syncTripsFromFirestore();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadTripDatesAndCalendar();
    }

    private void navigatePreviousMonth() {
        currentCalendar.add(Calendar.MONTH, -1);
        rvCalendarGrid.startAnimation(AnimationUtils.loadAnimation(requireContext(), android.R.anim.slide_in_left));
        updateCalendarMonthView();
    }

    private void navigateNextMonth() {
        currentCalendar.add(Calendar.MONTH, 1);
        rvCalendarGrid.startAnimation(AnimationUtils.loadAnimation(requireContext(), android.R.anim.fade_in));
        updateCalendarMonthView();
    }

    private void setupSwipeNavigation() {
        gestureDetector = new GestureDetector(requireContext(), new GestureDetector.SimpleOnGestureListener() {
            private static final int SWIPE_THRESHOLD = 100;
            private static final int SWIPE_VELOCITY_THRESHOLD = 100;

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) return false;
                float diffX = e2.getX() - e1.getX();
                float diffY = e2.getY() - e1.getY();

                if (Math.abs(diffX) > Math.abs(diffY)) {
                    if (Math.abs(diffX) > SWIPE_THRESHOLD && Math.abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                        if (diffX > 0) {
                            // Swipe Right -> Prev Month
                            navigatePreviousMonth();
                        } else {
                            // Swipe Left -> Next Month
                            navigateNextMonth();
                        }
                        return true;
                    }
                }
                return false;
            }
        });

        rvCalendarGrid.setOnTouchListener((v, event) -> gestureDetector.onTouchEvent(event));
    }

    private void syncTripsFromFirestore() {
        if (tripRepository != null) {
            tripRepository.syncTripsFromFirestore(new TripRepository.SyncCallback() {
                @Override
                public void onSuccess() {
                    if (isAdded()) {
                        loadTripDatesAndCalendar();
                    }
                }

                @Override
                public void onError(Exception e) {
                    // Retain local Room DB cache when offline
                }
            });
        }
    }

    private void loadTripDatesAndCalendar() {
        progressLoading.setVisibility(View.VISIBLE);
        tripRepository.getTripDates(new TripRepository.GetTripDatesCallback() {
            @Override
            public void onSuccess(List<String> dates) {
                if (!isAdded()) return;
                progressLoading.setVisibility(View.GONE);

                tripDatesSet.clear();
                if (dates != null) {
                    tripDatesSet.addAll(dates);
                }

                updateCalendarMonthView();
                loadTripsForSelectedDate(selectedDateString, false);
            }

            @Override
            public void onError(Exception e) {
                if (!isAdded()) return;
                progressLoading.setVisibility(View.GONE);
                updateCalendarMonthView();
                loadTripsForSelectedDate(selectedDateString, false);
            }
        });
    }

    private void updateCalendarMonthView() {
        SimpleDateFormat sdf = new SimpleDateFormat("MMMM yyyy", Locale.US);
        tvMonthYear.setText(sdf.format(currentCalendar.getTime()));

        List<CalendarDayModel> daysList = generateDaysForMonth(currentCalendar);
        calendarDayAdapter.setDays(daysList);
    }

    private List<CalendarDayModel> generateDaysForMonth(Calendar calendar) {
        List<CalendarDayModel> days = new ArrayList<>();
        Calendar cal = (Calendar) calendar.clone();

        cal.set(Calendar.DAY_OF_MONTH, 1);
        int month = cal.get(Calendar.MONTH);
        int year = cal.get(Calendar.YEAR);
        int firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1; // 0 = Sun

        Calendar todayCal = Calendar.getInstance();
        int todayDay = todayCal.get(Calendar.DAY_OF_MONTH);
        int todayMonth = todayCal.get(Calendar.MONTH);
        int todayYear = todayCal.get(Calendar.YEAR);

        // Leading empty slots for previous month padding
        for (int i = 0; i < firstDayOfWeek; i++) {
            days.add(new CalendarDayModel(-1, month, year, "", false, false, false, false));
        }

        int maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

        for (int dayNumber = 1; dayNumber <= maxDays; dayNumber++) {
            cal.set(Calendar.DAY_OF_MONTH, dayNumber);
            String dateStr = dateFormat.format(cal.getTime());

            boolean isToday = (dayNumber == todayDay && month == todayMonth && year == todayYear);
            boolean hasTrip = tripDatesSet.contains(dateStr);
            boolean isSelected = dateStr.equals(selectedDateString);

            days.add(new CalendarDayModel(dayNumber, month, year, dateStr, true, isToday, hasTrip, isSelected));
        }

        return days;
    }

    @Override
    public void onDayClick(CalendarDayModel dayModel) {
        if (dayModel == null || dayModel.getDateString() == null) return;

        this.selectedDateString = dayModel.getDateString();
        // User tapped date -> check single vs multi trip logic!
        loadTripsForSelectedDate(selectedDateString, true);
    }

    private void loadTripsForSelectedDate(String dateString, boolean openBottomSheetOrDetailOnTap) {
        progressLoading.setVisibility(View.VISIBLE);

        // Format user-friendly section title
        try {
            SimpleDateFormat parseFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Date date = parseFormat.parse(dateString);
            SimpleDateFormat displayFormat = new SimpleDateFormat("EEE, MMM dd, yyyy", Locale.US);
            if (date != null) {
                tvSelectedDateTitle.setText("Trip Records — " + displayFormat.format(date));
            }
        } catch (Exception e) {
            tvSelectedDateTitle.setText("Trip Records — " + dateString);
        }

        tripRepository.getTripsByDate(dateString, new TripRepository.GetTripsCallback() {
            @Override
            public void onSuccess(List<TripEntity> trips) {
                if (!isAdded()) return;
                progressLoading.setVisibility(View.GONE);

                if (trips == null || trips.isEmpty()) {
                    tripListAdapter.setTrips(new ArrayList<>());
                    layoutEmptyTrips.setVisibility(View.VISIBLE);
                    rvDayTrips.setVisibility(View.GONE);
                } else {
                    layoutEmptyTrips.setVisibility(View.GONE);
                    rvDayTrips.setVisibility(View.VISIBLE);
                    tripListAdapter.setTrips(trips);

                    if (openBottomSheetOrDetailOnTap) {
                        if (trips.size() == 1) {
                            // Single Trip -> Open Trip Details directly
                            openTripDetails(trips.get(0));
                        } else {
                            // Multiple Trips -> Display Material Design Bottom Sheet
                            showMultiTripsBottomSheet(dateString, trips);
                        }
                    }
                }
            }

            @Override
            public void onError(Exception e) {
                if (!isAdded()) return;
                progressLoading.setVisibility(View.GONE);
                Toast.makeText(requireContext(), "Failed to load trips", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showMultiTripsBottomSheet(String dateStr, List<TripEntity> trips) {
        TripsBottomSheetDialog dialog = new TripsBottomSheetDialog(requireContext(), dateStr, trips, this::openTripDetails);
        dialog.show();
    }

    private void openTripDetails(TripEntity trip) {
        if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
        if (trip != null && isAdded()) {
            TripDetailBottomSheetDialog dialog = new TripDetailBottomSheetDialog(requireContext(), trip);
            dialog.setOnTripActionListener(new TripDetailBottomSheetDialog.OnTripActionListener() {
                @Override
                public void onTripUpdated() {
                    loadTripDatesAndCalendar();
                }

                @Override
                public void onTripDeleted() {
                    loadTripDatesAndCalendar();
                }
            });
            dialog.show();
        }
    }

    @Override
    public void onTripClick(TripEntity trip) {
        openTripDetails(trip);
    }

    @Override
    public void onFavoriteToggle(TripEntity trip, boolean newFavoriteState) {
        if (com.trevora.app.auth.GuestModePrompt.showIfGuest(requireContext(), null)) return;
        if (trip != null && tripRepository != null) {
            tripRepository.toggleFavorite(trip.id, newFavoriteState, null);
        }
    }
}
