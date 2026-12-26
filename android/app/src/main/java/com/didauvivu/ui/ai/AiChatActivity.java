package com.didauvivu.ui.ai;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.didauvivu.R;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.dto.AiDtos;
import com.didauvivu.ui.auth.LoginActivity;
import com.didauvivu.util.NetworkUtils;
import com.didauvivu.util.SessionManager;

import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class AiChatActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private LinearLayout llMessages;
    private ScrollView scrollChat;
    private EditText etMessage;
    private Button btnSend;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);
        if (!sessionManager.isLoggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_ai_chat);

        llMessages = findViewById(R.id.llMessages);
        scrollChat = findViewById(R.id.scrollChat);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);

        boolean online = NetworkUtils.isOnline(this);
        btnSend.setEnabled(online);
        if (online) {
            loadHistory();
        }

        btnSend.setOnClickListener(v -> sendMessage());
    }

    private void loadHistory() {
        RetrofitClient.getApiService(this).getChatHistory(null).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<List<AiDtos.ChatMessageResponse>> call, Response<List<AiDtos.ChatMessageResponse>> response) {
                if (response.code() == 401) {
                    sessionManager.clear();
                    startActivity(new Intent(AiChatActivity.this, LoginActivity.class));
                    finish();
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    llMessages.removeAllViews();
                    for (AiDtos.ChatMessageResponse msg : response.body()) {
                        appendMessage("USER".equals(msg.senderRole) ? "Bạn" : "AI", msg.content, "USER".equals(msg.senderRole));
                    }
                }
            }

            @Override
            public void onFailure(Call<List<AiDtos.ChatMessageResponse>> call, Throwable t) {
                Toast.makeText(AiChatActivity.this, "Không tải được lịch sử chat", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void sendMessage() {
        String text = etMessage.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        etMessage.setText("");
        appendMessage("Bạn", text, true);
        btnSend.setEnabled(false);
        btnSend.setText("...");

        RetrofitClient.getApiService(this).chat(new AiDtos.ChatRequest(null, text)).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<AiDtos.ChatMessageResponse> call, Response<AiDtos.ChatMessageResponse> response) {
                btnSend.setEnabled(NetworkUtils.isOnline(AiChatActivity.this));
                btnSend.setText("Gửi");
                if (response.code() == 401) {
                    sessionManager.clear();
                    startActivity(new Intent(AiChatActivity.this, LoginActivity.class));
                    finish();
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    appendMessage("AI", response.body().content, false);
                } else {
                    Toast.makeText(AiChatActivity.this, "AI không phản hồi (" + response.code() + ")", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onFailure(Call<AiDtos.ChatMessageResponse> call, Throwable t) {
                btnSend.setEnabled(NetworkUtils.isOnline(AiChatActivity.this));
                btnSend.setText("Gửi");
                Toast.makeText(AiChatActivity.this, "Lỗi kết nối: " + t.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void appendMessage(String sender, String content, boolean isUser) {
        TextView tv = new TextView(this);
        tv.setText(sender + ": " + content);
        tv.setTextColor(getColor(R.color.ink));
        tv.setTextSize(15f);
        tv.setPadding(36, 26, 36, 26);
        tv.setBackgroundResource(isUser ? R.drawable.bg_input_multiline_apple : R.drawable.bg_card_apple);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 0, 14);
        tv.setLayoutParams(params);
        llMessages.addView(tv);
        scrollChat.post(() -> scrollChat.fullScroll(View.FOCUS_DOWN));
    }
}
