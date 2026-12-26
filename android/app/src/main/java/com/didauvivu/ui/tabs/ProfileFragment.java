package com.didauvivu.ui.tabs;

import android.app.AlertDialog;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.didauvivu.R;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.dto.AuthDtos;
import com.didauvivu.data.repository.TripRepository;
import com.didauvivu.ui.MainActivity;
import com.didauvivu.util.MotionHelper;
import com.didauvivu.util.NetworkUtils;
import com.didauvivu.util.SessionManager;

import java.util.LinkedHashSet;
import java.util.Set;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class ProfileFragment extends Fragment {

    private static final String[] DEFAULT_PREFS = {"Ẩm thực", "Nghỉ dưỡng", "Khám phá", "Check-in"};

    private SessionManager sessionManager;
    private TextView tvAvatarInitials;
    private TextView tvFullName;
    private TextView tvUserEmail;
    private TextView tvCacheStatus;
    private LinearLayout llPrefRow1;
    private LinearLayout llPrefRow2;

    private String currentFullName = "";
    private final Set<String> selectedPrefs = new LinkedHashSet<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        sessionManager = new SessionManager(requireContext());

        View profileHeaderBand = view.findViewById(R.id.profileHeaderBand);
        View profileSettingsCard = view.findViewById(R.id.profileSettingsCard);
        tvAvatarInitials = view.findViewById(R.id.tvAvatarInitials);
        tvFullName = view.findViewById(R.id.tvFullName);
        tvUserEmail = view.findViewById(R.id.tvUserEmail);
        tvCacheStatus = view.findViewById(R.id.tvCacheStatus);
        llPrefRow1 = view.findViewById(R.id.llProfilePrefRow1);
        llPrefRow2 = view.findViewById(R.id.llProfilePrefRow2);
        TextView tvEditProfile = view.findViewById(R.id.tvEditProfile);
        TextView tvManageOffline = view.findViewById(R.id.tvManageOffline);
        TextView tvInviteFriends = view.findViewById(R.id.tvInviteFriends);
        TextView btnLogout = view.findViewById(R.id.btnLogout);

        MotionHelper.staggerEnter(profileHeaderBand, profileSettingsCard);

        String email = sessionManager.getUserEmail();
        tvUserEmail.setText(email != null ? email : "");
        updateAvatarInitials(email);

        boolean online = NetworkUtils.isOnline(requireContext());
        renderPreferencePills();

        TripRepository tripRepository = new TripRepository(requireContext());
        tripRepository.observeAllTrips().observe(getViewLifecycleOwner(), trips -> {
            if (!isAdded()) return;
            int count = trips != null ? trips.size() : 0;
            tvCacheStatus.setText("Đã lưu " + count + " chuyến đi" + (online ? "" : " · Ngoại tuyến"));
        });

        if (online) {
            loadProfile();
        }

        tvEditProfile.setOnClickListener(v -> showEditProfileDialog());
        tvManageOffline.setOnClickListener(v -> Toast.makeText(requireContext(),
                "Room Database đang lưu lịch trình để xem ngoại tuyến.", Toast.LENGTH_SHORT).show());
        tvInviteFriends.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity main) {
                long id = main.getSelectedTripId();
                if (id > 0) {
                    main.openTripInScheduleTab(id);
                } else {
                    Toast.makeText(requireContext(), "Chọn một chuyến đi ở Trang chủ để chia sẻ mã mời.", Toast.LENGTH_SHORT).show();
                }
            }
        });
        btnLogout.setOnClickListener(v -> {
            sessionManager.clear();
            if (getActivity() instanceof MainActivity main) main.goToLogin();
        });
    }

    private void updateAvatarInitials(String nameOrEmail) {
        if (nameOrEmail == null || nameOrEmail.trim().isEmpty()) {
            tvAvatarInitials.setText("ĐV");
            return;
        }
        String[] parts = nameOrEmail.trim().split("\\s+");
        if (parts.length >= 2) {
            String initials = ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
            tvAvatarInitials.setText(initials);
        } else {
            tvAvatarInitials.setText(nameOrEmail.substring(0, Math.min(2, nameOrEmail.length())).toUpperCase());
        }
    }

    private void renderPreferencePills() {
        if (!isAdded()) return;
        llPrefRow1.removeAllViews();
        llPrefRow2.removeAllViews();
        float d = requireContext().getResources().getDisplayMetrics().density;

        for (int i = 0; i < DEFAULT_PREFS.length; i++) {
            String pref = DEFAULT_PREFS[i];
            boolean active = selectedPrefs.contains(pref);
            TextView pill = new TextView(requireContext());
            pill.setText(pref);
            pill.setTextSize(12f);
            pill.setTypeface(null, Typeface.BOLD);
            pill.setGravity(Gravity.CENTER);
            pill.setMinHeight((int) (40 * d));
            pill.setPadding((int) (16 * d), (int) (8 * d), (int) (16 * d), (int) (8 * d));
            pill.setBackgroundResource(active ? R.drawable.bg_pill_ink : R.drawable.bg_pill_steel_outlined);
            pill.setTextColor(requireContext().getColor(active ? R.color.gallery_white : R.color.ink));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd((int) (8 * d));
            pill.setLayoutParams(lp);
            MotionHelper.attachPressScale(pill);

            pill.setOnClickListener(v -> {
                if (selectedPrefs.contains(pref)) {
                    selectedPrefs.remove(pref);
                } else {
                    selectedPrefs.add(pref);
                }
                renderPreferencePills();
                if (NetworkUtils.isOnline(requireContext()) && !currentFullName.isEmpty()) {
                    saveProfile(currentFullName, String.join(", ", selectedPrefs), false);
                }
            });

            if (i < 3) {
                llPrefRow1.addView(pill);
            } else {
                llPrefRow2.addView(pill);
            }
        }
    }

    private void showEditProfileDialog() {
        if (!NetworkUtils.isOnline(requireContext())) {
            Toast.makeText(requireContext(), "Cần kết nối mạng để chỉnh sửa hồ sơ", Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(48, 24, 48, 12);

        EditText etName = new EditText(requireContext());
        etName.setHint("Họ và tên");
        etName.setText(currentFullName);
        form.addView(etName);

        EditText etPrefs = new EditText(requireContext());
        etPrefs.setHint("Sở thích (VD: Ẩm thực, Khám phá)");
        etPrefs.setText(String.join(", ", selectedPrefs));
        form.addView(etPrefs);

        new AlertDialog.Builder(requireContext())
                .setTitle("Chỉnh sửa hồ sơ")
                .setView(form)
                .setPositiveButton("Lưu", (d, w) -> {
                    String name = etName.getText().toString().trim();
                    String prefs = etPrefs.getText().toString().trim();
                    if (name.isEmpty()) {
                        Toast.makeText(requireContext(), "Vui lòng nhập họ và tên", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    saveProfile(name, prefs, true);
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void loadProfile() {
        RetrofitClient.getApiService(requireContext()).getProfile().enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<AuthDtos.UserProfile> call, Response<AuthDtos.UserProfile> response) {
                if (!isAdded()) return;
                if (response.code() == 401) {
                    sessionManager.clear();
                    if (getActivity() instanceof MainActivity main) main.goToLogin();
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    AuthDtos.UserProfile profile = response.body();
                    currentFullName = profile.fullName != null ? profile.fullName : "";
                    if (!currentFullName.isEmpty()) {
                        tvFullName.setText(currentFullName);
                        updateAvatarInitials(currentFullName);
                    }
                    selectedPrefs.clear();
                    if (profile.travelPreferences != null) {
                        for (String p : profile.travelPreferences.split(",")) {
                            String trimmed = p.trim();
                            if (!trimmed.isEmpty()) selectedPrefs.add(trimmed);
                        }
                    }
                    renderPreferencePills();
                }
            }

            @Override
            public void onFailure(Call<AuthDtos.UserProfile> call, Throwable t) {
                if (isAdded()) Toast.makeText(requireContext(), "Không tải được hồ sơ", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void saveProfile(String fullName, String prefs, boolean showToast) {
        RetrofitClient.getApiService(requireContext())
                .updateProfile(new AuthDtos.UpdateProfileRequest(fullName, prefs.isEmpty() ? null : prefs))
                .enqueue(new Callback<>() {
                    @Override
                    public void onResponse(Call<AuthDtos.UserProfile> call, Response<AuthDtos.UserProfile> response) {
                        if (!isAdded()) return;
                        if (response.code() == 401) {
                            sessionManager.clear();
                            if (getActivity() instanceof MainActivity main) main.goToLogin();
                            return;
                        }
                        if (response.isSuccessful()) {
                            currentFullName = fullName;
                            tvFullName.setText(fullName);
                            updateAvatarInitials(fullName);
                            if (showToast) {
                                Toast.makeText(requireContext(), "Đã lưu hồ sơ", Toast.LENGTH_SHORT).show();
                            }
                        } else if (showToast) {
                            Toast.makeText(requireContext(), "Lưu thất bại", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<AuthDtos.UserProfile> call, Throwable t) {
                        if (isAdded() && showToast) {
                            Toast.makeText(requireContext(), "Lỗi kết nối", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }
}
