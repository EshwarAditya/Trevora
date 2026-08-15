package com.trevora.app.data.parser;

import androidx.annotation.Nullable;

import com.trevora.app.data.local.entity.ExpenseEntity;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Modular SMS/Digital alert parser implementing TransactionParser interface.
 * Extracts debit amounts, merchant names, payment methods (UPI, Card), and category keywords.
 */
public class SmsTransactionParser implements TransactionParser {

    private static final Pattern AMOUNT_PATTERN = Pattern.compile("(?i)(?:Rs|INR|debited by|debited|paid|spent|₹)\\.?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)");
    private static final Pattern MERCHANT_PATTERN = Pattern.compile("(?i)(?:to|at|vpa|trf to|paid to|info:)\\s+([A-Za-z0-9\\s._-]{2,30})");

    @Override
    public boolean canParse(String sourceData) {
        if (sourceData == null || sourceData.trim().isEmpty()) return false;
        String lower = sourceData.toLowerCase(Locale.US);
        return (lower.contains("debited") || lower.contains("spent") || lower.contains("paid") || lower.contains("inr") || lower.contains("rs") || lower.contains("₹"));
    }

    @Nullable
    @Override
    public ParsedTransaction parse(String sourceData) {
        if (!canParse(sourceData)) return null;

        String trimmed = sourceData.trim();
        double amount = 0.0;
        Matcher amountMatcher = AMOUNT_PATTERN.matcher(trimmed);
        if (amountMatcher.find()) {
            try {
                String cleanStr = amountMatcher.group(1).replace(",", "");
                amount = Double.parseDouble(cleanStr);
            } catch (Exception ignored) {}
        }

        if (amount <= 0) return null;

        String merchant = "Digital Merchant";
        Matcher merchantMatcher = MERCHANT_PATTERN.matcher(trimmed);
        if (merchantMatcher.find()) {
            merchant = merchantMatcher.group(1).trim();
            if (merchant.length() > 30) merchant = merchant.substring(0, 30);
        }

        String lower = trimmed.toLowerCase(Locale.US);
        String category = ExpenseEntity.CAT_MISC;
        if (lower.contains("fuel") || lower.contains("petrol") || lower.contains("diesel") || lower.contains("hpcl") || lower.contains("bpcl") || lower.contains("iocl") || lower.contains("shell")) {
            category = ExpenseEntity.CAT_FUEL;
        } else if (lower.contains("ev") || lower.contains("charge") || lower.contains("charging") || lower.contains("tatapower") || lower.contains("zeon")) {
            category = ExpenseEntity.CAT_EV_CHARGING;
        } else if (lower.contains("food") || lower.contains("swiggy") || lower.contains("zomato") || lower.contains("restaurant") || lower.contains("cafe") || lower.contains("dine") || lower.contains("eats")) {
            category = ExpenseEntity.CAT_FOOD;
        } else if (lower.contains("hotel") || lower.contains("stay") || lower.contains("resort") || lower.contains("oyo") || lower.contains("airbnb")) {
            category = ExpenseEntity.CAT_HOTEL;
        } else if (lower.contains("parking") || lower.contains("toll") || lower.contains("fastag") || lower.contains("nhai")) {
            category = ExpenseEntity.CAT_PARKING;
        } else if (lower.contains("ticket") || lower.contains("irctc") || lower.contains("bookmyshow") || lower.contains("redbus") || lower.contains("entry")) {
            category = ExpenseEntity.CAT_TICKETS;
        } else if (lower.contains("mall") || lower.contains("mart") || lower.contains("store") || lower.contains("amazon") || lower.contains("flipkart")) {
            category = ExpenseEntity.CAT_SHOPPING;
        }

        String paymentMethod = ExpenseEntity.METHOD_DIGITAL;
        if (lower.contains("upi") || lower.contains("vpa") || lower.contains("gpay") || lower.contains("phonepe") || lower.contains("paytm")) {
            paymentMethod = ExpenseEntity.METHOD_UPI;
        } else if (lower.contains("credit card") || lower.contains("cc")) {
            paymentMethod = ExpenseEntity.METHOD_CREDIT_CARD;
        } else if (lower.contains("debit card") || lower.contains("dc")) {
            paymentMethod = ExpenseEntity.METHOD_DEBIT_CARD;
        } else if (lower.contains("netbanking") || lower.contains("net banking") || lower.contains("neft") || lower.contains("imps")) {
            paymentMethod = ExpenseEntity.METHOD_NET_BANKING;
        }

        return new ParsedTransaction(amount, merchant, category, paymentMethod, System.currentTimeMillis(), trimmed);
    }
}
