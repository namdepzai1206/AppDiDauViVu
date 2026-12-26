package com.didauvivu.ui.ai;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.didauvivu.R;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.dto.AiDtos;
import com.didauvivu.ui.auth.LoginActivity;
import com.didauvivu.util.MotionHelper;
import com.didauvivu.util.NetworkUtils;
import com.didauvivu.util.SessionManager;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AiPlannerActivity extends AppCompatActivity {

    private static final long MIN_BUDGET = 2_000_000L;
    private static final long BUDGET_STEP = 500_000L;

    private SessionManager sessionManager;
    private EditText etDestination;
    private TextView tvDateRangeSummary;
    private TextView tvBudgetValue;
    private TextView tvFooterSummary;
    private Button btnGenerate;
    private ProgressBar progressBar;
    private TextView tvResult;
    private ScrollView plannerScrollView;
    private ViewGroup plannerFormBand;

    private int startDay = 12;
    private int endDay = 15;
    private long budgetVnd = 6_500_000L;
    private final List<TextView> dayCells = new ArrayList<>();
    private final Set<String> selectedPrefs = new LinkedHashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);
        if (!sessionManager.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_ai_planner);

        ImageButton btnBack = findViewById(R.id.btnBackPlanner);
        View plannerHeroBand = findViewById(R.id.plannerHeroBand);
        plannerFormBand = findViewById(R.id.plannerFormBand);
        View plannerFormCard = findViewById(R.id.plannerFormCard);
        plannerScrollView = findViewById(R.id.plannerScrollView);

        etDestination = findViewById(R.id.etDestination);
        tvDateRangeSummary = findViewById(R.id.tvDateRangeSummary);
        tvBudgetValue = findViewById(R.id.tvBudgetValue);
        tvFooterSummary = findViewById(R.id.tvFooterSummary);
        SeekBar seekBudget = findViewById(R.id.seekBudget);
        btnGenerate = findViewById(R.id.btnGenerate);
        progressBar = findViewById(R.id.progressBar);
        tvResult = findViewById(R.id.tvResult);

        MotionHelper.staggerEnter(plannerHeroBand, plannerFormCard);
        MotionHelper.attachPressScale(btnBack);
        MotionHelper.attachPressScale(btnGenerate);
        MotionHelper.attachFocusScale(etDestination);

        btnBack.setOnClickListener(v -> finish());

        etDestination.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                updateDateAndFooterSummary();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        setupCalendar();
        setupBudgetSlider(seekBudget);
        setupPreferencePills();
        updateDateAndFooterSummary();

        btnGenerate.setEnabled(NetworkUtils.isOnline(this));
        btnGenerate.setOnClickListener(v -> generate());
    }

    private void setupCalendar() {
        LinearLayout llWeekdays = findViewById(R.id.llCalendarWeekdays);
        LinearLayout llRow1 = findViewById(R.id.llCalendarRow1);
        LinearLayout llRow2 = findViewById(R.id.llCalendarRow2);
        String[] weekdays = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
        for (String w : weekdays) {
            TextView tv = new TextView(this);
            tv.setText(w);
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(getColor(R.color.slate));
            tv.setTextSize(12f);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            llWeekdays.addView(tv);
        }

        dayCells.clear();
        float d = getResources().getDisplayMetrics().density;
        int cellHeight = (int) (36 * d);
        for (int day = 11; day <= 24; day++) {
            final int clickedDay = day;
            TextView cell = new TextView(this);
            cell.setTag(day);
            cell.setText(String.valueOf(day));
            cell.setGravity(Gravity.CENTER);
            cell.setTextSize(12f);
            cell.setTypeface(null, Typeface.BOLD);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, cellHeight, 1f);
            lp.setMargins((int) (2 * d), 0, (int) (2 * d), 0);
            cell.setLayoutParams(lp);
            cell.setOnClickListener(v -> {
                if (clickedDay < startDay || (startDay != endDay && clickedDay <= endDay)) {
                    startDay = clickedDay;
                    if (endDay < startDay) endDay = startDay;
                } else {
                    endDay = clickedDay;
                }
                if (endDay - startDay + 1 > 14) {
                    endDay = startDay + 13;
                }
                refreshCalendarHighlight();
                updateDateAndFooterSummary();
            });
            dayCells.add(cell);
            if (day <= 17) {
                llRow1.addView(cell);
            } else {
                llRow2.addView(cell);
            }
        }
        refreshCalendarHighlight();
    }

    private void refreshCalendarHighlight() {
        for (TextView cell : dayCells) {
            int day = (int) cell.getTag();
            if (day == startDay || day == endDay) {
                cell.setBackgroundResource(R.drawable.bg_pill_ink);
                cell.setTextColor(getColor(R.color.gallery_white));
            } else if (day > startDay && day < endDay) {
                cell.setBackgroundResource(R.drawable.bg_pill_white);
                cell.setTextColor(getColor(R.color.ink));
            } else {
                cell.setBackground(null);
                cell.setTextColor(getColor(R.color.ink));
            }
        }
    }

    private void updateDateAndFooterSummary() {
        int days = Math.max(1, endDay - startDay + 1);
        tvDateRangeSummary.setText(startDay + "/05 – " + endDay + "/05 · " + days + " ngày");
        String dest = etDestination.getText().toString().trim();
        tvFooterSummary.setText((dest.isEmpty() ? "Chuyến đi" : dest) + " · " + days + " ngày");
    }

    private void setupBudgetSlider(SeekBar seekBudget) {
        updateBudgetLabel();
        seekBudget.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                budgetVnd = MIN_BUDGET + progress * BUDGET_STEP;
                updateBudgetLabel();
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
    }

    private void updateBudgetLabel() {
        NumberFormat nf = NumberFormat.getInstance(new Locale("vi", "VN"));
        tvBudgetValue.setText(nf.format(budgetVnd) + " ₫");
    }

    private void setupPreferencePills() {
        selectedPrefs.add("Ẩm thực");
        selectedPrefs.add("Thiên nhiên");
        LinearLayout row1 = findViewById(R.id.llPrefRow1);
        LinearLayout row2 = findViewById(R.id.llPrefRow2);
        String[] prefs = {"Ẩm thực", "Nghỉ dưỡng", "Thiên nhiên", "Văn hóa", "Chụp ảnh", "Khám phá"};
        float d = getResources().getDisplayMetrics().density;

        for (int i = 0; i < prefs.length; i++) {
            String pref = prefs[i];
            TextView pill = new TextView(this);
            pill.setText(pref);
            pill.setTextSize(12f);
            pill.setTypeface(null, Typeface.BOLD);
            pill.setGravity(Gravity.CENTER);
            pill.setMinHeight((int) (40 * d));
            pill.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), (int) (8 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd((int) (8 * d));
            pill.setLayoutParams(lp);
            stylePrefPill(pill, selectedPrefs.contains(pref));
            MotionHelper.attachPressScale(pill);
            pill.setOnClickListener(v -> {
                if (selectedPrefs.contains(pref)) {
                    selectedPrefs.remove(pref);
                } else {
                    selectedPrefs.add(pref);
                }
                stylePrefPill(pill, selectedPrefs.contains(pref));
            });
            if (i < 3) {
                row1.addView(pill);
            } else {
                row2.addView(pill);
            }
        }
    }

    private void stylePrefPill(TextView pill, boolean active) {
        if (active) {
            pill.setBackgroundResource(R.drawable.bg_pill_ink);
            pill.setTextColor(getColor(R.color.gallery_white));
        } else {
            pill.setBackgroundResource(R.drawable.bg_pill_steel_outlined);
            pill.setTextColor(getColor(R.color.ink));
        }
    }

    private void generate() {
        String destination = etDestination.getText().toString().trim();
        int days = Math.max(1, endDay - startDay + 1);
        BigDecimal budget = BigDecimal.valueOf(budgetVnd);
        String prefs = selectedPrefs.isEmpty() ? null : String.join(", ", selectedPrefs);

        if (destination.isEmpty()) {
            MotionHelper.shake(etDestination);
            Toast.makeText(this, "Vui lòng nhập điểm đến", Toast.LENGTH_SHORT).show();
            return;
        }

        setLoading(true);
        AiDtos.GenerateItineraryRequest req = new AiDtos.GenerateItineraryRequest(
                destination, days, budget, null, prefs
        );
        RetrofitClient.getApiService(this).generateItinerary(req).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<AiDtos.TripDetailResponse> call, Response<AiDtos.TripDetailResponse> response) {
                setLoading(false);
                if (response.code() == 401) {
                    sessionManager.clear();
                    startActivity(new Intent(AiPlannerActivity.this, LoginActivity.class));
                    finish();
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    if (MotionHelper.isMotionEnabled()) {
                        AutoTransition transition = new AutoTransition();
                        transition.setDuration(240);
                        transition.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
                        TransitionManager.beginDelayedTransition(plannerFormBand, transition);
                    }
                    tvResult.setVisibility(View.VISIBLE);
                    tvResult.setText(formatTrip(response.body()));
                    plannerScrollView.post(() -> plannerScrollView.smoothScrollTo(0, tvResult.getTop()));
                } else {
                    Toast.makeText(AiPlannerActivity.this, "Không tạo được lịch trình (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<AiDtos.TripDetailResponse> call, Throwable t) {
                setLoading(false);
                Toast.makeText(AiPlannerActivity.this, "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnGenerate.setEnabled(!loading && NetworkUtils.isOnline(this));
        btnGenerate.setText(loading ? "Đang tạo..." : "Tạo lịch trình AI");
    }

    private String formatTrip(AiDtos.TripDetailResponse trip) {
        StringBuilder sb = new StringBuilder();
        sb.append(trip.title).append("\n")
                .append("Mã mời nhóm: ").append(trip.inviteCode).append("\n")
                .append("Thời gian: ").append(trip.startDate).append(" → ").append(trip.endDate).append("\n\n");
        if (trip.itinerary != null) {
            for (AiDtos.ItineraryItemResponse item : trip.itinerary) {
                sb.append("Ngày ").append(item.dayNumber)
                        .append(" [").append(item.timeSlot).append("] ")
                        .append(item.placeName).append("\n");
                if (item.description != null && !item.description.isEmpty()) {
                    sb.append("  ").append(item.description).append("\n");
                }
                if (item.estimatedCost != null && item.estimatedCost.compareTo(BigDecimal.ZERO) > 0) {
                    sb.append("  Dự kiến: ").append(item.estimatedCost.toPlainString()).append(" VND\n");
                }
                sb.append("\n");
            }
        }
        return sb.toString();
    }
}
