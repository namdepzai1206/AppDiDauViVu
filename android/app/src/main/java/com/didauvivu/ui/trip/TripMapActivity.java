package com.didauvivu.ui.trip;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.didauvivu.R;
import com.didauvivu.data.local.ItineraryItemEntity;
import com.didauvivu.data.local.TripEntity;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.dto.Phase4Dtos;
import com.didauvivu.data.repository.TripRepository;
import com.didauvivu.ui.auth.LoginActivity;
import com.didauvivu.util.MotionHelper;
import com.didauvivu.util.NetworkUtils;
import com.didauvivu.util.SessionManager;

import org.maplibre.android.MapLibre;
import org.maplibre.android.annotations.MarkerOptions;
import org.maplibre.android.annotations.PolylineOptions;
import org.maplibre.android.camera.CameraPosition;
import org.maplibre.android.camera.CameraUpdateFactory;
import org.maplibre.android.geometry.LatLng;
import org.maplibre.android.maps.MapLibreMap;
import org.maplibre.android.maps.MapView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TripMapActivity extends AppCompatActivity {

    public static final String EXTRA_TRIP_ID = "trip_id";
    private static final String OPENFREEMAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty";

    private MapView mapView;
    private MapLibreMap mapLibreMap;
    private TextView tvWeatherTemp;
    private TextView tvWeatherCard;
    private TextView tvSelectedPlace;
    private TextView tvSelectedMeta;
    private Button btnDirections;
    private LinearLayout llMapDayPills;

    private TripEntity currentTrip;
    private List<ItineraryItemEntity> currentItems;
    private int selectedDayFilter = 0; // 0 = Tất cả
    private double selectedLat;
    private double selectedLng;
    private String selectedLabel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SessionManager sessionManager = new SessionManager(this);
        if (!sessionManager.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        long tripId = getIntent().getLongExtra(EXTRA_TRIP_ID, -1L);
        if (tripId <= 0) {
            finish();
            return;
        }

        MapLibre.getInstance(this);
        setContentView(R.layout.activity_trip_map);

        View floatingTopBar = findViewById(R.id.floatingTopBar);
        View bottomCapsule = findViewById(R.id.bottomCapsule);
        ImageButton btnBackMap = findViewById(R.id.btnBackMap);
        llMapDayPills = findViewById(R.id.llMapDayPills);
        tvWeatherTemp = findViewById(R.id.tvWeatherTemp);
        tvWeatherCard = findViewById(R.id.tvWeatherCard);
        tvSelectedPlace = findViewById(R.id.tvSelectedPlace);
        tvSelectedMeta = findViewById(R.id.tvSelectedMeta);
        btnDirections = findViewById(R.id.btnDirections);
        mapView = findViewById(R.id.mapView);
        mapView.onCreate(savedInstanceState);

        MotionHelper.staggerEnter(floatingTopBar, bottomCapsule);
        MotionHelper.attachPressScale(btnBackMap);
        MotionHelper.attachPressScale(btnDirections);

        btnBackMap.setOnClickListener(v -> finish());
        btnDirections.setOnClickListener(v -> openExternalDirections(selectedLat, selectedLng, selectedLabel));

        mapView.getMapAsync(map -> {
            this.mapLibreMap = map;
            map.setStyle(OPENFREEMAP_STYLE_URL, style -> renderMarkers());
            map.setOnMarkerClickListener(marker -> {
                LatLng pos = marker.getPosition();
                showSelectedPlace(pos.getLatitude(), pos.getLongitude(), marker.getTitle(), marker.getSnippet());
                return false;
            });
        });

        TripRepository repo = new TripRepository(this);
        repo.observeTrip(tripId).observe(this, trip -> {
            currentTrip = trip;
            if (trip != null && trip.destination != null && NetworkUtils.isOnline(this)) {
                loadWeather(trip.destination);
            } else if (!NetworkUtils.isOnline(this)) {
                tvWeatherCard.setText("Ngoại tuyến — không thể cập nhật");
            }
            renderMarkers();
        });
        repo.observeItinerary(tripId).observe(this, items -> {
            currentItems = items;
            renderDayFilterPills();
            renderMarkers();
        });
    }

    private void renderDayFilterPills() {
        llMapDayPills.removeAllViews();
        Set<Integer> days = new LinkedHashSet<>();
        days.add(0); // Tất cả
        if (currentItems != null) {
            for (ItineraryItemEntity item : currentItems) {
                days.add(item.dayNumber);
            }
        }
        float d = getResources().getDisplayMetrics().density;
        for (int day : days) {
            boolean active = (day == selectedDayFilter);
            TextView pill = new TextView(this);
            pill.setText(day == 0 ? "Tất cả" : ("Ngày " + day));
            pill.setTextSize(12f);
            pill.setTypeface(null, Typeface.BOLD);
            pill.setGravity(Gravity.CENTER);
            pill.setBackgroundResource(active ? R.drawable.bg_pill_ink : R.drawable.bg_pill_outlined);
            pill.setTextColor(getColor(active ? R.color.gallery_white : R.color.slate));
            pill.setPadding((int) (14 * d), (int) (6 * d), (int) (14 * d), (int) (6 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    (int) (32 * d)
            );
            lp.setMarginEnd((int) (6 * d));
            pill.setLayoutParams(lp);
            pill.setOnClickListener(v -> {
                selectedDayFilter = day;
                renderDayFilterPills();
                renderMarkers();
            });
            llMapDayPills.addView(pill);
        }
    }

    private void renderMarkers() {
        if (mapLibreMap == null) return;
        mapLibreMap.clear();
        LatLng focus = null;
        List<LatLng> routePoints = new ArrayList<>();

        if (currentItems != null) {
            for (ItineraryItemEntity item : currentItems) {
                if (selectedDayFilter > 0 && item.dayNumber != selectedDayFilter) continue;
                if (item.latitude != null && item.longitude != null) {
                    LatLng pos = new LatLng(item.latitude, item.longitude);
                    routePoints.add(pos);
                    String title = "Ngày " + item.dayNumber + ": " + item.placeName;
                    mapLibreMap.addMarker(new MarkerOptions()
                            .position(pos)
                            .title(title)
                            .snippet(item.timeSlot));
                    if (focus == null) {
                        focus = pos;
                        showSelectedPlace(item.latitude, item.longitude, item.placeName, "Ngày " + item.dayNumber + " · " + item.timeSlot);
                    }
                }
            }
        }
        if (routePoints.size() >= 2) {
            mapLibreMap.addPolyline(new PolylineOptions()
                    .addAll(routePoints)
                    .color(Color.parseColor("#1D1D1F"))
                    .width(2.5f));
        }
        if (focus == null && currentTrip != null && currentTrip.latitude != null && currentTrip.longitude != null) {
            focus = new LatLng(currentTrip.latitude, currentTrip.longitude);
            showSelectedPlace(currentTrip.latitude, currentTrip.longitude, currentTrip.destination, "Điểm đến chính");
        }
        if (focus == null) {
            focus = new LatLng(16.0544, 108.2022);
        }
        CameraPosition position = new CameraPosition.Builder()
                .target(focus)
                .zoom(12.5)
                .build();
        mapLibreMap.moveCamera(CameraUpdateFactory.newCameraPosition(position));
    }

    private void showSelectedPlace(double lat, double lng, String label, String meta) {
        selectedLat = lat;
        selectedLng = lng;
        selectedLabel = label != null ? label : "Điểm đến";
        tvSelectedPlace.setText(selectedLabel);
        tvSelectedMeta.setText(meta != null && !meta.isEmpty() ? meta : String.format(Locale.US, "%.4f, %.4f", lat, lng));
        btnDirections.setEnabled(true);
    }

    private void openExternalDirections(double lat, double lng, String label) {
        String encodedLabel = Uri.encode(label != null ? label : "Điểm đến");
        Uri geoUri = Uri.parse("geo:" + lat + "," + lng + "?q=" + lat + "," + lng + "(" + encodedLabel + ")");
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, geoUri);
        try {
            startActivity(mapIntent);
        } catch (ActivityNotFoundException ex) {
            Uri webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + lat + "," + lng);
            startActivity(new Intent(Intent.ACTION_VIEW, webUri));
        }
    }

    private void loadWeather(String city) {
        RetrofitClient.getApiService(this).getWeather(city).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Phase4Dtos.WeatherResponse> call, Response<Phase4Dtos.WeatherResponse> response) {
                if (response.isSuccessful() && response.body() != null) {
                    Phase4Dtos.WeatherResponse w = response.body();
                    tvWeatherTemp.setText(String.format(Locale.US, "%.0f°C", w.temperatureCelsius));
                    tvWeatherCard.setText(String.format(Locale.US,
                            "Độ ẩm %d%% · %s · Gió %.1f m/s",
                            w.humidity, w.description, w.windSpeed));
                } else {
                    tvWeatherTemp.setText("—°C");
                    tvWeatherCard.setText("Thời tiết " + city + ": chưa sẵn sàng");
                }
            }

            @Override
            public void onFailure(Call<Phase4Dtos.WeatherResponse> call, Throwable t) {
                tvWeatherTemp.setText("—°C");
                tvWeatherCard.setText("Không tải được thời tiết");
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (mapView != null) mapView.onStart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapView != null) mapView.onPause();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (mapView != null) mapView.onStop();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (mapView != null) mapView.onSaveInstanceState(outState);
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        if (mapView != null) mapView.onLowMemory();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (mapView != null) mapView.onDestroy();
    }
}
