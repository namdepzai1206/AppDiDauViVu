package com.didauvivu.ui.tabs;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.didauvivu.BuildConfig;
import com.didauvivu.R;
import com.didauvivu.data.local.ItineraryItemEntity;
import com.didauvivu.data.local.TripEntity;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.StompWebSocketClient;
import com.didauvivu.data.remote.dto.AiDtos;
import com.didauvivu.data.remote.dto.Phase4Dtos;
import com.didauvivu.data.remote.dto.TripDtos;
import com.didauvivu.data.repository.TripRepository;
import com.didauvivu.ui.MainActivity;
import com.didauvivu.ui.trip.TripMapActivity;
import com.didauvivu.util.MotionHelper;
import com.didauvivu.util.NetworkUtils;
import com.didauvivu.util.SessionManager;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ItineraryFragment extends Fragment {

    private static final String ARG_TRIP_ID = "trip_id";

    private long tripId = -1L;
    private int selectedDay = 1;
    private boolean online;
    private boolean isRefreshing;

    private TripRepository tripRepository;
    private StompWebSocketClient stompClient;
    private TripEntity currentTrip;
    private List<ItineraryItemEntity> allItems = new ArrayList<>();

    private Button btnSubSchedule, btnSubMap, btnSubBudget;
    private View flSubScheduleContainer;
    private ScrollView svSubSchedule, svSubMap, svSubBudget;
    private ViewGroup llScheduleContentRoot, llMonthlyGridContainer, llBudgetTabRoot;
    private TextView tvNoTrip, tvTripTitle, tvTripMeta, tvDayHeading, tvStopCount, tvMapWeather, tvBudgetSummary, tvBudgetTotalSpent, tvBudgetPercent, tvPackingProgress, tvRealtimeLabel, btnToggleMonth;
    private ProgressBar pbBudget;
    private LinearLayout llDayPills, llMonthlyGridCard, llItineraryCards, llMapPlaces, llBudgetSection, llChecklistSection, llExpenses, llChecklist;
    private Button btnAddStop, btnSegBudget, btnSegChecklist, btnAddExpense, btnAddChecklist;
    private EditText etChecklistItem;
    private BigDecimal lastTotalSpent = BigDecimal.ZERO;
    private boolean monthExpanded = false;

    public static ItineraryFragment newInstance(long tripId) {
        ItineraryFragment f = new ItineraryFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_TRIP_ID, tripId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_itinerary, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (getArguments() != null) {
            tripId = getArguments().getLong(ARG_TRIP_ID, -1L);
        }
        if (tripId <= 0 && getActivity() instanceof MainActivity main) {
            tripId = main.getSelectedTripId();
        }

        online = NetworkUtils.isOnline(requireContext());
        bindViews(view);
        setupSubNav();

        tripRepository = new TripRepository(requireContext());
        if (tripId > 0) {
            bindTripObservers();
        } else {
            tripRepository.observeAllTrips().observe(getViewLifecycleOwner(), trips -> {
                if (trips != null && !trips.isEmpty() && tripId <= 0) {
                    tripId = trips.get(0).id;
                    if (getActivity() instanceof MainActivity main) main.setSelectedTripId(tripId);
                    bindTripObservers();
                } else if (tripId <= 0) {
                    tvNoTrip.setVisibility(View.VISIBLE);
                    flSubScheduleContainer.setVisibility(View.GONE);
                }
            });
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (stompClient != null) {
            stompClient.disconnect();
            stompClient = null;
        }
    }

    private void bindViews(View v) {
        btnSubSchedule = v.findViewById(R.id.btnSubSchedule);
        btnSubMap = v.findViewById(R.id.btnSubMap);
        btnSubBudget = v.findViewById(R.id.btnSubBudget);
        flSubScheduleContainer = v.findViewById(R.id.flSubScheduleContainer);
        svSubSchedule = v.findViewById(R.id.svSubSchedule);
        svSubMap = v.findViewById(R.id.svSubMap);
        svSubBudget = v.findViewById(R.id.svSubBudget);
        tvNoTrip = v.findViewById(R.id.tvNoTrip);

        llScheduleContentRoot = v.findViewById(R.id.llScheduleContentRoot);
        tvTripTitle = v.findViewById(R.id.tvTripTitle);
        tvTripMeta = v.findViewById(R.id.tvTripMeta);
        tvRealtimeLabel = v.findViewById(R.id.tvRealtimeLabel);
        btnAddStop = v.findViewById(R.id.btnAddStop);
        TextView tvShareInvite = v.findViewById(R.id.tvShareInvite);
        btnToggleMonth = v.findViewById(R.id.btnToggleMonth);
        llDayPills = v.findViewById(R.id.llDayPills);
        llMonthlyGridContainer = v.findViewById(R.id.llMonthlyGridContainer);
        llMonthlyGridCard = v.findViewById(R.id.llMonthlyGridCard);
        tvDayHeading = v.findViewById(R.id.tvDayHeading);
        tvStopCount = v.findViewById(R.id.tvStopCount);
        llItineraryCards = v.findViewById(R.id.llItineraryCards);
        TextView tvOpenMapLink = v.findViewById(R.id.tvOpenMapLink);
        View cardQuickAddStop = v.findViewById(R.id.cardQuickAddStop);

        tvRealtimeLabel.setText(online ? "Real-time" : "Ngoại tuyến");
        MotionHelper.attachPressScale(btnAddStop);
        btnToggleMonth.setOnClickListener(view -> {
            monthExpanded = !monthExpanded;
            if (MotionHelper.isMotionEnabled()) {
                AutoTransition transition = new AutoTransition();
                transition.setDuration(220);
                transition.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
                TransitionManager.beginDelayedTransition(llScheduleContentRoot, transition);
            }
            llMonthlyGridContainer.setVisibility(monthExpanded ? View.VISIBLE : View.GONE);
            btnToggleMonth.setText(monthExpanded ? "Thu gọn ⌃" : "Xem cả tháng ⌄");
        });

        tvMapWeather = v.findViewById(R.id.tvMapWeather);
        Button btnOpenFullMap = v.findViewById(R.id.btnOpenFullMap);
        llMapPlaces = v.findViewById(R.id.llMapPlaces);

        llBudgetTabRoot = v.findViewById(R.id.llBudgetTabRoot);
        btnSegBudget = v.findViewById(R.id.btnSegBudget);
        btnSegChecklist = v.findViewById(R.id.btnSegChecklist);
        llBudgetSection = v.findViewById(R.id.llBudgetSection);
        llChecklistSection = v.findViewById(R.id.llChecklistSection);
        tvBudgetTotalSpent = v.findViewById(R.id.tvBudgetTotalSpent);
        tvBudgetPercent = v.findViewById(R.id.tvBudgetPercent);
        tvBudgetSummary = v.findViewById(R.id.tvBudgetSummary);
        pbBudget = v.findViewById(R.id.pbBudget);
        TextView tvSplitBill = v.findViewById(R.id.tvSplitBill);
        btnAddExpense = v.findViewById(R.id.btnAddExpense);
        llExpenses = v.findViewById(R.id.llExpenses);
        tvPackingProgress = v.findViewById(R.id.tvPackingProgress);
        etChecklistItem = v.findViewById(R.id.etChecklistItem);
        btnAddChecklist = v.findViewById(R.id.btnAddChecklist);
        llChecklist = v.findViewById(R.id.llChecklist);

        tvSplitBill.setOnClickListener(view -> showSplitBillDialog());

        btnAddStop.setEnabled(online);
        btnAddExpense.setEnabled(online);
        btnAddChecklist.setEnabled(online);

        btnAddStop.setOnClickListener(view -> showAddStopDialog());
        cardQuickAddStop.setOnClickListener(view -> {
            if (online) showAddStopDialog();
        });
        tvShareInvite.setOnClickListener(view -> shareInviteCode());
        tvOpenMapLink.setOnClickListener(view -> switchSubTab(1));
        btnOpenFullMap.setOnClickListener(view -> {
            if (tripId > 0) {
                Intent i = new Intent(requireContext(), TripMapActivity.class);
                i.putExtra(TripMapActivity.EXTRA_TRIP_ID, tripId);
                startActivity(i);
            }
        });
        btnAddExpense.setOnClickListener(view -> showAddExpenseDialog());
        btnAddChecklist.setOnClickListener(view -> addChecklistItem());
    }

    private void setupSubNav() {
        btnSubSchedule.setOnClickListener(v -> switchSubTab(0));
        btnSubMap.setOnClickListener(v -> switchSubTab(1));
        btnSubBudget.setOnClickListener(v -> switchSubTab(2));

        btnSegBudget.setOnClickListener(v -> {
            if (MotionHelper.isMotionEnabled() && llBudgetTabRoot != null) {
                TransitionManager.beginDelayedTransition(llBudgetTabRoot);
            }
            btnSegBudget.setBackgroundResource(R.drawable.bg_pill_ink);
            btnSegBudget.setTextColor(requireContext().getColor(R.color.gallery_white));
            btnSegChecklist.setBackgroundColor(android.graphics.Color.TRANSPARENT);
            btnSegChecklist.setTextColor(requireContext().getColor(R.color.slate));
            llBudgetSection.setVisibility(View.VISIBLE);
            llChecklistSection.setVisibility(View.GONE);
        });
        btnSegChecklist.setOnClickListener(v -> {
            if (MotionHelper.isMotionEnabled() && llBudgetTabRoot != null) {
                TransitionManager.beginDelayedTransition(llBudgetTabRoot);
            }
            btnSegBudget.setBackgroundColor(android.graphics.Color.TRANSPARENT);
            btnSegBudget.setTextColor(requireContext().getColor(R.color.slate));
            btnSegChecklist.setBackgroundResource(R.drawable.bg_pill_ink);
            btnSegChecklist.setTextColor(requireContext().getColor(R.color.gallery_white));
            llBudgetSection.setVisibility(View.GONE);
            llChecklistSection.setVisibility(View.VISIBLE);
        });
    }

    private void switchSubTab(int index) {
        if (tripId <= 0) return;
        styleSubPill(btnSubSchedule, index == 0);
        styleSubPill(btnSubMap, index == 1);
        styleSubPill(btnSubBudget, index == 2);
        flSubScheduleContainer.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        svSubMap.setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        svSubBudget.setVisibility(index == 2 ? View.VISIBLE : View.GONE);

        if (index == 1 && online && currentTrip != null && currentTrip.destination != null) {
            loadWeather(currentTrip.destination);
        } else if (index == 2 && online) {
            loadBudget();
            loadChecklist();
        }
    }

    private void styleSubPill(Button btn, boolean active) {
        if (!isAdded()) return;
        btn.setBackgroundResource(active ? R.drawable.bg_pill_ink : R.drawable.bg_pill_outlined);
        btn.setTextColor(requireContext().getColor(active ? R.color.gallery_white : R.color.slate));
    }

    private void bindTripObservers() {
        tvNoTrip.setVisibility(View.GONE);
        flSubScheduleContainer.setVisibility(View.VISIBLE);

        tripRepository.observeTrip(tripId).observe(getViewLifecycleOwner(), trip -> {
            currentTrip = trip;
            if (trip != null && isAdded()) {
                tvTripTitle.setText(trip.title);
                tvTripMeta.setText(trip.startDate);
            }
        });
        tripRepository.observeItinerary(tripId).observe(getViewLifecycleOwner(), items -> {
            allItems = items != null ? items : new ArrayList<>();
            renderDayPillsAndCards();
            renderMapPlaces();
        });

        if (online) {
            refreshDetail();
            connectStomp();
        }
    }

    private void refreshDetail() {
        if (isRefreshing || tripId <= 0) return;
        isRefreshing = true;
        tripRepository.refreshTripDetail(tripId, new TripRepository.ActionCallback() {
            @Override public void onSuccess() { isRefreshing = false; }

            @Override
            public void onUnauthorized() {
                isRefreshing = false;
                if (!isAdded()) return;
                requireActivity().runOnUiThread(() -> {
                    new SessionManager(requireContext()).clear();
                    if (getActivity() instanceof MainActivity main) main.goToLogin();
                });
            }

            @Override
            public void onError(String message) {
                isRefreshing = false;
            }
        });
    }

    private void connectStomp() {
        if (stompClient != null) return;
        stompClient = new StompWebSocketClient(
                RetrofitClient.getOkHttpClient(requireContext()),
                BuildConfig.WS_URL,
                new StompWebSocketClient.MessageListener() {
                    @Override
                    public void onConnected() {
                        stompClient.subscribe("/topic/trips/" + tripId);
                    }

                    @Override
                    public void onMessage(String destination, String body) {
                        if (!isAdded()) return;
                        requireActivity().runOnUiThread(() -> {
                            refreshDetail();
                            if (svSubBudget.getVisibility() == View.VISIBLE) {
                                loadBudget();
                                loadChecklist();
                            }
                        });
                    }

                    @Override public void onError(String reason) {}
                    @Override public void onDisconnected() {}
                }
        );
        stompClient.connect(new SessionManager(requireContext()).getToken());
    }

    private void renderDayPillsAndCards() {
        if (!isAdded()) return;
        llDayPills.removeAllViews();
        Set<Integer> daysWithItems = new LinkedHashSet<>();
        int maxDay = 1;
        for (ItineraryItemEntity item : allItems) {
            daysWithItems.add(item.dayNumber);
            if (item.dayNumber > maxDay) maxDay = item.dayNumber;
        }
        int stripCount = Math.max(7, maxDay);
        if (selectedDay < 1 || selectedDay > stripCount) {
            selectedDay = 1;
        }

        float d = requireContext().getResources().getDisplayMetrics().density;
        int circleSize = (int) (32 * d);
        int dotSize = (int) (4 * d);

        // 7-day strip (scrollable if > 7 days)
        int visibleDays = Math.min(stripCount, 7);
        for (int day = 1; day <= visibleDays; day++) {
            final int targetDay = day;
            boolean active = (day == selectedDay);
            boolean hasItems = daysWithItems.contains(day);

            LinearLayout col = new LinearLayout(requireContext());
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            col.setPadding(0, (int) (4 * d), 0, (int) (4 * d));
            col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView tvDow = new TextView(requireContext());
            tvDow.setText("N" + day);
            tvDow.setTextSize(11f);
            tvDow.setTextColor(requireContext().getColor(active ? R.color.ink : R.color.slate));
            col.addView(tvDow);

            TextView tvNum = new TextView(requireContext());
            tvNum.setText(String.valueOf(day));
            tvNum.setGravity(Gravity.CENTER);
            tvNum.setTextSize(13f);
            tvNum.setTypeface(null, Typeface.BOLD);
            LinearLayout.LayoutParams numLp = new LinearLayout.LayoutParams(circleSize, circleSize);
            numLp.topMargin = (int) (4 * d);
            numLp.bottomMargin = (int) (4 * d);
            tvNum.setLayoutParams(numLp);
            if (active) {
                tvNum.setBackgroundResource(R.drawable.bg_pill_ink);
                tvNum.setTextColor(requireContext().getColor(R.color.gallery_white));
            } else {
                tvNum.setBackground(null);
                tvNum.setTextColor(requireContext().getColor(R.color.ink));
            }
            col.addView(tvNum);

            View dot = new View(requireContext());
            dot.setLayoutParams(new LinearLayout.LayoutParams(dotSize, dotSize));
            if (hasItems) {
                dot.setBackgroundResource(R.drawable.bg_dot_blue);
            }
            col.addView(dot);

            col.setOnClickListener(v -> {
                selectedDay = targetDay;
                renderDayPillsAndCards();
            });
            llDayPills.addView(col);
        }

        renderMonthlyGrid(stripCount, daysWithItems, d);

        List<ItineraryItemEntity> dayItems = new ArrayList<>();
        for (ItineraryItemEntity item : allItems) {
            if (item.dayNumber == selectedDay) dayItems.add(item);
        }
        tvDayHeading.setText("Ngày " + selectedDay);
        tvStopCount.setText(dayItems.size() + " điểm dừng");

        llItineraryCards.removeAllViews();
        if (dayItems.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setText("Chưa có điểm dừng cho ngày này.");
            empty.setTextColor(requireContext().getColor(R.color.slate));
            llItineraryCards.addView(empty);
            return;
        }

        // Group items into Sáng, Trưa, Chiều, Tối
        Map<String, List<ItineraryItemEntity>> grouped = new LinkedHashMap<>();
        grouped.put("Sáng", new ArrayList<>());
        grouped.put("Trưa", new ArrayList<>());
        grouped.put("Chiều", new ArrayList<>());
        grouped.put("Tối", new ArrayList<>());
        for (ItineraryItemEntity item : dayItems) {
            grouped.get(classifySlot(item.timeSlot)).add(item);
        }

        NumberFormat nf = NumberFormat.getInstance(new Locale("vi", "VN"));
        for (Map.Entry<String, List<ItineraryItemEntity>> entry : grouped.entrySet()) {
            List<ItineraryItemEntity> slotItems = entry.getValue();
            if (slotItems.isEmpty()) continue;

            LinearLayout groupHeader = new LinearLayout(requireContext());
            groupHeader.setOrientation(LinearLayout.HORIZONTAL);
            groupHeader.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams ghLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            ghLp.topMargin = (int) (8 * d);
            ghLp.bottomMargin = (int) (10 * d);
            groupHeader.setLayoutParams(ghLp);

            TextView tvSlotTitle = new TextView(requireContext());
            tvSlotTitle.setText(entry.getKey());
            tvSlotTitle.setTextColor(requireContext().getColor(R.color.ink));
            tvSlotTitle.setTextSize(19f);
            tvSlotTitle.setTypeface(null, Typeface.BOLD);
            tvSlotTitle.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            groupHeader.addView(tvSlotTitle);

            TextView tvSlotCount = new TextView(requireContext());
            tvSlotCount.setText(slotItems.size() + " hoạt động");
            tvSlotCount.setTextColor(requireContext().getColor(R.color.slate));
            tvSlotCount.setTextSize(13f);
            groupHeader.addView(tvSlotCount);
            llItineraryCards.addView(groupHeader);

            for (ItineraryItemEntity item : slotItems) {
                LinearLayout card = new LinearLayout(requireContext());
                card.setOrientation(LinearLayout.VERTICAL);
                card.setBackgroundResource(R.drawable.bg_card_apple);
                int pad = (int) (22 * d);
                card.setPadding(pad, pad, pad, pad);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                cp.setMargins(0, 0, 0, (int) (14 * d));
                card.setLayoutParams(cp);

                LinearLayout topRow = new LinearLayout(requireContext());
                topRow.setOrientation(LinearLayout.HORIZONTAL);
                topRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView tvPlace = new TextView(requireContext());
                tvPlace.setText(item.placeName);
                tvPlace.setTextColor(requireContext().getColor(R.color.ink));
                tvPlace.setTextSize(17f);
                tvPlace.setTypeface(null, Typeface.BOLD);
                tvPlace.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                topRow.addView(tvPlace);

                TextView tvSlot = new TextView(requireContext());
                tvSlot.setText(item.timeSlot);
                tvSlot.setTextColor(requireContext().getColor(R.color.slate));
                tvSlot.setTextSize(12f);
                tvSlot.setTypeface(null, Typeface.BOLD);
                topRow.addView(tvSlot);
                card.addView(topRow);

                if (item.description != null && !item.description.isEmpty()) {
                    TextView tvDesc = new TextView(requireContext());
                    tvDesc.setText(item.description);
                    tvDesc.setTextColor(requireContext().getColor(R.color.slate));
                    tvDesc.setTextSize(13f);
                    tvDesc.setPadding(0, (int) (6 * d), 0, (int) (12 * d));
                    card.addView(tvDesc);
                }

                View divider = new View(requireContext());
                divider.setBackgroundColor(requireContext().getColor(R.color.control_gray));
                LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, (int) (1 * d));
                divLp.bottomMargin = (int) (10 * d);
                divider.setLayoutParams(divLp);
                card.addView(divider);

                LinearLayout footer = new LinearLayout(requireContext());
                footer.setOrientation(LinearLayout.HORIZONTAL);
                footer.setGravity(Gravity.CENTER_VERTICAL);

                TextView tvCost = new TextView(requireContext());
                tvCost.setText(formatCost(item.estimatedCost, nf));
                tvCost.setTextColor(requireContext().getColor(R.color.ink));
                tvCost.setTextSize(12f);
                tvCost.setTypeface(null, Typeface.BOLD);
                tvCost.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                footer.addView(tvCost);

                TextView tvDir = new TextView(requireContext());
                tvDir.setText("Chỉ đường ›");
                tvDir.setTextColor(requireContext().getColor(R.color.apple_blue));
                tvDir.setTextSize(13f);
                tvDir.setPadding(0, 0, (int) (12 * d), 0);
                tvDir.setOnClickListener(v -> openDirections(item));
                footer.addView(tvDir);

                TextView btnDel = new TextView(requireContext());
                btnDel.setText("Xóa");
                btnDel.setTextColor(requireContext().getColor(R.color.ink));
                btnDel.setTextSize(12f);
                btnDel.setBackgroundResource(R.drawable.bg_pill_outlined);
                btnDel.setPadding((int) (12 * d), (int) (6 * d), (int) (12 * d), (int) (6 * d));
                btnDel.setEnabled(online);
                btnDel.setOnClickListener(v -> deleteItineraryItem(item.id));
                footer.addView(btnDel);

                card.addView(footer);
                llItineraryCards.addView(card);
            }
        }
    }

    private void renderMonthlyGrid(int totalDays, Set<Integer> daysWithItems, float d) {
        if (llMonthlyGridCard == null) return;
        llMonthlyGridCard.removeAllViews();
        int rows = (int) Math.ceil(totalDays / 7.0);
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(requireContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (r > 0) rowLp.topMargin = (int) (6 * d);
            row.setLayoutParams(rowLp);

            for (int c = 0; c < 7; c++) {
                int dayNum = r * 7 + c + 1;
                TextView cell = new TextView(requireContext());
                cell.setGravity(Gravity.CENTER);
                cell.setTextSize(12f);
                cell.setLayoutParams(new LinearLayout.LayoutParams(0, (int) (36 * d), 1f));
                if (dayNum <= totalDays) {
                    cell.setText("N" + dayNum);
                    boolean active = (dayNum == selectedDay);
                    if (active) {
                        cell.setBackgroundResource(R.drawable.bg_pill_ink);
                        cell.setTextColor(requireContext().getColor(R.color.gallery_white));
                        cell.setTypeface(null, Typeface.BOLD);
                    } else {
                        cell.setTextColor(requireContext().getColor(
                                daysWithItems.contains(dayNum) ? R.color.ink : R.color.slate));
                    }
                    cell.setOnClickListener(v -> {
                        selectedDay = dayNum;
                        renderDayPillsAndCards();
                    });
                }
                row.addView(cell);
            }
            llMonthlyGridCard.addView(row);
        }
    }

    private String classifySlot(String slot) {
        if (TextUtils.isEmpty(slot)) return "Sáng";
        String s = slot.toLowerCase(Locale.ROOT);
        if (s.contains("trưa") || s.contains("noon") || s.startsWith("11") || s.startsWith("12") || s.startsWith("13")) {
            return "Trưa";
        }
        if (s.contains("chiều") || s.contains("afternoon") || s.startsWith("14") || s.startsWith("15") || s.startsWith("16") || s.startsWith("17")) {
            return "Chiều";
        }
        if (s.contains("tối") || s.contains("evening") || s.contains("night") || s.startsWith("18") || s.startsWith("19") || s.startsWith("20") || s.startsWith("21")) {
            return "Tối";
        }
        return "Sáng";
    }

    private String formatCost(String rawCost, NumberFormat nf) {
        if (TextUtils.isEmpty(rawCost)) return "Miễn phí";
        try {
            BigDecimal val = new BigDecimal(rawCost.trim());
            if (val.compareTo(BigDecimal.ZERO) <= 0) return "Miễn phí";
            return nf.format(val.longValue()) + " ₫";
        } catch (NumberFormatException ex) {
            return "Miễn phí";
        }
    }

    private void renderMapPlaces() {
        if (!isAdded()) return;
        llMapPlaces.removeAllViews();
        for (ItineraryItemEntity item : allItems) {
            if (item.latitude == null || item.longitude == null) continue;
            LinearLayout card = new LinearLayout(requireContext());
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(android.view.Gravity.CENTER_VERTICAL);
            card.setBackgroundResource(R.drawable.bg_card_apple);
            card.setPadding(40, 28, 40, 28);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, 12);
            card.setLayoutParams(lp);

            TextView tv = new TextView(requireContext());
            tv.setText("Ngày " + item.dayNumber + " · " + item.placeName);
            tv.setTextColor(requireContext().getColor(R.color.ink));
            tv.setTextSize(14f);
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            card.addView(tv);

            TextView link = new TextView(requireContext());
            link.setText("Chỉ đường ›");
            link.setTextColor(requireContext().getColor(R.color.apple_blue));
            link.setOnClickListener(v -> openDirections(item));
            card.addView(link);

            llMapPlaces.addView(card);
        }
    }

    private void openDirections(ItineraryItemEntity item) {
        if (item.latitude != null && item.longitude != null) {
            Uri geo = Uri.parse("geo:" + item.latitude + "," + item.longitude + "?q=" + item.latitude + "," + item.longitude + "(" + Uri.encode(item.placeName) + ")");
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, geo));
                return;
            } catch (Exception ignored) {}
        }
        Intent i = new Intent(requireContext(), TripMapActivity.class);
        i.putExtra(TripMapActivity.EXTRA_TRIP_ID, tripId);
        startActivity(i);
    }

    private void shareInviteCode() {
        if (currentTrip == null || currentTrip.inviteCode == null) return;
        ClipboardManager cb = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (cb != null) {
            cb.setPrimaryClip(ClipData.newPlainText("Invite Code", currentTrip.inviteCode));
            Toast.makeText(requireContext(), "Đã sao chép mã mời: " + currentTrip.inviteCode, Toast.LENGTH_SHORT).show();
        }
    }

    private void showAddStopDialog() {
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(40, 20, 40, 10);

        EditText etDay = new EditText(requireContext());
        etDay.setHint("Ngày");
        etDay.setText(String.valueOf(selectedDay));
        etDay.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        form.addView(etDay);

        EditText etSlot = new EditText(requireContext());
        etSlot.setHint("MORNING / NOON / AFTERNOON / EVENING");
        etSlot.setText("MORNING");
        form.addView(etSlot);

        EditText etPlace = new EditText(requireContext());
        etPlace.setHint("Tên địa điểm");
        etPlace.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        form.addView(etPlace);

        new AlertDialog.Builder(requireContext())
                .setTitle("Thêm điểm dừng")
                .setView(form)
                .setPositiveButton("Thêm", (d, w) -> {
                    String place = etPlace.getText().toString().trim();
                    String dayStr = etDay.getText().toString().trim();
                    String slot = etSlot.getText().toString().trim().toUpperCase();
                    if (place.isEmpty() || dayStr.isEmpty()) return;
                    RetrofitClient.getApiService(requireContext())
                            .addItineraryItem(tripId, new TripDtos.CreateItineraryItemRequest(Integer.parseInt(dayStr), slot, place, null, BigDecimal.ZERO))
                            .enqueue(new Callback<>() {
                                @Override
                                public void onResponse(Call<AiDtos.ItineraryItemResponse> call, Response<AiDtos.ItineraryItemResponse> response) {
                                    if (isAdded() && response.isSuccessful()) refreshDetail();
                                }
                                @Override public void onFailure(Call<AiDtos.ItineraryItemResponse> call, Throwable t) {}
                            });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void deleteItineraryItem(long itemId) {
        RetrofitClient.getApiService(requireContext()).deleteItineraryItem(tripId, itemId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (isAdded() && response.isSuccessful()) refreshDetail();
            }
            @Override public void onFailure(Call<Void> call, Throwable t) {}
        });
    }

    private void loadWeather(String city) {
        RetrofitClient.getApiService(requireContext()).getWeather(city).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Phase4Dtos.WeatherResponse> call, Response<Phase4Dtos.WeatherResponse> response) {
                if (!isAdded()) return;
                if (response.isSuccessful() && response.body() != null) {
                    Phase4Dtos.WeatherResponse w = response.body();
                    tvMapWeather.setText(String.format("%s: %.1f°C · %s · Độ ẩm %d%%", w.city, w.temperatureCelsius, w.description, w.humidity));
                } else {
                    tvMapWeather.setText("Chưa có dữ liệu thời tiết cho " + city);
                }
            }
            @Override
            public void onFailure(Call<Phase4Dtos.WeatherResponse> call, Throwable t) {
                if (isAdded()) tvMapWeather.setText("Không tải được thời tiết");
            }
        });
    }

    private void loadBudget() {
        RetrofitClient.getApiService(requireContext()).getBudgetSummary(tripId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Phase4Dtos.BudgetSummaryResponse> call, Response<Phase4Dtos.BudgetSummaryResponse> response) {
                if (!isAdded() || !response.isSuccessful() || response.body() == null) return;
                Phase4Dtos.BudgetSummaryResponse s = response.body();
                lastTotalSpent = s.totalSpent != null ? s.totalSpent : BigDecimal.ZERO;
                BigDecimal totalBudget = s.totalBudget != null ? s.totalBudget : BigDecimal.ZERO;
                BigDecimal remaining = totalBudget.subtract(lastTotalSpent);

                NumberFormat nf = NumberFormat.getInstance(new Locale("vi", "VN"));
                tvBudgetTotalSpent.setText(nf.format(lastTotalSpent.longValue()) + " ₫");

                int percent = 0;
                if (totalBudget.compareTo(BigDecimal.ZERO) > 0) {
                    percent = (int) Math.min(100, Math.round(lastTotalSpent.doubleValue() * 100.0 / totalBudget.doubleValue()));
                }
                pbBudget.setProgress(percent);
                tvBudgetPercent.setText(percent + "% ngân sách");
                tvBudgetSummary.setText("Dự kiến " + nf.format(totalBudget.longValue()) + " ₫ · "
                        + (s.overBudget ? "Vượt " + nf.format(remaining.abs().longValue()) + " ₫" : "Còn lại " + nf.format(remaining.longValue()) + " ₫"));
                tvBudgetSummary.setTextColor(requireContext().getColor(s.overBudget ? R.color.danger_red : R.color.slate));

                float d = requireContext().getResources().getDisplayMetrics().density;
                llExpenses.removeAllViews();
                if (s.expenses != null && !s.expenses.isEmpty()) {
                    for (int i = 0; i < s.expenses.size(); i++) {
                        Phase4Dtos.ExpenseResponse e = s.expenses.get(i);
                        if (i > 0) {
                            View div = new View(requireContext());
                            div.setBackgroundColor(requireContext().getColor(R.color.control_gray));
                            div.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (1 * d)));
                            llExpenses.addView(div);
                        }
                        LinearLayout row = new LinearLayout(requireContext());
                        row.setOrientation(LinearLayout.HORIZONTAL);
                        row.setGravity(Gravity.CENTER_VERTICAL);
                        row.setPadding(0, (int) (12 * d), 0, (int) (12 * d));

                        TextView tv = new TextView(requireContext());
                        tv.setText(e.title);
                        tv.setTextColor(requireContext().getColor(R.color.ink));
                        tv.setTextSize(15f);
                        tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                        row.addView(tv);

                        TextView tvAmt = new TextView(requireContext());
                        tvAmt.setText(nf.format(e.amount.longValue()) + " ₫");
                        tvAmt.setTextColor(requireContext().getColor(R.color.ink));
                        tvAmt.setTextSize(15f);
                        tvAmt.setTypeface(null, Typeface.BOLD);
                        tvAmt.setPadding(0, 0, (int) (10 * d), 0);
                        row.addView(tvAmt);

                        TextView del = new TextView(requireContext());
                        del.setText("Xóa");
                        del.setTextColor(requireContext().getColor(R.color.slate));
                        del.setTextSize(12f);
                        del.setEnabled(online);
                        del.setOnClickListener(v -> RetrofitClient.getApiService(requireContext()).deleteExpense(tripId, e.id).enqueue(new Callback<>() {
                            @Override public void onResponse(Call<Void> c, Response<Void> r) { if (isAdded() && r.isSuccessful()) loadBudget(); }
                            @Override public void onFailure(Call<Void> c, Throwable t) {}
                        }));
                        row.addView(del);
                        llExpenses.addView(row);
                    }
                } else {
                    TextView empty = new TextView(requireContext());
                    empty.setText("Chưa có khoản chi nào.");
                    empty.setTextColor(requireContext().getColor(R.color.slate));
                    llExpenses.addView(empty);
                }
            }
            @Override public void onFailure(Call<Phase4Dtos.BudgetSummaryResponse> call, Throwable t) {}
        });
    }

    private void showSplitBillDialog() {
        EditText etMembers = new EditText(requireContext());
        etMembers.setHint("Số thành viên (VD: 2)");
        etMembers.setText("2");
        etMembers.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        etMembers.setPadding(48, 28, 48, 20);
        new AlertDialog.Builder(requireContext())
                .setTitle("Chia tiền nhóm")
                .setView(etMembers)
                .setPositiveButton("Tính", (d, w) -> {
                    int count = 2;
                    try {
                        count = Math.max(1, Integer.parseInt(etMembers.getText().toString().trim()));
                    } catch (NumberFormatException ignored) {}
                    NumberFormat nf = NumberFormat.getInstance(new Locale("vi", "VN"));
                    long perPerson = Math.round(lastTotalSpent.doubleValue() / count);
                    Toast.makeText(requireContext(),
                            "Mỗi người: " + nf.format(perPerson) + " ₫ (" + count + " người)",
                            Toast.LENGTH_LONG).show();
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    private void showAddExpenseDialog() {
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(40, 20, 40, 10);
        EditText etTitle = new EditText(requireContext());
        etTitle.setHint("Khoản chi");
        form.addView(etTitle);
        EditText etAmount = new EditText(requireContext());
        etAmount.setHint("Số tiền (VND)");
        etAmount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        form.addView(etAmount);
        new AlertDialog.Builder(requireContext())
                .setTitle("Thêm chi tiêu")
                .setView(form)
                .setPositiveButton("Thêm", (d, w) -> {
                    String title = etTitle.getText().toString().trim();
                    String amt = etAmount.getText().toString().trim();
                    if (title.isEmpty() || amt.isEmpty()) return;
                    RetrofitClient.getApiService(requireContext())
                            .addExpense(tripId, new Phase4Dtos.CreateExpenseRequest(title, new BigDecimal(amt), "OTHER", null))
                            .enqueue(new Callback<>() {
                                @Override public void onResponse(Call<Phase4Dtos.ExpenseResponse> c, Response<Phase4Dtos.ExpenseResponse> r) { if (isAdded() && r.isSuccessful()) loadBudget(); }
                                @Override public void onFailure(Call<Phase4Dtos.ExpenseResponse> c, Throwable t) {}
                            });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void loadChecklist() {
        RetrofitClient.getApiService(requireContext()).getChecklist(tripId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<List<Phase4Dtos.ChecklistItemResponse>> call, Response<List<Phase4Dtos.ChecklistItemResponse>> response) {
                if (!isAdded() || !response.isSuccessful() || response.body() == null) return;
                llChecklist.removeAllViews();
                int doneCount = 0;
                int totalCount = response.body().size();
                float d = requireContext().getResources().getDisplayMetrics().density;
                for (int i = 0; i < totalCount; i++) {
                    Phase4Dtos.ChecklistItemResponse item = response.body().get(i);
                    if (item.checked) doneCount++;
                    if (i > 0) {
                        View div = new View(requireContext());
                        div.setBackgroundColor(requireContext().getColor(R.color.control_gray));
                        div.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (int) (1 * d)));
                        llChecklist.addView(div);
                    }
                    LinearLayout row = new LinearLayout(requireContext());
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(0, (int) (6 * d), 0, (int) (6 * d));
                    CheckBox cb = new CheckBox(requireContext());
                    cb.setText(item.itemName);
                    cb.setTextColor(requireContext().getColor(R.color.ink));
                    cb.setTextSize(15f);
                    cb.setChecked(item.checked);
                    cb.setEnabled(online);
                    cb.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                    cb.setOnClickListener(v -> RetrofitClient.getApiService(requireContext()).toggleChecklistItem(tripId, item.id).enqueue(new Callback<>() {
                        @Override public void onResponse(Call<Phase4Dtos.ChecklistItemResponse> c, Response<Phase4Dtos.ChecklistItemResponse> r) { if (isAdded() && r.isSuccessful()) loadChecklist(); }
                        @Override public void onFailure(Call<Phase4Dtos.ChecklistItemResponse> c, Throwable t) {}
                    }));
                    row.addView(cb);
                    TextView del = new TextView(requireContext());
                    del.setText("Xóa");
                    del.setTextColor(requireContext().getColor(R.color.slate));
                    del.setTextSize(12f);
                    del.setEnabled(online);
                    del.setOnClickListener(v -> RetrofitClient.getApiService(requireContext()).deleteChecklistItem(tripId, item.id).enqueue(new Callback<>() {
                        @Override public void onResponse(Call<Void> c, Response<Void> r) { if (isAdded() && r.isSuccessful()) loadChecklist(); }
                        @Override public void onFailure(Call<Void> c, Throwable t) {}
                    }));
                    row.addView(del);
                    llChecklist.addView(row);
                }
                if (tvPackingProgress != null) {
                    tvPackingProgress.setText(doneCount + " / " + totalCount + " đã xếp");
                }
            }
            @Override public void onFailure(Call<List<Phase4Dtos.ChecklistItemResponse>> call, Throwable t) {}
        });
    }

    private void addChecklistItem() {
        String name = etChecklistItem.getText().toString().trim();
        if (name.isEmpty()) return;
        RetrofitClient.getApiService(requireContext())
                .addChecklistItem(tripId, new Phase4Dtos.CreateChecklistRequest(name))
                .enqueue(new Callback<>() {
                    @Override public void onResponse(Call<Phase4Dtos.ChecklistItemResponse> c, Response<Phase4Dtos.ChecklistItemResponse> r) {
                        if (isAdded() && r.isSuccessful()) {
                            etChecklistItem.setText("");
                            loadChecklist();
                        }
                    }
                    @Override public void onFailure(Call<Phase4Dtos.ChecklistItemResponse> c, Throwable t) {}
                });
    }
}
