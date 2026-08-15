package com.trevora.app.ui.expense;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.ExpenseEntity;
import com.trevora.app.data.repository.ExpenseRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Activity presenting complete Trip Expense Tracker analytics,
 * including Trip Total Expense, Category Totals, Expense Pie Chart, and History Timeline.
 */
public class TripExpensesActivity extends AppCompatActivity implements ExpenseAdapter.OnExpenseClickListener {

    public static final String EXTRA_TRIP_ID = "extra_trip_id";

    private String tripId;
    private ExpenseRepository expenseRepository;

    private TextView tvTotalAmount, tvExpenseCountSubtitle;
    private ExpensePieChartView pieChartView;
    private LinearLayout containerCategoryLegends;
    private RecyclerView rvExpensesList;
    private ExpenseAdapter expenseAdapter;
    private ExtendedFloatingActionButton fabAddExpense;

    public static Intent newIntent(Context context, String tripId) {
        Intent intent = new Intent(context, TripExpensesActivity.class);
        intent.putExtra(EXTRA_TRIP_ID, tripId);
        return intent;
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trip_expenses);

        tripId = getIntent().getStringExtra(EXTRA_TRIP_ID);
        if (tripId == null || tripId.isEmpty()) {
            Toast.makeText(this, "Trip not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        expenseRepository = ExpenseRepository.getInstance(this);

        bindViews();
        observeExpenseData();
    }

    private void bindViews() {
        Toolbar toolbar = findViewById(R.id.toolbar_expenses);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        tvTotalAmount = findViewById(R.id.tv_total_expense_amount);
        tvExpenseCountSubtitle = findViewById(R.id.tv_expense_count_subtitle);
        pieChartView = findViewById(R.id.pie_chart_view);
        containerCategoryLegends = findViewById(R.id.container_category_legends);

        rvExpensesList = findViewById(R.id.rv_expenses_list);
        rvExpensesList.setLayoutManager(new LinearLayoutManager(this));
        expenseAdapter = new ExpenseAdapter(this, this);
        rvExpensesList.setAdapter(expenseAdapter);

        fabAddExpense = findViewById(R.id.fab_add_expense);
        fabAddExpense.setOnClickListener(v -> {
            AddExpenseDialogFragment fragment = AddExpenseDialogFragment.newInstance(tripId);
            fragment.show(getSupportFragmentManager(), "add_expense_dialog");
        });
    }

    private void observeExpenseData() {
        expenseRepository.getExpensesLiveData(tripId).observe(this, expenses -> {
            if (expenses != null) {
                expenseAdapter.setExpenses(expenses);
                updateExpenseAnalytics(expenses);
            }
        });

        expenseRepository.syncExpensesFromFirestore(tripId, null);
    }

    private void updateExpenseAnalytics(List<ExpenseEntity> expenses) {
        double grandTotal = 0.0;
        Map<String, Double> totalsMap = new HashMap<>();

        for (ExpenseEntity item : expenses) {
            grandTotal += item.amount;
            String cat = item.category != null ? item.category : ExpenseEntity.CAT_MISC;
            Double existing = totalsMap.get(cat);
            totalsMap.put(cat, (existing != null ? existing : 0.0) + item.amount);
        }

        // Update Total Summary Card
        tvTotalAmount.setText(String.format(Locale.US, "₹ %.2f", grandTotal));
        tvExpenseCountSubtitle.setText(String.format(Locale.US, "%d Expense%s Logged",
                expenses.size(), expenses.size() == 1 ? "" : "s"));

        // Update Pie Chart
        pieChartView.setData(totalsMap);

        // Update Category Legend Rows
        renderCategoryLegends(totalsMap, grandTotal);
    }

    private void renderCategoryLegends(Map<String, Double> totalsMap, double grandTotal) {
        containerCategoryLegends.removeAllViews();
        if (totalsMap.isEmpty() || grandTotal <= 0) {
            TextView emptyTv = new TextView(this);
            emptyTv.setText("No expense category data recorded yet.");
            emptyTv.setTextColor(Color.parseColor("#64748B"));
            emptyTv.setTextSize(13);
            containerCategoryLegends.addView(emptyTv);
            return;
        }

        for (Map.Entry<String, Double> entry : totalsMap.entrySet()) {
            String cat = entry.getKey();
            double amt = entry.getValue();
            double pct = (amt / grandTotal) * 100.0;

            View row = LayoutInflater.from(this).inflate(R.layout.item_expense, containerCategoryLegends, false);
            TextView tvIcon = row.findViewById(R.id.tv_expense_icon);
            TextView tvTitle = row.findViewById(R.id.tv_expense_title);
            TextView tvAmount = row.findViewById(R.id.tv_expense_amount);
            TextView tvCatBadge = row.findViewById(R.id.tv_expense_category_badge);
            TextView tvMethodBadge = row.findViewById(R.id.tv_expense_method_badge);
            TextView tvLocTime = row.findViewById(R.id.tv_expense_location_time);

            tvIcon.setText(ExpenseAdapter.getCategoryEmoji(cat));
            int color = ExpensePieChartView.getCategoryColor(cat);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(color);
            tvIcon.setBackground(bg);
            tvIcon.setTextColor(Color.WHITE);

            tvTitle.setText(cat);
            tvAmount.setText(String.format(Locale.US, "₹ %.2f", amt));

            tvCatBadge.setText(String.format(Locale.US, "%.1f%% of total", pct));
            tvMethodBadge.setVisibility(View.GONE);
            tvLocTime.setVisibility(View.GONE);

            containerCategoryLegends.addView(row);
        }
    }

    @Override
    public void onExpenseClick(ExpenseEntity expense) {
        if (expense == null) return;
        new android.app.AlertDialog.Builder(this)
                .setTitle("Expense Options")
                .setMessage(String.format(Locale.US, "%s\nAmount: ₹%.2f\nCategory: %s\nMethod: %s",
                        expense.description != null ? expense.description : "Trip Expense",
                        expense.amount, expense.category, expense.paymentMethod))
                .setPositiveButton("OK", null)
                .setNegativeButton("Delete", (dialog, which) -> {
                    expenseRepository.deleteExpense(tripId, expense.id, () ->
                            Toast.makeText(TripExpensesActivity.this, "Expense deleted", Toast.LENGTH_SHORT).show());
                })
                .show();
    }
}
