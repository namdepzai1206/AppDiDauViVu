package com.didauvivu.ui.auth;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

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

public class RegisterActivity extends AppCompatActivity {

    private ObjectAnimator floatAnimator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        View registerContainer = findViewById(R.id.registerContainer);
        View registerHeaderBlock = findViewById(R.id.registerHeaderBlock);
        View registerEmblemBadge = findViewById(R.id.registerEmblemBadge);
        EditText etFullName = findViewById(R.id.etFullName);
        EditText etEmail = findViewById(R.id.etEmail);
        EditText etPassword = findViewById(R.id.etPassword);
        Button btnRegister = findViewById(R.id.btnRegister);

        floatAnimator = MotionHelper.startGentleFloat(registerEmblemBadge);
        MotionHelper.staggerEnter(registerHeaderBlock, etFullName, etEmail, etPassword, btnRegister);
        MotionHelper.attachFocusScale(etFullName);
        MotionHelper.attachFocusScale(etEmail);
        MotionHelper.attachFocusScale(etPassword);
        MotionHelper.attachPressScale(btnRegister);

        btnRegister.setOnClickListener(v -> {
            String fullName = etFullName.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString();
            if (fullName.isEmpty() || email.isEmpty() || password.length() < 6) {
                MotionHelper.shake(registerContainer);
                Toast.makeText(this, "Nhập họ tên, email và mật khẩu (>= 6 ký tự)", Toast.LENGTH_SHORT).show();
                return;
            }
            btnRegister.setEnabled(false);
            RetrofitClient.getApiService(this)
                    .register(new AuthDtos.RegisterRequest(email, password, fullName))
                    .enqueue(new Callback<>() {
                        @Override
                        public void onResponse(Call<AuthDtos.AuthResponse> call, Response<AuthDtos.AuthResponse> response) {
                            btnRegister.setEnabled(true);
                            if (response.isSuccessful() && response.body() != null) {
                                AuthDtos.AuthResponse body = response.body();
                                new SessionManager(RegisterActivity.this).saveSession(body.token, body.user.email);
                                startActivity(new Intent(RegisterActivity.this, MainActivity.class));
                                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                                finishAffinity();
                            } else {
                                MotionHelper.shake(registerContainer);
                                Toast.makeText(RegisterActivity.this, "Đăng ký thất bại (email đã tồn tại?)", Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onFailure(Call<AuthDtos.AuthResponse> call, Throwable t) {
                            btnRegister.setEnabled(true);
                            MotionHelper.shake(registerContainer);
                            Toast.makeText(RegisterActivity.this, "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    });
        });
    }

    @Override
    protected void onDestroy() {
        if (floatAnimator != null) {
            floatAnimator.cancel();
        }
        super.onDestroy();
    }
}
