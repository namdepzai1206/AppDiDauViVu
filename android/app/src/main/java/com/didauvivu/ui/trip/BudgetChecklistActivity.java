package com.didauvivu.ui.trip;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.didauvivu.BuildConfig;
import com.didauvivu.R;
import com.didauvivu.data.remote.RetrofitClient;
import com.didauvivu.data.remote.StompWebSocketClient;
import com.didauvivu.data.remote.dto.Phase4Dtos;
import com.didauvivu.ui.auth.LoginActivity;
import com.didauvivu.util.NetworkUtils;
import com.didauvivu.util.SessionManager;

import java.math.BigDecimal;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class BudgetChecklistActivity extends AppCompatActivity {

    public static final String EXTRA_TRIP_ID = "trip_id";

    private SessionManager sessionManager;
    private StompWebSocketClient stompClient;
    private long tripId;
    private boolean online;

    private TextView tvBudgetSummary;
    private LinearLayout llExpenses;
    private LinearLayout llChecklist;
    private EditText etChecklistItem;
    private Button btnAddExpense;
    private Button btnAddChecklist;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sessionManager = new SessionManager(this);
        if (!sessionManager.isLoggedIn()) {
            goToLogin();
            return;
        }
        tripId = getIntent().getLongExtra(EXTRA_TRIP_ID, -1L);
        if (tripId <= 0) {
            finish();
            return;
        }
        setContentView(R.layout.activity_budget_checklist);

        TextView offlineBanner = findViewById(R.id.tvOfflineBanner);
        tvBudgetSummary = findViewById(R.id.tvBudgetSummary);
        llExpenses = findViewById(R.id.llExpenses);
        llChecklist = findViewById(R.id.llChecklist);
        etChecklistItem = findViewById(R.id.etChecklistItem);
        btnAddExpense = findViewById(R.id.btnAddExpense);
        btnAddChecklist = findViewById(R.id.btnAddChecklist);

        online = NetworkUtils.isOnline(this);
        offlineBanner.setVisibility(online ? View.GONE : View.VISIBLE);
        btnAddExpense.setEnabled(online);
        btnAddChecklist.setEnabled(online);

        if (online) {
            loadBudget();
            loadChecklist();
            connectStomp();
        } else {
            tvBudgetSummary.setText("Ngoại tuyến — chỉ xem khi có kết nối");
        }

        btnAddExpense.setOnClickListener(v -> showAddExpenseDialog());
        btnAddChecklist.setOnClickListener(v -> addChecklistItem());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (stompClient != null) {
            stompClient.disconnect();
        }
    }

    private void connectStomp() {
        stompClient = new StompWebSocketClient(
                RetrofitClient.getOkHttpClient(this),
                BuildConfig.WS_URL,
                new StompWebSocketClient.MessageListener() {
                    @Override
                    public void onConnected() {
                        stompClient.subscribe("/topic/trips/" + tripId);
                    }

                    @Override
                    public void onMessage(String destination, String body) {
                        runOnUiThread(() -> {
                            loadBudget();
                            loadChecklist();
                        });
                    }

                    @Override
                    public void onError(String reason) {}

                    @Override
                    public void onDisconnected() {}
                }
        );
        stompClient.connect(sessionManager.getToken());
    }

    private void loadBudget() {
        RetrofitClient.getApiService(this).getBudgetSummary(tripId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Phase4Dtos.BudgetSummaryResponse> call, Response<Phase4Dtos.BudgetSummaryResponse> response) {
                if (response.code() == 401) {
                    sessionManager.clear();
                    goToLogin();
                    return;
                }
                if (response.isSuccessful() && response.body() != null) {
                    renderBudget(response.body());
                }
            }

            @Override
            public void onFailure(Call<Phase4Dtos.BudgetSummaryResponse> call, Throwable t) {
                Toast.makeText(BudgetChecklistActivity.this, "Lỗi tải ngân sách", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void renderBudget(Phase4Dtos.BudgetSummaryResponse summary) {
        String status = summary.overBudget ? " • VƯỢT NGÂN SÁCH!" : "";
        tvBudgetSummary.setText("Đã chi: " + summary.totalSpent.toPlainString()
                + " / " + summary.totalBudget.toPlainString() + " VND" + status);
        tvBudgetSummary.setTextColor(summary.overBudget ? Color.parseColor("#C62828") : Color.parseColor("#212121"));

        llExpenses.removeAllViews();
        if (summary.expenses == null || summary.expenses.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Chưa có khoản chi tiêu nào.");
            llExpenses.addView(empty);
            return;
        }
        for (Phase4Dtos.ExpenseResponse exp : summary.expenses) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(16, 12, 16, 12);

            TextView tv = new TextView(this);
            tv.setText(exp.title + " (" + exp.category + "): " + exp.amount.toPlainString() + " VND");
            tv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(tv);

            Button btnDel = new Button(this);
            btnDel.setText("Xóa");
            btnDel.setAllCaps(false);
            btnDel.setTextColor(getColor(R.color.ink));
            btnDel.setBackgroundResource(R.drawable.bg_pill_outlined);
            btnDel.setEnabled(online);
            btnDel.setOnClickListener(v -> deleteExpense(exp.id));
            row.addView(btnDel);

            llExpenses.addView(row);
        }
    }

    private void showAddExpenseDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(40, 20, 40, 10);

        EditText etTitle = new EditText(this);
        etTitle.setHint("Khoản chi (VD: Ăn tối)");
        form.addView(etTitle);

        EditText etAmount = new EditText(this);
        etAmount.setHint("Số tiền (VND)");
        etAmount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        form.addView(etAmount);

        EditText etCategory = new EditText(this);
        etCategory.setHint("FOOD / TRANSPORT / STAY / TICKET / OTHER");
        etCategory.setText("FOOD");
        form.addView(etCategory);

        new AlertDialog.Builder(this)
                .setTitle("Thêm chi tiêu")
                .setView(form)
                .setPositiveButton("Thêm", (d, w) -> {
                    String title = etTitle.getText().toString().trim();
                    String amountStr = etAmount.getText().toString().trim();
                    String cat = etCategory.getText().toString().trim().toUpperCase();
                    if (title.isEmpty() || amountStr.isEmpty()) return;
                    RetrofitClient.getApiService(this)
                            .addExpense(tripId, new Phase4Dtos.CreateExpenseRequest(title, new BigDecimal(amountStr), cat, null))
                            .enqueue(new Callback<>() {
                                @Override
                                public void onResponse(Call<Phase4Dtos.ExpenseResponse> call, Response<Phase4Dtos.ExpenseResponse> response) {
                                    if (response.isSuccessful()) loadBudget();
                                    else Toast.makeText(BudgetChecklistActivity.this, "Thêm thất bại", Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onFailure(Call<Phase4Dtos.ExpenseResponse> call, Throwable t) {
                                    Toast.makeText(BudgetChecklistActivity.this, "Lỗi mạng", Toast.LENGTH_SHORT).show();
                                }
                            });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void deleteExpense(long expenseId) {
        RetrofitClient.getApiService(this).deleteExpense(tripId, expenseId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) loadBudget();
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {}
        });
    }

    private void loadChecklist() {
        RetrofitClient.getApiService(this).getChecklist(tripId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<List<Phase4Dtos.ChecklistItemResponse>> call, Response<List<Phase4Dtos.ChecklistItemResponse>> response) {
                if (response.isSuccessful() && response.body() != null) {
                    renderChecklist(response.body());
                }
            }

            @Override
            public void onFailure(Call<List<Phase4Dtos.ChecklistItemResponse>> call, Throwable t) {}
        });
    }

    private void renderChecklist(List<Phase4Dtos.ChecklistItemResponse> items) {
        llChecklist.removeAllViews();
        for (Phase4Dtos.ChecklistItemResponse item : items) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);

            CheckBox cb = new CheckBox(this);
            cb.setText(item.itemName);
            cb.setChecked(item.checked);
            cb.setEnabled(online);
            cb.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            cb.setOnClickListener(v -> toggleChecklistItem(item.id));
            row.addView(cb);

            Button btnDel = new Button(this);
            btnDel.setText("Xóa");
            btnDel.setAllCaps(false);
            btnDel.setTextColor(getColor(R.color.ink));
            btnDel.setBackgroundResource(R.drawable.bg_pill_outlined);
            btnDel.setEnabled(online);
            btnDel.setOnClickListener(v -> deleteChecklistItem(item.id));
            row.addView(btnDel);

            llChecklist.addView(row);
        }
    }

    private void addChecklistItem() {
        String name = etChecklistItem.getText().toString().trim();
        if (name.isEmpty()) return;
        btnAddChecklist.setEnabled(false);
        RetrofitClient.getApiService(this)
                .addChecklistItem(tripId, new Phase4Dtos.CreateChecklistRequest(name))
                .enqueue(new Callback<>() {
                    @Override
                    public void onResponse(Call<Phase4Dtos.ChecklistItemResponse> call, Response<Phase4Dtos.ChecklistItemResponse> response) {
                        btnAddChecklist.setEnabled(NetworkUtils.isOnline(BudgetChecklistActivity.this));
                        if (response.isSuccessful()) {
                            etChecklistItem.setText("");
                            loadChecklist();
                        }
                    }

                    @Override
                    public void onFailure(Call<Phase4Dtos.ChecklistItemResponse> call, Throwable t) {
                        btnAddChecklist.setEnabled(NetworkUtils.isOnline(BudgetChecklistActivity.this));
                    }
                });
    }

    private void toggleChecklistItem(long itemId) {
        RetrofitClient.getApiService(this).toggleChecklistItem(tripId, itemId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Phase4Dtos.ChecklistItemResponse> call, Response<Phase4Dtos.ChecklistItemResponse> response) {
                if (response.isSuccessful()) loadChecklist();
            }

            @Override
            public void onFailure(Call<Phase4Dtos.ChecklistItemResponse> call, Throwable t) {}
        });
    }

    private void deleteChecklistItem(long itemId) {
        RetrofitClient.getApiService(this).deleteChecklistItem(tripId, itemId).enqueue(new Callback<>() {
            @Override
            public void onResponse(Call<Void> call, Response<Void> response) {
                if (response.isSuccessful()) loadChecklist();
            }

            @Override
            public void onFailure(Call<Void> call, Throwable t) {}
        });
    }

    private void goToLogin() {
        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}
