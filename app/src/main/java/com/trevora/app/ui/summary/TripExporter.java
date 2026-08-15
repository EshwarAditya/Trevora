package com.trevora.app.ui.summary;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.view.View;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.trevora.app.data.local.entity.ExpenseEntity;
import com.trevora.app.data.local.entity.TimelineEntity;
import com.trevora.app.data.local.entity.TripEntity;
import com.trevora.app.data.local.entity.VehicleEntity;

import java.io.File;
import java.io.FileOutputStream;
import java.util.List;
import java.util.Locale;

/**
 * Utility class providing multi-format trip summary export and sharing:
 * - Image PNG (via View bitmap canvas render)
 * - PDF Document (via android.graphics.pdf.PdfDocument)
 * - Formatted Text Summary (via Markdown / plain-text report)
 * - Android Share Sheet chooser
 */
public class TripExporter {

    private static final String AUTHORITY_SUFFIX = ".fileprovider";

    public static void shareAsImage(Activity activity, View viewToShare, String tripTitle) {
        if (activity == null || viewToShare == null) return;

        try {
            Bitmap bitmap = createBitmapFromView(viewToShare);
            if (bitmap == null) {
                Toast.makeText(activity, "Failed to capture image snapshot", Toast.LENGTH_SHORT).show();
                return;
            }

            File cacheDir = new File(activity.getExternalCacheDir(), "images");
            if (!cacheDir.exists()) cacheDir.mkdirs();

            String filename = "Trip_Summary_" + System.currentTimeMillis() + ".png";
            File imageFile = new File(cacheDir, filename);

            FileOutputStream fos = new FileOutputStream(imageFile);
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos);
            fos.flush();
            fos.close();

            String authority = activity.getPackageName() + AUTHORITY_SUFFIX;
            Uri contentUri = FileProvider.getUriForFile(activity, authority, imageFile);

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("image/png");
            shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Trevora Trip Summary: " + (tripTitle != null ? tripTitle : "My Trip"));
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            activity.startActivity(Intent.createChooser(shareIntent, "Share Trip Summary Image"));

        } catch (Exception e) {
            Toast.makeText(activity, "Error generating summary image", Toast.LENGTH_SHORT).show();
        }
    }

    public static void shareAsPdf(Activity activity, TripEntity trip, List<TimelineEntity> timeline,
                                  List<ExpenseEntity> expenses, VehicleEntity vehicle) {
        if (activity == null || trip == null) return;

        try {
            PdfDocument pdfDocument = new PdfDocument();
            PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(595, 842, 1).create(); // A4 size
            PdfDocument.Page page = pdfDocument.startPage(pageInfo);

            Canvas canvas = page.getCanvas();
            Paint paint = new Paint();

            // Background
            paint.setColor(Color.WHITE);
            canvas.drawRect(0, 0, 595, 842, paint);

            // Header Banner
            paint.setColor(Color.parseColor("#0F172A")); // Slate 900
            canvas.drawRect(0, 0, 595, 120, paint);

            paint.setColor(Color.WHITE);
            paint.setTextSize(22f);
            paint.setFakeBoldText(true);
            canvas.drawText("TREVORA • TRIP SUMMARY REPORT", 30, 45, paint);

            paint.setTextSize(16f);
            paint.setColor(Color.parseColor("#10B981")); // Emerald
            String titleStr = trip.title != null ? trip.title : "Recorded Trip";
            canvas.drawText(titleStr, 30, 75, paint);

            paint.setTextSize(11f);
            paint.setColor(Color.parseColor("#CBD5E1"));
            String dateStr = trip.dateString != null ? trip.dateString : "";
            canvas.drawText("Date: " + dateStr + "   |   Vehicle: " + (vehicle != null ? vehicle.name : "Personal Car"), 30, 95, paint);

            // Metrics Section
            int y = 150;
            paint.setColor(Color.parseColor("#1E293B"));
            paint.setTextSize(14f);
            paint.setFakeBoldText(true);
            canvas.drawText("TRIP METRICS & PERFORMANCE", 30, y, paint);

            y += 25;
            paint.setTextSize(12f);
            paint.setFakeBoldText(false);
            paint.setColor(Color.BLACK);

            canvas.drawText(String.format(Locale.US, "• Total Distance: %.2f km", trip.distanceKm), 40, y, paint);
            y += 20;
            canvas.drawText(String.format(Locale.US, "• Total Duration: %s", formatDuration(trip.durationMs)), 40, y, paint);
            y += 20;
            canvas.drawText(String.format(Locale.US, "• Average Speed: %.1f km/h", trip.avgSpeed), 40, y, paint);
            y += 20;
            canvas.drawText(String.format(Locale.US, "• Maximum Speed: %.1f km/h", trip.maxSpeed), 40, y, paint);
            y += 20;
            canvas.drawText(String.format(Locale.US, "• Trip Rating: %.1f / 5.0 ⭐", trip.rating), 40, y, paint);

            // Expenses Section
            y += 35;
            paint.setColor(Color.parseColor("#1E293B"));
            paint.setTextSize(14f);
            paint.setFakeBoldText(true);
            canvas.drawText("FINANCIAL SUMMARY", 30, y, paint);

            y += 25;
            paint.setTextSize(12f);
            paint.setFakeBoldText(false);
            paint.setColor(Color.BLACK);

            double totalExp = 0;
            if (expenses != null) {
                for (ExpenseEntity e : expenses) totalExp += e.amount;
            }
            canvas.drawText(String.format(Locale.US, "• Total Trip Expense: ₹%.2f", totalExp), 40, y, paint);

            // Timeline Section
            y += 35;
            paint.setColor(Color.parseColor("#1E293B"));
            paint.setTextSize(14f);
            paint.setFakeBoldText(true);
            canvas.drawText("KEY TRIP TIMELINE HIGHLIGHTS", 30, y, paint);

            y += 20;
            paint.setTextSize(11f);
            paint.setFakeBoldText(false);

            if (timeline != null && !timeline.isEmpty()) {
                int count = 0;
                for (TimelineEntity t : timeline) {
                    if (count >= 10) break;
                    y += 18;
                    String line = String.format(Locale.US, "[%s] %s - %s",
                            t.timeString != null ? t.timeString : "",
                            t.title != null ? t.title : "",
                            t.description != null ? t.description : "");
                    if (line.length() > 70) line = line.substring(0, 67) + "...";
                    canvas.drawText(line, 40, y, paint);
                    count++;
                }
            } else {
                y += 18;
                canvas.drawText("No specific timeline events recorded.", 40, y, paint);
            }

            // Footer
            paint.setColor(Color.parseColor("#94A3B8"));
            paint.setTextSize(10f);
            canvas.drawText("Generated by Trevora Android App • " + System.currentTimeMillis(), 30, 810, paint);

            pdfDocument.finishPage(page);

            File cacheDir = new File(activity.getExternalCacheDir(), "documents");
            if (!cacheDir.exists()) cacheDir.mkdirs();

            String filename = "Trip_Report_" + System.currentTimeMillis() + ".pdf";
            File pdfFile = new File(cacheDir, filename);

            FileOutputStream fos = new FileOutputStream(pdfFile);
            pdfDocument.writeTo(fos);
            pdfDocument.close();
            fos.flush();
            fos.close();

            String authority = activity.getPackageName() + AUTHORITY_SUFFIX;
            Uri contentUri = FileProvider.getUriForFile(activity, authority, pdfFile);

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("application/pdf");
            shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Trevora Trip Report PDF: " + (trip.title != null ? trip.title : "Trip"));
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

            activity.startActivity(Intent.createChooser(shareIntent, "Share Trip PDF Report"));

        } catch (Exception e) {
            Toast.makeText(activity, "Error generating PDF report", Toast.LENGTH_SHORT).show();
        }
    }

    public static void shareAsText(Activity activity, TripEntity trip, List<TimelineEntity> timeline,
                                   List<ExpenseEntity> expenses, VehicleEntity vehicle) {
        if (activity == null || trip == null) return;

        StringBuilder sb = new StringBuilder();
        sb.append("🚗 *TREVORA TRIP SUMMARY*\n");
        sb.append("📍 *Trip:* ").append(trip.title != null ? trip.title : "Recorded Trip").append("\n");
        sb.append("📅 *Date:* ").append(trip.dateString != null ? trip.dateString : "").append("\n\n");

        sb.append("📊 *METRICS*\n");
        sb.append(String.format(Locale.US, "• Distance: %.2f km\n", trip.distanceKm));
        sb.append(String.format(Locale.US, "• Duration: %s\n", formatDuration(trip.durationMs)));
        sb.append(String.format(Locale.US, "• Avg Speed: %.1f km/h\n", trip.avgSpeed));
        sb.append(String.format(Locale.US, "• Max Speed: %.1f km/h\n", trip.maxSpeed));
        sb.append(String.format(Locale.US, "• Rating: %.1f / 5.0 ⭐\n\n", trip.rating));

        if (vehicle != null) {
            sb.append("🚘 *VEHICLE:* ").append(vehicle.name).append(" (").append(vehicle.fuelType).append(")\n\n");
        }

        double totalExp = 0;
        if (expenses != null) {
            for (ExpenseEntity e : expenses) totalExp += e.amount;
        }
        sb.append(String.format(Locale.US, "💰 *TOTAL EXPENSES:* ₹%.2f\n\n", totalExp));

        if (timeline != null && !timeline.isEmpty()) {
            sb.append("⏱️ *TIMELINE HIGHLIGHTS*\n");
            for (int i = 0; i < Math.min(6, timeline.size()); i++) {
                TimelineEntity t = timeline.get(i);
                sb.append("• [").append(t.timeString != null ? t.timeString : "").append("] ")
                  .append(t.title != null ? t.title : "").append("\n");
            }
        }

        sb.append("\nShared via Trevora App 🗺️");

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, "Trip Summary: " + (trip.title != null ? trip.title : "My Trip"));
        shareIntent.putExtra(Intent.EXTRA_TEXT, sb.toString());

        activity.startActivity(Intent.createChooser(shareIntent, "Share Trip Summary Text"));
    }

    private static String formatDuration(long durationMs) {
        long mins = Math.max(1, durationMs / 60000L);
        long hrs = mins / 60;
        long rMins = mins % 60;
        return hrs > 0 ? String.format(Locale.US, "%dh %dm", hrs, rMins) : String.format(Locale.US, "%dm", rMins);
    }

    private static Bitmap createBitmapFromView(View view) {
        if (view.getWidth() == 0 || view.getHeight() == 0) {
            view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
            view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
        }
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        view.draw(canvas);
        return bitmap;
    }
}
