package com.didauvivu.ui.trip;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.didauvivu.BuildConfig;
import com.didauvivu.R;
import com.didauvivu.data.local.ItineraryItemEntity;
import com.didauvivu.data.local.TripEntity;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.StompWebSocketClient;
import com.didauvivu.data.remote.dto.AiDtos;
import com.didauvivu.data.remote.dto.TripDtos;
import com.didauvivu.data.repository.TripRepository;
import com.didauvivu.ui.auth.LoginActivity;
import com.didauvivu.util.NetworkUtils;
import com.didauvivu.util.SessionManager;

import java.math.BigDecimal;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TripDetailActivity extends AppCompatActivity {

    public static final String EXTRA_TRIP_ID = "trip_id";

    private SessionManager sessionManager;
    private TripRepository tripRepository;
    private StompWebSocketClient stompClient;
    private long tripId;
    private boolean online;
    private boolean isRefreshing;

    private TextView tvTripHeader;
    private TextView tvTripMeta;
    private Button btnAddItem;
    private LinearLayout llItinerary;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);
        if (!sessionManager.isLoggedIn()) {
            goToLogin();
            return;
        }
        tripId = getIntent().getLongExtra(EXTRA_TRIP_ID, -1L);
        if (tripId <= 0) {
            finish();
            return;
        }
        setContentView(R.layout.activity_trip_detail);

        TextView offlineBanner = findViewById(R.id.tvOfflineBanner);
        tvTripHeader = findViewById(R.id.tvTripHeader);
        tvTripMeta = findViewById(R.id.tvTripMeta);
        btnAddItem = findViewById(R.id.btnAddItem);
        Button btnOpenMap = findViewById(R.id.btnOpenMap);
        Button btnOpenBudget = findViewById(R.id.btnOpenBudget);
        llItinerary = findViewById(R.id.llItinerary);

        online = NetworkUtils.isOnline(this);
        offlineBanner.setVisibility(online ? View.GONE : View.VISIBLE);
        btnAddItem.setEnabled(online);

        tripRepository = new TripRepository(this);
        tripRepository.observeTrip(tripId).observe(this, this::renderTripHeader);
        tripRepository.observeItinerary(tripId).observe(this, this::renderItinerary);

        if (online) {
            refreshDetail();
            connectStomp();
        }

        btnAddItem.setOnClickListener(v -> showAddItemDialog());
        btnOpenMap.setOnClickListener(v -> {
            Intent i = new Intent(this, TripMapActivity.class);
            i.putExtra(TripMapActivity.EXTRA_TRIP_ID, tripId);
            startActivity(i);
        });
        btnOpenBudget.setOnClickListener(v -> {
            Intent i = new Intent(this, BudgetChecklistActivity.class);
            i.putExtra(BudgetChecklistActivity.EXTRA_TRIP_ID, tripId);
            startActivity(i);
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (stompClient != null) {
            stompClient.disconnect();
        }
    }

    private void refreshDetail() {
        if (isRefreshing) return;
        isRefreshing = true;
        tripRepository.refreshTripDetail(tripId, new TripRepository.ActionCallback() {
            @Override
            public void onSuccess() {
                isRefreshing = false;
            }

            @Override
            public void onUnauthorized() {
                isRefreshing = false;
                runOnUiThread(() -> {
                    sessionManager.clear();
                    goToLogin();
                });
            }

            @Override
            public void onError(String message) {
                isRefreshing = false;
                runOnUiThread(() -> Toast.makeText(TripDetailActivity.this, "Lỗi đồng bộ: " + message, Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void connectStomp() {
        stompClient = new StompWebSocketClient(
                RetrofitClient.getOkHttpClient(this),
                BuildConfig.WS_URL,
                new StompWebSocketClient.MessageListener() {
                    @Override
                    public void onConnected() {
                        stompClient.subscribe("/topic/trips/" + tripId);
                    }

                    @Override
                    public void onMessage(String destination, String body) {
                        runOnUiThread(() -> {
                            refreshDetail();
                            Toast.makeText(TripDetailActivity.this, "Lịch trình vừa được cập nhật", Toast.LENGTH_SHORT).show();
                        });
                    }

                    @Override
                    public void onError(String reason) {}

                    @Override
                    public void onDisconnected() {}
                }
        );
        stompClient.connect(sessionManager.getToken());
    }

    private void renderTripHeader(TripEntity trip) {
        if (trip == null) return;
        tvTripHeader.setText(trip.title);
        tvTripMeta.setText(trip.destination + " | " + trip.startDate + " → " + trip.endDate + " | Mã mời: " + trip.inviteCode);
    }

    private void renderItinerary(List<ItineraryItemEntity> items) {
        llItinerary.removeAllViews();
        if (items == null || items.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Chưa có địa điểm nào trong lịch trình.");
            empty.setPadding(16, 24, 16, 24);
            llItinerary.addView(empty);
            return;
        }

        for (ItineraryItemEntity item : items) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(44, 36, 44, 36);
            row.setBackgroundResource(R.drawable.bg_card_apple);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            params.setMargins(0, 0, 0, 16);
            row.setLayoutParams(params);

            TextView tvTitle = new TextView(this);
            tvTitle.setText("Ngày " + item.dayNumber + " [" + item.timeSlot + "] " + item.placeName);
            tvTitle.setTextColor(getColor(R.color.ink));
            tvTitle.setTextSize(16f);
            tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
            row.addView(tvTitle);

            if (item.description != null && !item.description.isEmpty()) {
                TextView tvDesc = new TextView(this);
                tvDesc.setText(item.description);
                tvDesc.setTextColor(getColor(R.color.slate));
                tvDesc.setTextSize(14f);
                tvDesc.setPadding(0, 8, 0, 12);
                row.addView(tvDesc);
            }

            Button btnDelete = new Button(this);
            btnDelete.setText("Xóa");
            btnDelete.setAllCaps(false);
            btnDelete.setTextColor(getColor(R.color.ink));
            btnDelete.setBackgroundResource(R.drawable.bg_pill_outlined);
            btnDelete.setEnabled(online);
            btnDelete.setOnClickListener(v -> deleteItem(item.id));
            row.addView(btnDelete);

            llItinerary.addView(row);
        }
    }

    private void showAddItemDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(40, 20, 40, 10);

        EditText etDay = new EditText(this);
        etDay.setHint("Ngày (VD: 1)");
        etDay.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        form.addView(etDay);

        EditText etSlot = new EditText(this);
        etSlot.setHint("Buổi (MORNING / NOON / AFTERNOON / EVENING)");
        etSlot.setText("MORNING");
        form.addView(etSlot);

        EditText etPlace = new EditText(this);
        etPlace.setHint("Tên địa điểm");
        form.addView(etPlace);

        EditText etCost = new EditText(this);
        etCost.setHint("Chi phí dự kiến (VND)");
        etCost.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        form.addView(etCost);

        new AlertDialog.Builder(this)
                .setTitle("Thêm địa điểm")
                .setView(form)
                .setPositiveButton("Thêm", (d, w) -> {
                    String dayStr = etDay.getText().toString().trim();
                    String slot = etSlot.getText().toString().trim().toUpperCase();
                    String place = etPlace.getText().toString().trim();
                    String costStr = etCost.getText().toString().trim();
                    if (dayStr.isEmpty() || place.isEmpty()) {
                        Toast.makeText(this, "Nhập ngày và tên địa điểm", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    int day = Integer.parseInt(dayStr);
                    BigDecimal cost = costStr.isEmpty() ? BigDecimal.ZERO : new BigDecimal(costStr);
                    RetrofitClient.getApiService(this)
                            .addItineraryItem(tripId, new TripDtos.CreateItineraryItemRequest(day, slot, place, null, cost))
                            .enqueue(new Callback<>() {
                                @Override
                                public void onResponse(Call<AiDtos.ItineraryItemResponse> call, Response<AiDtos.ItineraryItemResponse> response) {
                                    if (response.isSuccessful()) {
                                        refreshDetail();
                                    } else {
                                        Toast.makeText(TripDetailActivity.this, "Thêm thất bại (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                                    }
                                }

                                @Override
                                public void onFailure(Call<AiDtos.ItineraryItemResponse> call, Throwable t) {
                                    Toast.makeText(TripDetailActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
                                }
                            });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void deleteItem(long itemId) {
        RetrofitClient.getApiService(this).deleteItineraryItem(tripId, itemId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) {
                    refreshDetail();
                } else {
                    Toast.makeText(TripDetailActivity.this, "Xóa thất bại", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {
                Toast.makeText(TripDetailActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void goToLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}
