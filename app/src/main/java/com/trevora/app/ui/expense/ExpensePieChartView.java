package com.trevora.app.ui.expense;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import com.trevora.app.data.local.entity.ExpenseEntity;

import java.util.HashMap;
import java.util.Map;

/**
 * Custom Canvas View rendering an animated Pie/Donut Chart for Trip Category Expenses.
 */
public class ExpensePieChartView extends View {

    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint holePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ovalRect = new RectF();

    private final Map<String, Double> categoryTotals = new HashMap<>();
    private double grandTotal = 0.0;

    // Palette for Categories
    private static final Map<String, Integer> CATEGORY_COLORS = new HashMap<>();

    static {
        CATEGORY_COLORS.put(ExpenseEntity.CAT_FUEL, 0xFFEF4444);        // Red
        CATEGORY_COLORS.put(ExpenseEntity.CAT_EV_CHARGING, 0xFF10B981);  // Emerald
        CATEGORY_COLORS.put(ExpenseEntity.CAT_FOOD, 0xFFF59E0B);         // Amber
        CATEGORY_COLORS.put(ExpenseEntity.CAT_HOTEL, 0xFF3B82F6);        // Blue
        CATEGORY_COLORS.put(ExpenseEntity.CAT_PARKING, 0xFF8B5CF6);      // Purple
        CATEGORY_COLORS.put(ExpenseEntity.CAT_TICKETS, 0xFFEC4899);      // Pink
        CATEGORY_COLORS.put(ExpenseEntity.CAT_SHOPPING, 0xFF14B8A6);     // Teal
        CATEGORY_COLORS.put(ExpenseEntity.CAT_MISC, 0xFF64748B);         // Slate
    }

    public ExpensePieChartView(Context context) {
        super(context);
        init();
    }

    public ExpensePieChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ExpensePieChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        arcPaint.setStyle(Paint.Style.FILL);
        holePaint.setStyle(Paint.Style.FILL);
        holePaint.setColor(Color.WHITE);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setColor(0xFF0F172A);
        textPaint.setTextSize(36f);
        textPaint.setFakeBoldText(true);
    }

    public void setData(Map<String, Double> totals) {
        this.categoryTotals.clear();
        this.grandTotal = 0.0;

        if (totals != null) {
            this.categoryTotals.putAll(totals);
            for (Double v : totals.values()) {
                if (v != null && v > 0) {
                    this.grandTotal += v;
                }
            }
        }
        invalidate();
    }

    public static int getCategoryColor(String category) {
        Integer color = CATEGORY_COLORS.get(category);
        return color != null ? color : 0xFF64748B;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) return;

        float size = Math.min(width, height) * 0.85f;
        float left = (width - size) / 2f;
        float top = (height - size) / 2f;
        ovalRect.set(left, top, left + size, top + size);

        if (grandTotal <= 0 || categoryTotals.isEmpty()) {
            // Draw empty placeholder circle
            arcPaint.setColor(0xFFE2E8F0);
            canvas.drawArc(ovalRect, 0, 360, true, arcPaint);
        } else {
            float startAngle = -90f;
            for (Map.Entry<String, Double> entry : categoryTotals.entrySet()) {
                double val = entry.getValue();
                if (val <= 0) continue;

                float sweepAngle = (float) ((val / grandTotal) * 360f);
                arcPaint.setColor(getCategoryColor(entry.getKey()));
                canvas.drawArc(ovalRect, startAngle, sweepAngle, true, arcPaint);
                startAngle += sweepAngle;
            }
        }

        // Draw Center Donut Hole
        float donutRadius = size * 0.35f;
        float centerX = width / 2f;
        float centerY = height / 2f;
        canvas.drawCircle(centerX, centerY, donutRadius, holePaint);

        // Center Text
        String centerText = grandTotal > 0 ? String.format(java.util.Locale.US, "₹%.0f", grandTotal) : "₹0";
        textPaint.setTextSize(size * 0.12f);
        canvas.drawText(centerText, centerX, centerY + (textPaint.getTextSize() / 3f), textPaint);
    }
}
