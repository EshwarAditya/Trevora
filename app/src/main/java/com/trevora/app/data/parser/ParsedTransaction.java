package com.trevora.app.data.parser;

/**
 * Data container representing a digitally parsed transaction item.
 */
public class ParsedTransaction {
    private final double amount;
    private final String merchantName;
    private final String category;
    private final String paymentMethod;
    private final long timestampMs;
    private final String rawData;

    public ParsedTransaction(double amount, String merchantName, String category,
                             String paymentMethod, long timestampMs, String rawData) {
        this.amount = amount;
        this.merchantName = merchantName != null ? merchantName : "";
        this.category = category != null ? category : "Miscellaneous";
        this.paymentMethod = paymentMethod != null ? paymentMethod : "Digital Payment";
        this.timestampMs = timestampMs > 0 ? timestampMs : System.currentTimeMillis();
        this.rawData = rawData != null ? rawData : "";
    }

    public double getAmount() {
        return amount;
    }

    public String getMerchantName() {
        return merchantName;
    }

    public String getCategory() {
        return category;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public long getTimestampMs() {
        return timestampMs;
    }

    public String getRawData() {
        return rawData;
    }
}
