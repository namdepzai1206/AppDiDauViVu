package com.didauvivu.ui;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.didauvivu.R;
import com.didauvivu.ui.ai.AiPlannerActivity;
import com.didauvivu.ui.auth.LoginActivity;
import com.didauvivu.ui.tabs.AiChatFragment;
import com.didauvivu.ui.tabs.HomeFragment;
import com.didauvivu.ui.tabs.ItineraryFragment;
import com.didauvivu.ui.tabs.ProfileFragment;
import com.didauvivu.util.MotionHelper;
import com.didauvivu.util.NetworkUtils;
import com.didauvivu.util.SessionManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class MainActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private BottomNavigationView bottomNav;
    private ViewGroup topBarContainer;
    private View topbarDefault;
    private View topbarSearch;
    private EditText etTopSearch;
    private long selectedTripId = -1L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);
        if (!sessionManager.isLoggedIn()) {
            goToLogin();
            return;
        }
        setContentView(R.layout.activity_main);

        TextView offlineBanner = findViewById(R.id.tvOfflineBanner);
        boolean online = NetworkUtils.isOnline(this);
        offlineBanner.setVisibility(online ? View.GONE : View.VISIBLE);

        topBarContainer = findViewById(R.id.topBarContainer);
        topbarDefault = findViewById(R.id.topbarDefault);
        topbarSearch = findViewById(R.id.topbarSearch);
        etTopSearch = findViewById(R.id.etTopSearch);
        ImageButton btnTopSearch = findViewById(R.id.btnTopSearch);
        ImageButton btnTopAdd = findViewById(R.id.btnTopAdd);
        TextView btnCloseSearch = findViewById(R.id.btnCloseSearch);
        bottomNav = findViewById(R.id.bottomNav);

        btnTopAdd.setEnabled(online);
        btnTopAdd.setOnClickListener(v -> startActivity(new Intent(this, AiPlannerActivity.class)));
        MotionHelper.attachPressScale(btnTopSearch);
        MotionHelper.attachPressScale(btnTopAdd);

        btnTopSearch.setOnClickListener(v -> openTopSearch());
        btnCloseSearch.setOnClickListener(v -> closeTopSearch());

        etTopSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                Fragment current = getSupportFragmentManager().findFragmentById(R.id.flFragmentContainer);
                if (current instanceof HomeFragment home) {
                    home.filterTrips(s != null ? s.toString() : "");
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                switchFragment(new HomeFragment());
                return true;
            } else if (id == R.id.nav_schedule) {
                switchFragment(ItineraryFragment.newInstance(selectedTripId));
                return true;
            } else if (id == R.id.nav_ai_chat) {
                switchFragment(AiChatFragment.newInstance(selectedTripId));
                return true;
            } else if (id == R.id.nav_profile) {
                switchFragment(new ProfileFragment());
                return true;
            }
            return false;
        });

        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.nav_home);
        }
    }

    private void openTopSearch() {
        if (bottomNav.getSelectedItemId() != R.id.nav_home) {
            bottomNav.setSelectedItemId(R.id.nav_home);
        }
        if (MotionHelper.isMotionEnabled()) {
            AutoTransition transition = new AutoTransition();
            transition.setDuration(200);
            transition.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
            TransitionManager.beginDelayedTransition(topBarContainer, transition);
        }
        topbarDefault.setVisibility(View.GONE);
        topbarSearch.setVisibility(View.VISIBLE);
        etTopSearch.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(etTopSearch, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void closeTopSearch() {
        etTopSearch.setText("");
        if (MotionHelper.isMotionEnabled()) {
            AutoTransition transition = new AutoTransition();
            transition.setDuration(200);
            transition.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
            TransitionManager.beginDelayedTransition(topBarContainer, transition);
        }
        topbarSearch.setVisibility(View.GONE);
        topbarDefault.setVisibility(View.VISIBLE);
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(etTopSearch.getWindowToken(), 0);
        }
    }

    public void openTripInScheduleTab(long tripId) {
        this.selectedTripId = tripId;
        bottomNav.setSelectedItemId(R.id.nav_schedule);
    }

    public void openProfileTab() {
        bottomNav.setSelectedItemId(R.id.nav_profile);
    }

    public void setSelectedTripId(long tripId) {
        this.selectedTripId = tripId;
    }

    public long getSelectedTripId() {
        return selectedTripId;
    }

    public void goToLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    private void switchFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
                .replace(R.id.flFragmentContainer, fragment)
                .commit();
    }
}
