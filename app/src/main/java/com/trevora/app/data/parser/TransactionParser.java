package com.trevora.app.data.parser;

import androidx.annotation.Nullable;

/**
 * Modular interface for parsing digital transaction payloads (e.g., bank SMS alerts, UPI intents, digital receipts).
 * Allows future extension for automatic transaction import without hardcoded security claims.
 */
public interface TransactionParser {

    /**
     * Determines whether this parser can extract transaction data from the raw input payload.
     */
    boolean canParse(String sourceData);

    /**
     * Parses the transaction payload and returns a structured ParsedTransaction model.
     */
    @Nullable
    ParsedTransaction parse(String sourceData);
}
