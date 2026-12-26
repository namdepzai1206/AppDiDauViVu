package com.didauvivu.ui.tabs;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.didauvivu.R;
import com.didauvivu.data.local.TripEntity;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.dto.AiDtos;
import com.didauvivu.data.remote.dto.TripDtos;
import com.didauvivu.data.repository.TripRepository;
import com.didauvivu.ui.MainActivity;
import com.didauvivu.ui.ai.AiPlannerActivity;
import com.didauvivu.util.MotionHelper;
import com.didauvivu.util.NetworkUtils;
import com.didauvivu.util.SessionManager;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class HomeFragment extends Fragment {

    private TripRepository tripRepository;
    private EditText etInviteCode;
    private Button btnJoinTrip;
    private LinearLayout llTrips;
    private HorizontalScrollView hsvTripsCarousel;
    private List<TripEntity> cachedTrips = new ArrayList<>();
    private String currentQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ViewGroup homeRootContainer = view.findViewById(R.id.homeRootContainer);
        View homeHeroBand = view.findViewById(R.id.homeHeroBand);
        View homeCarouselBand = view.findViewById(R.id.homeCarouselBand);
        View homeThemesBand = view.findViewById(R.id.homeThemesBand);
        Button btnCreateAiTrip = view.findViewById(R.id.btnCreateAiTrip);
        Button btnToggleInvite = view.findViewById(R.id.btnToggleInvite);
        LinearLayout llInviteBox = view.findViewById(R.id.llInviteBox);
        etInviteCode = view.findViewById(R.id.etInviteCode);
        btnJoinTrip = view.findViewById(R.id.btnJoinTrip);
        llTrips = view.findViewById(R.id.llTrips);
        hsvTripsCarousel = view.findViewById(R.id.hsvTripsCarousel);
        TextView tvViewAllTrips = view.findViewById(R.id.tvViewAllTrips);
        TextView tvCustomizePace = view.findViewById(R.id.tvCustomizePace);
        View rowThemeSlow = view.findViewById(R.id.rowThemeSlow);
        View rowThemeFood = view.findViewById(R.id.rowThemeFood);

        boolean online = NetworkUtils.isOnline(requireContext());
        btnCreateAiTrip.setEnabled(online);
        btnJoinTrip.setEnabled(online);

        MotionHelper.staggerEnter(homeHeroBand, homeCarouselBand, homeThemesBand);
        MotionHelper.attachPressScale(btnCreateAiTrip);
        MotionHelper.attachPressScale(btnToggleInvite);
        MotionHelper.attachPressScale(btnJoinTrip);
        MotionHelper.attachFocusScale(etInviteCode);

        btnCreateAiTrip.setOnClickListener(v -> startActivity(new Intent(requireContext(), AiPlannerActivity.class)));

        btnToggleInvite.setOnClickListener(v -> {
            if (MotionHelper.isMotionEnabled()) {
                AutoTransition transition = new AutoTransition();
                transition.setDuration(220);
                transition.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
                TransitionManager.beginDelayedTransition(homeRootContainer, transition);
            }
            boolean show = llInviteBox.getVisibility() != View.VISIBLE;
            llInviteBox.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) {
                etInviteCode.requestFocus();
            }
        });

        btnJoinTrip.setOnClickListener(v -> joinByCode());

        tvViewAllTrips.setOnClickListener(v -> {
            currentQuery = "";
            renderTrips(cachedTrips, "");
            hsvTripsCarousel.smoothScrollTo(0, 0);
        });

        tvCustomizePace.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity main) {
                main.openProfileTab();
            }
        });

        View.OnClickListener openPlanner = v -> startActivity(new Intent(requireContext(), AiPlannerActivity.class));
        rowThemeSlow.setOnClickListener(openPlanner);
        rowThemeFood.setOnClickListener(openPlanner);

        tripRepository = new TripRepository(requireContext());
        tripRepository.observeAllTrips().observe(getViewLifecycleOwner(), trips -> {
            cachedTrips = trips != null ? trips : new ArrayList<>();
            if (getActivity() instanceof MainActivity main) {
                long selected = main.getSelectedTripId();
                boolean stillExists = false;
                for (TripEntity t : cachedTrips) {
                    if (t.id == selected) {
                        stillExists = true;
                        break;
                    }
                }
                if (!stillExists) {
                    main.setSelectedTripId(cachedTrips.isEmpty() ? -1L : cachedTrips.get(0).id);
                }
            }
            renderTrips(cachedTrips, currentQuery);
        });

        if (online) {
            refreshTrips();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getContext() != null && NetworkUtils.isOnline(requireContext()) && tripRepository != null) {
            refreshTrips();
        }
    }

    public void filterTrips(String query) {
        currentQuery = query != null ? query : "";
        renderTrips(cachedTrips, currentQuery);
    }

    private void refreshTrips() {
        tripRepository.refreshTrips(new TripRepository.ActionCallback() {
            @Override public void onSuccess() {}

            @Override
            public void onUnauthorized() {
                if (!isAdded()) return;
                requireActivity().runOnUiThread(() -> {
                    new SessionManager(requireContext()).clear();
                    if (getActivity() instanceof MainActivity main) main.goToLogin();
                });
            }

            @Override
            public void onError(String message) {
                if (!isAdded()) return;
                requireActivity().runOnUiThread(() -> Toast.makeText(requireContext(), "Lỗi tải chuyến đi: " + message, Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void renderTrips(List<TripEntity> trips, String query) {
        if (!isAdded()) return;
        llTrips.removeAllViews();
        String q = query != null ? query.trim().toLowerCase() : "";
        List<TripEntity> filtered = new ArrayList<>();
        for (TripEntity t : trips) {
            if (q.isEmpty()
                    || (t.title != null && t.title.toLowerCase().contains(q))
                    || (t.destination != null && t.destination.toLowerCase().contains(q))) {
                filtered.add(t);
            }
        }

        float density = requireContext().getResources().getDisplayMetrics().density;
        int cardWidth = (int) (300 * density);
        int cardGap = (int) (16 * density);

        if (filtered.isEmpty()) {
            LinearLayout emptyCard = new LinearLayout(requireContext());
            emptyCard.setOrientation(LinearLayout.VERTICAL);
            emptyCard.setBackgroundResource(R.drawable.bg_card_apple);
            emptyCard.setPadding((int) (24 * density), (int) (24 * density), (int) (24 * density), (int) (24 * density));
            emptyCard.setLayoutParams(new LinearLayout.LayoutParams(cardWidth, LinearLayout.LayoutParams.WRAP_CONTENT));

            TextView empty = new TextView(requireContext());
            empty.setText(q.isEmpty()
                    ? "Chưa có chuyến đi nào.\nNhấn \"+ Tạo lịch trình AI\" hoặc \"Nhập mã mời\"."
                    : "Không tìm thấy chuyến đi phù hợp.");
            empty.setTextColor(requireContext().getColor(R.color.slate));
            empty.setTextSize(14f);
            empty.setLineSpacing(4f, 1.25f);
            emptyCard.addView(empty);
            llTrips.addView(emptyCard);
            return;
        }

        for (int i = 0; i < filtered.size(); i++) {
            TripEntity trip = filtered.get(i);

            LinearLayout card = new LinearLayout(requireContext());
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_card_apple);
            int pad = (int) (22 * density);
            card.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    cardWidth,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            if (i < filtered.size() - 1) {
                cardParams.setMarginEnd(cardGap);
            }
            card.setLayoutParams(cardParams);

            // Top visual destination frame (rounded 20dp Studio Mist)
            LinearLayout visualBox = new LinearLayout(requireContext());
            visualBox.setOrientation(LinearLayout.VERTICAL);
            visualBox.setGravity(Gravity.BOTTOM);
            visualBox.setBackgroundResource(R.drawable.bg_home_card_visual);
            int vPad = (int) (18 * density);
            visualBox.setPadding(vPad, vPad, vPad, vPad);
            LinearLayout.LayoutParams visualParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (int) (152 * density)
            );
            visualBox.setLayoutParams(visualParams);

            TextView tvInviteTag = new TextView(requireContext());
            tvInviteTag.setText("Mã mời · " + (trip.inviteCode != null ? trip.inviteCode : "—"));
            tvInviteTag.setTextColor(requireContext().getColor(R.color.launch_orange));
            tvInviteTag.setTextSize(12f);
            tvInviteTag.setTypeface(null, Typeface.BOLD);
            visualBox.addView(tvInviteTag);

            TextView tvDest = new TextView(requireContext());
            tvDest.setText(trip.destination != null ? trip.destination : "Điểm đến");
            tvDest.setTextColor(requireContext().getColor(R.color.ink));
            tvDest.setTextSize(22f);
            tvDest.setTypeface(null, Typeface.BOLD);
            tvDest.setPadding(0, (int) (4 * density), 0, 0);
            visualBox.addView(tvDest);

            card.addView(visualBox);

            // Bottom info + Pricing Blue "Mở" pill
            LinearLayout bottomRow = new LinearLayout(requireContext());
            bottomRow.setOrientation(LinearLayout.HORIZONTAL);
            bottomRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams bottomParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            bottomParams.topMargin = (int) (16 * density);
            bottomRow.setLayoutParams(bottomParams);

            LinearLayout textCol = new LinearLayout(requireContext());
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvTitle = new TextView(requireContext());
            tvTitle.setText(trip.title);
            tvTitle.setTextColor(requireContext().getColor(R.color.ink));
            tvTitle.setTextSize(17f);
            tvTitle.setTypeface(null, Typeface.BOLD);
            tvTitle.setMaxLines(1);
            textCol.addView(tvTitle);

            TextView tvDates = new TextView(requireContext());
            tvDates.setText(trip.startDate + " → " + trip.endDate);
            tvDates.setTextColor(requireContext().getColor(R.color.slate));
            tvDates.setTextSize(13f);
            tvDates.setPadding(0, (int) (3 * density), 0, 0);
            textCol.addView(tvDates);

            bottomRow.addView(textCol);

            TextView btnOpen = new TextView(requireContext());
            btnOpen.setText("Mở");
            btnOpen.setTextColor(requireContext().getColor(R.color.gallery_white));
            btnOpen.setTextSize(12f);
            btnOpen.setTypeface(null, Typeface.BOLD);
            btnOpen.setGravity(Gravity.CENTER);
            btnOpen.setBackgroundResource(R.drawable.bg_pill_blue);
            btnOpen.setMinHeight((int) (40 * density));
            btnOpen.setPadding((int) (16 * density), (int) (8 * density), (int) (16 * density), (int) (8 * density));
            LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            btnParams.setMarginStart((int) (12 * density));
            btnOpen.setLayoutParams(btnParams);

            View.OnClickListener openTrip = v -> {
                if (getActivity() instanceof MainActivity main) {
                    main.openTripInScheduleTab(trip.id);
                }
            };
            btnOpen.setOnClickListener(openTrip);
            card.setOnClickListener(openTrip);
            MotionHelper.attachPressScale(card);

            bottomRow.addView(btnOpen);
            card.addView(bottomRow);
            llTrips.addView(card);
        }
    }

    private void joinByCode() {
        String code = etInviteCode.getText().toString().trim().toUpperCase();
        if (code.length() < 6 || code.length() > 8) {
            MotionHelper.shake(etInviteCode);
            Toast.makeText(requireContext(), "Mã mời gồm 6-8 ký tự", Toast.LENGTH_SHORT).show();
            return;
        }
        btnJoinTrip.setEnabled(false);
        RetrofitClient.getApiService(requireContext())
                .joinTrip(new TripDtos.JoinTripRequest(code))
                .enqueue(new Callback<>() {
                    @Override
                    public void onResponse(Call<AiDtos.TripDetailResponse> call, Response<AiDtos.TripDetailResponse> response) {
                        if (!isAdded()) return;
                        btnJoinTrip.setEnabled(NetworkUtils.isOnline(requireContext()));
                        if (response.code() == 401) {
                            new SessionManager(requireContext()).clear();
                            if (getActivity() instanceof MainActivity main) main.goToLogin();
                            return;
                        }
                        if (response.isSuccessful() && response.body() != null) {
                            etInviteCode.setText("");
                            tripRepository.saveTripDetailToRoom(response.body(), null);
                            Toast.makeText(requireContext(), "Đã tham gia chuyến đi", Toast.LENGTH_SHORT).show();
                        } else {
                            MotionHelper.shake(etInviteCode);
                            Toast.makeText(requireContext(), "Mã mời không hợp lệ", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<AiDtos.TripDetailResponse> call, Throwable t) {
                        if (!isAdded()) return;
                        btnJoinTrip.setEnabled(NetworkUtils.isOnline(requireContext()));
                        Toast.makeText(requireContext(), "Lỗi kết nối", Toast.LENGTH_SHORT).show();
                    }
                });
    }
}
