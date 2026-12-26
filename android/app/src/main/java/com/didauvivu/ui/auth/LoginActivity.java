package com.didauvivu.ui.auth;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.didauvivu.R;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.dto.AuthDtos;
import com.didauvivu.ui.MainActivity;
import com.didauvivu.util.MotionHelper;
import com.didauvivu.util.SessionManager;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class LoginActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private ObjectAnimator floatAnimator;
    private boolean isRegisterMode = false;
    private boolean isPasswordVisible = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);
        if (sessionManager.isLoggedIn()) {
            openMain();
            return;
        }
        setContentView(R.layout.activity_login);

        ViewGroup authContainer = findViewById(R.id.authContainer);
        View authEmblemBadge = findViewById(R.id.authEmblemBadge);
        View authHeaderBlock = findViewById(R.id.authHeaderBlock);
        TextView tvAuthHeadline = findViewById(R.id.tvAuthHeadline);
        EditText etFullName = findViewById(R.id.etFullName);
        EditText etEmail = findViewById(R.id.etEmail);
        EditText etPassword = findViewById(R.id.etPassword);
        View passwordContainer = findViewById(R.id.passwordContainer);
        ImageButton btnTogglePassword = findViewById(R.id.btnTogglePassword);
        View authActionRow = findViewById(R.id.authActionRow);
        Button btnLogin = findViewById(R.id.btnLogin);
        Button btnGoRegister = findViewById(R.id.btnGoRegister);
        TextView tvForgotPassword = findViewById(R.id.tvGoRegister);

        // Entrance choreography + ambient float + tactile micro-interactions
        floatAnimator = MotionHelper.startGentleFloat(authEmblemBadge);
        MotionHelper.staggerEnter(authHeaderBlock, etEmail, passwordContainer, authActionRow, tvForgotPassword);
        MotionHelper.attachFocusScale(etFullName);
        MotionHelper.attachFocusScale(etEmail);
        MotionHelper.attachFocusScale(etPassword);
        MotionHelper.attachPressScale(btnLogin);
        MotionHelper.attachPressScale(btnGoRegister);

        btnTogglePassword.setOnClickListener(v -> {
            isPasswordVisible = !isPasswordVisible;
            int sel = etPassword.getSelectionEnd();
            etPassword.setInputType(isPasswordVisible
                    ? (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
                    : (InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD));
            if (sel >= 0 && sel <= etPassword.getText().length()) {
                etPassword.setSelection(sel);
            }
            btnTogglePassword.setImageResource(isPasswordVisible ? R.drawable.ic_visibility_off : R.drawable.ic_visibility);
            btnTogglePassword.setContentDescription(isPasswordVisible ? "Ẩn mật khẩu" : "Hiện mật khẩu");
            if (MotionHelper.isMotionEnabled()) {
                btnTogglePassword.setScaleX(0.84f);
                btnTogglePassword.setScaleY(0.84f);
                btnTogglePassword.animate().scaleX(1f).scaleY(1f).setDuration(180).start();
            }
        });

        btnGoRegister.setOnClickListener(v -> {
            isRegisterMode = !isRegisterMode;
            if (MotionHelper.isMotionEnabled()) {
                AutoTransition transition = new AutoTransition();
                transition.setDuration(240);
                transition.setInterpolator(new PathInterpolator(0.2f, 0f, 0f, 1f));
                TransitionManager.beginDelayedTransition(authContainer, transition);
            }
            etFullName.setVisibility(isRegisterMode ? View.VISIBLE : View.GONE);
            tvAuthHeadline.setText(isRegisterMode ? "Tạo tài khoản." : "Bắt đầu hành trình.");
            btnLogin.setText(isRegisterMode ? "Đăng ký" : "Đăng nhập");
            btnGoRegister.setText(isRegisterMode ? "Đã có tài khoản" : "Tạo tài khoản");
            etPassword.setHint(isRegisterMode ? "Mật khẩu (>= 6 ký tự)" : "Mật khẩu");
        });

        btnLogin.setOnClickListener(v -> {
            String fullName = etFullName.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString();

            if (isRegisterMode) {
                if (fullName.isEmpty()) {
                    MotionHelper.shake(etFullName);
                    Toast.makeText(this, "Vui lòng nhập họ và tên", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (email.isEmpty()) {
                    MotionHelper.shake(etEmail);
                    Toast.makeText(this, "Vui lòng nhập email", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (password.length() < 6) {
                    MotionHelper.shake(passwordContainer);
                    Toast.makeText(this, "Mật khẩu cần ít nhất 6 ký tự", Toast.LENGTH_SHORT).show();
                    return;
                }
                submitRegister(btnLogin, fullName, email, password, authContainer);
            } else {
                if (email.isEmpty()) {
                    MotionHelper.shake(etEmail);
                    Toast.makeText(this, "Vui lòng nhập email", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (password.isEmpty()) {
                    MotionHelper.shake(passwordContainer);
                    Toast.makeText(this, "Vui lòng nhập mật khẩu", Toast.LENGTH_SHORT).show();
                    return;
                }
                submitLogin(btnLogin, email, password, authContainer);
            }
        });

        tvForgotPassword.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("Khôi phục mật khẩu")
                .setMessage("Vui lòng liên hệ quản trị viên hệ thống hoặc sử dụng tài khoản mới để tiếp tục trải nghiệm Đi Đâu Vi Vu.")
                .setPositiveButton("Đã hiểu", null)
                .show());
    }

    private void submitLogin(Button btnLogin, String email, String password, View formRoot) {
        btnLogin.setEnabled(false);
        btnLogin.setText("Đang đăng nhập...");
        RetrofitClient.getApiService(this)
                .login(new AuthDtos.LoginRequest(email, password))
                .enqueue(new Callback<>() {
                    @Override
                    public void onResponse(Call<AuthDtos.AuthResponse> call, Response<AuthDtos.AuthResponse> response) {
                        btnLogin.setEnabled(true);
                        btnLogin.setText("Đăng nhập");
                        if (response.isSuccessful() && response.body() != null) {
                            AuthDtos.AuthResponse body = response.body();
                            sessionManager.saveSession(body.token, body.user.email);
                            openMain();
                        } else {
                            MotionHelper.shake(formRoot);
                            Toast.makeText(LoginActivity.this, "Sai email hoặc mật khẩu", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<AuthDtos.AuthResponse> call, Throwable t) {
                        btnLogin.setEnabled(true);
                        btnLogin.setText("Đăng nhập");
                        MotionHelper.shake(formRoot);
                        Toast.makeText(LoginActivity.this, "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void submitRegister(Button btnSubmit, String fullName, String email, String password, View formRoot) {
        btnSubmit.setEnabled(false);
        btnSubmit.setText("Đang tạo tài khoản...");
        RetrofitClient.getApiService(this)
                .register(new AuthDtos.RegisterRequest(email, password, fullName))
                .enqueue(new Callback<>() {
                    @Override
                    public void onResponse(Call<AuthDtos.AuthResponse> call, Response<AuthDtos.AuthResponse> response) {
                        btnSubmit.setEnabled(true);
                        btnSubmit.setText("Đăng ký");
                        if (response.isSuccessful() && response.body() != null) {
                            AuthDtos.AuthResponse body = response.body();
                            sessionManager.saveSession(body.token, body.user.email);
                            openMain();
                        } else {
                            MotionHelper.shake(formRoot);
                            Toast.makeText(LoginActivity.this, "Đăng ký thất bại (email đã tồn tại?)", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailure(Call<AuthDtos.AuthResponse> call, Throwable t) {
                        btnSubmit.setEnabled(true);
                        btnSubmit.setText("Đăng ký");
                        MotionHelper.shake(formRoot);
                        Toast.makeText(LoginActivity.this, "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    @Override
    protected void onDestroy() {
        if (floatAnimator != null) {
            floatAnimator.cancel();
        }
        super.onDestroy();
    }
}
