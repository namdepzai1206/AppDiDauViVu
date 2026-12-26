package com.didauvivu.ui.tabs;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.didauvivu.R;
import com.didauvivu.data.local.TripEntity;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.dto.AiDtos;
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

public class AiChatFragment extends Fragment {

    private static final String ARG_TRIP_ID = "trip_id";

    private Long tripId;
    private TripRepository tripRepository;
    private List<TripEntity> availableTrips = new ArrayList<>();
    private TextView tvChatTripContext;
    private LinearLayout llMessages;
    private LinearLayout llQuickChips;
    private ScrollView scrollChat;
    private EditText etMessage;
    private ImageButton btnSend;

    public static AiChatFragment newInstance(long tripId) {
        AiChatFragment f = new AiChatFragment();
        Bundle args = new Bundle();
        args.putLong(ARG_TRIP_ID, tripId);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_ai_chat, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        long argId = getArguments() != null ? getArguments().getLong(ARG_TRIP_ID, -1L) : -1L;
        if (argId <= 0 && getActivity() instanceof MainActivity main) {
            argId = main.getSelectedTripId();
        }
        tripId = argId > 0 ? argId : null;

        tvChatTripContext = view.findViewById(R.id.tvChatTripContext);
        TextView tvSwitchTrip = view.findViewById(R.id.tvSwitchTrip);
        TextView tvQuickCreateAi = view.findViewById(R.id.tvQuickCreateAi);
        llMessages = view.findViewById(R.id.llMessages);
        llQuickChips = view.findViewById(R.id.llQuickChips);
        scrollChat = view.findViewById(R.id.scrollChat);
        etMessage = view.findViewById(R.id.etMessage);
        btnSend = view.findViewById(R.id.btnSend);

        boolean online = NetworkUtils.isOnline(requireContext());
        btnSend.setEnabled(online);

        MotionHelper.attachPressScale(btnSend);
        MotionHelper.attachFocusScale(etMessage);

        tvQuickCreateAi.setOnClickListener(v -> startActivity(new Intent(requireContext(), AiPlannerActivity.class)));
        tvSwitchTrip.setOnClickListener(v -> showTripSwitcher());
        btnSend.setOnClickListener(v -> sendMessage(etMessage.getText().toString().trim()));

        setupQuickChips();

        tripRepository = new TripRepository(requireContext());
        tripRepository.observeAllTrips().observe(getViewLifecycleOwner(), trips -> {
            availableTrips = trips != null ? trips : new ArrayList<>();
            updateTripContextLabel();
        });

        if (online) {
            loadHistory();
        } else {
            appendWelcomeIfEmpty();
        }
    }

    private void updateTripContextLabel() {
        if (!isAdded()) return;
        if (tripId == null) {
            tvChatTripContext.setText("Đang hỗ trợ: Trợ lý du lịch");
            return;
        }
        for (TripEntity t : availableTrips) {
            if (t.id == tripId) {
                tvChatTripContext.setText("Đang hỗ trợ: " + t.title);
                return;
            }
        }
        // Stale tripId not owned by current user -> fall back safely
        tripId = availableTrips.isEmpty() ? null : availableTrips.get(0).id;
        if (getActivity() instanceof MainActivity main) {
            main.setSelectedTripId(tripId != null ? tripId : -1L);
        }
        if (tripId != null) {
            tvChatTripContext.setText("Đang hỗ trợ: " + availableTrips.get(0).title);
        } else {
            tvChatTripContext.setText("Đang hỗ trợ: Trợ lý du lịch");
        }
    }

    private void showTripSwitcher() {
        if (availableTrips.isEmpty()) {
            Toast.makeText(requireContext(), "Chưa có chuyến đi nào để chọn", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[availableTrips.size()];
        for (int i = 0; i < availableTrips.size(); i++) {
            names[i] = availableTrips.get(i).title + " (" + availableTrips.get(i).destination + ")";
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Chọn chuyến đi")
                .setItems(names, (dialog, which) -> {
                    TripEntity chosen = availableTrips.get(which);
                    tripId = chosen.id;
                    if (getActivity() instanceof MainActivity main) {
                        main.setSelectedTripId(chosen.id);
                    }
                    updateTripContextLabel();
                    if (NetworkUtils.isOnline(requireContext())) {
                        loadHistory();
                    }
                })
                .show();
    }

    private void setupQuickChips() {
        llQuickChips.removeAllViews();
        String[][] chips = {
                {"Gợi ý quán ăn tối", "Gợi ý quán ăn tối gần trung tâm"},
                {"Tối ưu đường đi", "Tối ưu lại thứ tự di chuyển ngày 1"},
                {"Ước tính chi phí", "Ước tính lại chi phí cho nhóm"}
        };
        float d = requireContext().getResources().getDisplayMetrics().density;
        for (String[] pair : chips) {
            TextView chip = new TextView(requireContext());
            chip.setText(pair[0]);
            chip.setTextColor(requireContext().getColor(R.color.ink));
            chip.setTextSize(12f);
            chip.setTypeface(null, Typeface.BOLD);
            chip.setBackgroundResource(R.drawable.bg_pill_steel_outlined);
            chip.setGravity(Gravity.CENTER);
            chip.setMinHeight((int) (36 * d));
            chip.setPadding((int) (14 * d), (int) (7 * d), (int) (14 * d), (int) (7 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd((int) (8 * d));
            chip.setLayoutParams(lp);
            MotionHelper.attachPressScale(chip);
            chip.setOnClickListener(v -> {
                if (NetworkUtils.isOnline(requireContext())) {
                    sendMessage(pair[1]);
                } else {
                    Toast.makeText(requireContext(), "Cần kết nối mạng để chat với AI", Toast.LENGTH_SHORT).show();
                }
            });
            llQuickChips.addView(chip);
        }
    }

    private void loadHistory() {
        RetrofitClient.getApiService(requireContext()).getChatHistory(tripId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<List<AiDtos.ChatMessageResponse>> call, Response<List<AiDtos.ChatMessageResponse>> response) {
                if (!isAdded()) return;
                if (response.code() == 401) {
                    new SessionManager(requireContext()).clear();
                    if (getActivity() instanceof MainActivity main) main.goToLogin();
                    return;
                }
                if (response.code() == 403 && tripId != null) {
                    tripId = null;
                    if (getActivity() instanceof MainActivity main) main.setSelectedTripId(-1L);
                    updateTripContextLabel();
                    loadHistory();
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    llMessages.removeAllViews();
                    for (AiDtos.ChatMessageResponse msg : response.body()) {
                        appendMessage(msg.content, "USER".equals(msg.senderRole), false);
                    }
                    appendWelcomeIfEmpty();
                }
            }

            @Override
            public void onFailure(Call<List<AiDtos.ChatMessageResponse>> call, Throwable t) {
                if (isAdded()) Toast.makeText(requireContext(), "Không tải được lịch sử chat", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void appendWelcomeIfEmpty() {
        if (llMessages.getChildCount() == 0) {
            appendMessage("Chào bạn, mình đã sẵn sàng hỗ trợ lịch trình của nhóm. Bạn muốn tìm quán ăn, điều chỉnh giờ hay dự phòng thời tiết?", false, false);
        }
    }

    private void sendMessage(String text) {
        if (text.isEmpty()) return;
        etMessage.setText("");
        appendMessage(text, true, true);
        sendChatRequest(text, true);
    }

    private void sendChatRequest(String text, boolean allowFallbackRetry) {
        btnSend.setEnabled(false);

        RetrofitClient.getApiService(requireContext()).chat(new AiDtos.ChatRequest(tripId, text)).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<AiDtos.ChatMessageResponse> call, Response<AiDtos.ChatMessageResponse> response) {
                if (!isAdded()) return;
                if (response.code() == 401) {
                    btnSend.setEnabled(NetworkUtils.isOnline(requireContext()));
                    new SessionManager(requireContext()).clear();
                    if (getActivity() instanceof MainActivity main) main.goToLogin();
                    return;
                }
                if (response.code() == 403 && tripId != null && allowFallbackRetry) {
                    tripId = null;
                    if (getActivity() instanceof MainActivity main) main.setSelectedTripId(-1L);
                    updateTripContextLabel();
                    sendChatRequest(text, false);
                    return;
                }
                btnSend.setEnabled(NetworkUtils.isOnline(requireContext()));
                if (response.isSuccessful() && response.body() != null) {
                    appendMessage(response.body().content, false, true);
                } else {
                    Toast.makeText(requireContext(), "AI không phản hồi (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<AiDtos.ChatMessageResponse> call, Throwable t) {
                if (!isAdded()) return;
                btnSend.setEnabled(NetworkUtils.isOnline(requireContext()));
                Toast.makeText(requireContext(), "Lỗi kết nối", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void appendMessage(String content, boolean isUser, boolean animate) {
        if (!isAdded()) return;
        float d = requireContext().getResources().getDisplayMetrics().density;

        LinearLayout wrapper = new LinearLayout(requireContext());
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setGravity(isUser ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams wrapLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        wrapLp.bottomMargin = (int) (14 * d);
        wrapper.setLayoutParams(wrapLp);

        TextView bubble = new TextView(requireContext());
        bubble.setText(content);
        bubble.setTextColor(requireContext().getColor(isUser ? R.color.gallery_white : R.color.ink));
        bubble.setTextSize(15f);
        bubble.setLineSpacing(4f, 1.2f);
        bubble.setMaxWidth((int) (296 * d));
        bubble.setPadding((int) (16 * d), (int) (12 * d), (int) (16 * d), (int) (12 * d));
        bubble.setBackgroundResource(isUser ? R.drawable.bg_bubble_user : R.drawable.bg_bubble_ai);
        wrapper.addView(bubble);

        llMessages.addView(wrapper);
        if (animate) {
            MotionHelper.staggerEnter(wrapper);
        }
        scrollChat.post(() -> scrollChat.fullScroll(View.FOCUS_DOWN));
    }
}
