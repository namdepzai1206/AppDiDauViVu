package com.didauvivu.ui.trip;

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

import com.didauvivu.R;
import com.didauvivu.data.local.TripEntity;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.dto.AiDtos;
import com.didauvivu.data.remote.dto.TripDtos;
import com.didauvivu.data.repository.TripRepository;
import com.didauvivu.ui.auth.LoginActivity;
import com.didauvivu.util.NetworkUtils;
import com.didauvivu.util.SessionManager;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class TripListActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private TripRepository tripRepository;
    private LinearLayout llTrips;
    private EditText etInviteCode;
    private Button btnJoinTrip;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);
        if (!sessionManager.isLoggedIn()) {
            goToLogin();
            return;
        }
        setContentView(R.layout.activity_trip_list);

        TextView offlineBanner = findViewById(R.id.tvOfflineBanner);
        etInviteCode = findViewById(R.id.etInviteCode);
        btnJoinTrip = findViewById(R.id.btnJoinTrip);
        llTrips = findViewById(R.id.llTrips);

        boolean online = NetworkUtils.isOnline(this);
        offlineBanner.setVisibility(online ? View.GONE : View.VISIBLE);
        btnJoinTrip.setEnabled(online);

        tripRepository = new TripRepository(this);
        tripRepository.observeAllTrips().observe(this, this::renderTrips);

        if (online) {
            tripRepository.refreshTrips(new TripRepository.ActionCallback() {
                @Override
                public void onSuccess() {}

                @Override
                public void onUnauthorized() {
                    runOnUiThread(() -> {
                        sessionManager.clear();
                        goToLogin();
                    });
                }

                @Override
                public void onError(String message) {
                    runOnUiThread(() -> Toast.makeText(TripListActivity.this, "Lỗi tải chuyến đi: " + message, Toast.LENGTH_SHORT).show());
                }
            });
        }

        btnJoinTrip.setOnClickListener(v -> joinByCode());
    }

    private void renderTrips(List<TripEntity> trips) {
        llTrips.removeAllViews();
        if (trips == null || trips.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Chưa có chuyến đi nào. Hãy tạo bằng AI hoặc nhập mã mời.");
            empty.setPadding(16, 24, 16, 24);
            llTrips.addView(empty);
            return;
        }

        for (TripEntity trip : trips) {
            TextView card = new TextView(this);
            card.setText(trip.title + "\n" + trip.destination + " (" + trip.startDate + " → " + trip.endDate + ")\nMã mời: " + trip.inviteCode);
            card.setTextColor(getColor(R.color.ink));
            card.setTextSize(15f);
            card.setLineSpacing(6f, 1.15f);
            card.setPadding(44, 36, 44, 36);
            card.setBackgroundResource(R.drawable.bg_card_apple);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            params.setMargins(0, 0, 0, 18);
            card.setLayoutParams(params);
            card.setOnClickListener(v -> {
                Intent intent = new Intent(this, TripDetailActivity.class);
                intent.putExtra(TripDetailActivity.EXTRA_TRIP_ID, trip.id);
                startActivity(intent);
            });
            llTrips.addView(card);
        }
    }

    private void joinByCode() {
        String code = etInviteCode.getText().toString().trim().toUpperCase();
        if (code.length() < 6 || code.length() > 8) {
            Toast.makeText(this, "Mã mời gồm 6-8 ký tự", Toast.LENGTH_SHORT).show();
            return;
        }
        btnJoinTrip.setEnabled(false);
        RetrofitClient.getApiService(this)
                .joinTrip(new TripDtos.JoinTripRequest(code))
                .enqueue(new Callback<>() {
                    @Override
                    public void onResponse(Call<AiDtos.TripDetailResponse> call, Response<AiDtos.TripDetailResponse> response) {
                        btnJoinTrip.setEnabled(NetworkUtils.isOnline(TripListActivity.this));
                        if (response.code() == 401) {
                            sessionManager.clear();
                            goToLogin();
                            return;
                        }
                        if (response.isSuccessful() && response.body() != null) {
                            etInviteCode.setText("");
                            tripRepository.saveTripDetailToRoom(response.body(), null);
                            Toast.makeText(TripListActivity.this, "Đã tham gia chuyến đi", Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(TripListActivity.this, "Mã mời không hợp lệ", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<AiDtos.TripDetailResponse> call, Throwable t) {
                        btnJoinTrip.setEnabled(NetworkUtils.isOnline(TripListActivity.this));
                        Toast.makeText(TripListActivity.this, "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void goToLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}
