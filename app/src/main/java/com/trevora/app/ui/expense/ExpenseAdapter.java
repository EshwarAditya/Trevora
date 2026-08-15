package com.trevora.app.ui.expense;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.trevora.app.R;
import com.trevora.app.data.local.entity.ExpenseEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView Adapter for rendering Expense items with category icons,
 * payment method badges, location strings, and formatted amounts.
 */
public class ExpenseAdapter extends RecyclerView.Adapter<ExpenseAdapter.ExpenseViewHolder> {

    public interface OnExpenseClickListener {
        void onExpenseClick(ExpenseEntity expense);
    }

    private final Context context;
    private final List<ExpenseEntity> expenses = new ArrayList<>();
    private final OnExpenseClickListener listener;

    public ExpenseAdapter(Context context, OnExpenseClickListener listener) {
        this.context = context;
        this.listener = listener;
    }

    public void setExpenses(List<ExpenseEntity> newExpenses) {
        this.expenses.clear();
        if (newExpenses != null) {
            this.expenses.addAll(newExpenses);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ExpenseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_expense, parent, false);
        return new ExpenseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ExpenseViewHolder holder, int position) {
        ExpenseEntity expense = expenses.get(position);

        holder.tvTitle.setText(expense.description != null && !expense.description.isEmpty()
                ? expense.description
                : expense.category + " Expense");

        String curr = expense.currency != null ? expense.currency : "₹";
        if ("INR".equalsIgnoreCase(curr)) curr = "₹";
        holder.tvAmount.setText(String.format(Locale.US, "%s %.2f", curr, expense.amount));

        holder.tvCategoryBadge.setText(expense.category != null ? expense.category : ExpenseEntity.CAT_MISC);
        String methodStr = expense.paymentMethod != null ? expense.paymentMethod : ExpenseEntity.METHOD_CASH;
        if (expense.isAutoImported) {
            methodStr += " • Auto Imported";
        }
        holder.tvMethodBadge.setText(methodStr);

        // Icon & Circle background color mapping
        String category = expense.category != null ? expense.category : "";
        holder.tvIcon.setText(getCategoryEmoji(category));
        int catColor = ExpensePieChartView.getCategoryColor(category);

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        bg.setColor(catColor);
        holder.tvIcon.setBackground(bg);
        holder.tvIcon.setTextColor(Color.WHITE);

        // Location & Time footer
        String locStr = expense.address != null && !expense.address.isEmpty()
                ? expense.address
                : String.format(Locale.US, "%.4f, %.4f", expense.latitude, expense.longitude);
        String timeStr = expense.timeString != null ? expense.timeString : ExpenseEntity.formatTimeString(expense.timestampMs);
        holder.tvLocationTime.setText(String.format("📍 %s • %s", locStr, timeStr));

        // Receipt indicator
        if (expense.receiptPhotoUrl != null && !expense.receiptPhotoUrl.isEmpty()) {
            holder.tvReceiptIndicator.setVisibility(View.VISIBLE);
        } else {
            holder.tvReceiptIndicator.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onExpenseClick(expense);
        });
    }

    @Override
    public int getItemCount() {
        return expenses.size();
    }

    public static String getCategoryEmoji(String category) {
        if (category == null) return "💳";
        switch (category) {
            case ExpenseEntity.CAT_FUEL: return "⛽";
            case ExpenseEntity.CAT_EV_CHARGING: return "⚡";
            case ExpenseEntity.CAT_FOOD: return "🍔";
            case ExpenseEntity.CAT_HOTEL: return "🏨";
            case ExpenseEntity.CAT_PARKING: return "🅿️";
            case ExpenseEntity.CAT_TICKETS: return "🎟️";
            case ExpenseEntity.CAT_SHOPPING: return "🛍️";
            case ExpenseEntity.CAT_MISC:
            default: return "💰";
        }
    }

    static class ExpenseViewHolder extends RecyclerView.ViewHolder {
        TextView tvIcon, tvTitle, tvAmount, tvCategoryBadge, tvMethodBadge, tvReceiptIndicator, tvLocationTime;

        ExpenseViewHolder(@NonNull View itemView) {
            super(itemView);
            tvIcon = itemView.findViewById(R.id.tv_expense_icon);
            tvTitle = itemView.findViewById(R.id.tv_expense_title);
            tvAmount = itemView.findViewById(R.id.tv_expense_amount);
            tvCategoryBadge = itemView.findViewById(R.id.tv_expense_category_badge);
            tvMethodBadge = itemView.findViewById(R.id.tv_expense_method_badge);
            tvReceiptIndicator = itemView.findViewById(R.id.tv_receipt_indicator);
            tvLocationTime = itemView.findViewById(R.id.tv_expense_location_time);
        }
    }
}
