package com.trevora.app.ui.expense;

import android.app.AlertDialog;
import android.app.Dialog;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.bumptech.glide.Glide;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.trevora.app.R;
import com.trevora.app.data.local.entity.ExpenseEntity;
import com.trevora.app.data.parser.ParsedTransaction;
import com.trevora.app.data.parser.SmsTransactionParser;
import com.trevora.app.data.repository.ExpenseRepository;

public class AddExpenseDialogFragment extends DialogFragment {

    private static final String ARG_TRIP_ID = "arg_trip_id";

    private String tripId;
    private String selectedCategory = ExpenseEntity.CAT_FUEL;
    private String selectedPaymentMethod = ExpenseEntity.METHOD_CASH;
    private Uri selectedReceiptUri;

    private ChipGroup chipGroupCategory, chipGroupMethod;
    private TextInputEditText etAmount, etDescription;
    private ImageView ivReceiptPreview;

    private final ActivityResultLauncher<PickVisualMediaRequest> receiptPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    selectedReceiptUri = uri;
                    if (ivReceiptPreview != null) {
                        ivReceiptPreview.setVisibility(View.VISIBLE);
                        Glide.with(this).load(uri).into(ivReceiptPreview);
                    }
                }
            });

    public static AddExpenseDialogFragment newInstance(String tripId) {
        AddExpenseDialogFragment fragment = new AddExpenseDialogFragment();
        Bundle args = new Bundle();
        args.putString(ARG_TRIP_ID, tripId);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            tripId = getArguments().getString(ARG_TRIP_ID);
        }
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_add_expense_full, null);

        chipGroupCategory = view.findViewById(R.id.chip_group_expense_category);
        chipGroupMethod = view.findViewById(R.id.chip_group_payment_method);
        etAmount = view.findViewById(R.id.et_expense_amount);
        etDescription = view.findViewById(R.id.et_expense_description);
        ivReceiptPreview = view.findViewById(R.id.iv_receipt_preview);

        Button btnAttachReceipt = view.findViewById(R.id.btn_attach_receipt);
        Button btnParseDigital = view.findViewById(R.id.btn_parse_digital);

        btnAttachReceipt.setOnClickListener(v -> launchReceiptPicker());
        btnParseDigital.setOnClickListener(v -> promptParseSmsAlert());

        chipGroupCategory.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                int id = checkedIds.get(0);
                if (id == R.id.chip_cat_fuel) selectedCategory = ExpenseEntity.CAT_FUEL;
                else if (id == R.id.chip_cat_ev) selectedCategory = ExpenseEntity.CAT_EV_CHARGING;
                else if (id == R.id.chip_cat_food) selectedCategory = ExpenseEntity.CAT_FOOD;
                else if (id == R.id.chip_cat_hotel) selectedCategory = ExpenseEntity.CAT_HOTEL;
                else if (id == R.id.chip_cat_parking) selectedCategory = ExpenseEntity.CAT_PARKING;
                else if (id == R.id.chip_cat_tickets) selectedCategory = ExpenseEntity.CAT_TICKETS;
                else if (id == R.id.chip_cat_shopping) selectedCategory = ExpenseEntity.CAT_SHOPPING;
                else selectedCategory = ExpenseEntity.CAT_MISC;
            }
        });

        chipGroupMethod.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                int id = checkedIds.get(0);
                if (id == R.id.chip_method_cash) selectedPaymentMethod = ExpenseEntity.METHOD_CASH;
                else if (id == R.id.chip_method_upi) selectedPaymentMethod = ExpenseEntity.METHOD_UPI;
                else if (id == R.id.chip_method_card) selectedPaymentMethod = ExpenseEntity.METHOD_CREDIT_CARD;
                else if (id == R.id.chip_method_netbanking) selectedPaymentMethod = ExpenseEntity.METHOD_NET_BANKING;
            }
        });

        builder.setView(view);
        builder.setPositiveButton("Save Expense", (dialog, which) -> saveExpense());
        builder.setNegativeButton("Cancel", null);

        return builder.create();
    }

    private void launchReceiptPicker() {
        try {
            receiptPickerLauncher.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                    .build());
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Select image from gallery", Toast.LENGTH_SHORT).show();
        }
    }

    private String importedRawText = "{}";
    private boolean isImported = false;

    private void promptParseSmsAlert() {
        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Import Transaction");
        final EditText input = new EditText(requireContext());
        input.setHint("Paste bank transaction alert text (e.g. Rs 450 debited to HPCL...)");
        input.setPadding(32, 32, 32, 32);
        builder.setView(input);

        builder.setPositiveButton("Parse Transaction", (dialog, which) -> {
            String rawText = input.getText().toString().trim();
            SmsTransactionParser parser = new SmsTransactionParser();
            ParsedTransaction parsed = parser.parse(rawText);
            if (parsed == null) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Unrecognized Alert Format")
                        .setMessage("Could not extract debit transaction details. Please check the text or enter expense details manually.")
                        .setPositiveButton("OK", null)
                        .show();
                return;
            }

            ExpenseRepository.getInstance(requireContext()).isDuplicateExpense(
                    tripId, rawText, parsed.getAmount(), parsed.getMerchantName(), parsed.getPaymentMethod(),
                    isDuplicate -> {
                        if (!isAdded()) return;
                        if (isDuplicate) {
                            new AlertDialog.Builder(requireContext())
                                    .setTitle("Duplicate Transaction Detected")
                                    .setMessage("This transaction (₹" + parsed.getAmount() + " - " + parsed.getMerchantName() + ") has already been imported into this trip.")
                                    .setPositiveButton("OK", null)
                                    .show();
                        } else {
                            showConfirmationPreviewDialog(parsed, rawText);
                        }
                    });
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void showConfirmationPreviewDialog(ParsedTransaction parsed, String rawText) {
        String previewMsg = String.format(java.util.Locale.US,
                "Amount: ₹%.2f\nMerchant: %s\nCategory: %s\nPayment Method: %s\nTime: %s\n\nRaw Content:\n\"%s\"",
                parsed.getAmount(), parsed.getMerchantName(), parsed.getCategory(),
                parsed.getPaymentMethod(), ExpenseEntity.formatTimeString(parsed.getTimestampMs()), rawText);

        new AlertDialog.Builder(requireContext())
                .setTitle("Confirm Imported Expense")
                .setMessage(previewMsg)
                .setPositiveButton("Confirm & Save", (dialog, which) -> {
                    String receiptUrl = selectedReceiptUri != null ? selectedReceiptUri.toString() : "";
                    ExpenseRepository.getInstance(requireContext()).addExpense(
                            tripId, parsed.getAmount(), parsed.getCategory(), parsed.getMerchantName(),
                            parsed.getPaymentMethod(), 0.0, 0.0, receiptUrl, true, rawText,
                            new ExpenseRepository.ExpenseCallback() {
                                @Override
                                public void onSuccess(ExpenseEntity expense) {
                                    if (getContext() != null) {
                                        Toast.makeText(getContext(), "Imported expense saved successfully!", Toast.LENGTH_SHORT).show();
                                    }
                                    dismiss();
                                }

                                @Override
                                public void onError(Exception e) {
                                    if (getContext() != null) {
                                        Toast.makeText(getContext(), "Error saving expense: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                    }
                                }
                            });
                })
                .setNeutralButton("Populate Form Only", (dialog, which) -> {
                    etAmount.setText(String.valueOf(parsed.getAmount()));
                    etDescription.setText(parsed.getMerchantName());
                    selectedCategory = parsed.getCategory();
                    selectedPaymentMethod = parsed.getPaymentMethod();
                    isImported = true;
                    importedRawText = rawText;
                    Toast.makeText(requireContext(), "Form populated from parsed transaction", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void saveExpense() {
        if (etAmount == null || etAmount.getText() == null) return;
        String amtStr = etAmount.getText().toString().trim();
        String desc = etDescription != null && etDescription.getText() != null ? etDescription.getText().toString().trim() : "";

        if (amtStr.isEmpty()) {
            Toast.makeText(requireContext(), "Please enter expense amount", Toast.LENGTH_SHORT).show();
            return;
        }

        try {
            double amount = Double.parseDouble(amtStr);
            String receiptUrl = selectedReceiptUri != null ? selectedReceiptUri.toString() : "";

            ExpenseRepository.getInstance(requireContext()).addExpense(
                    tripId, amount, selectedCategory, desc, selectedPaymentMethod,
                    0.0, 0.0, receiptUrl, isImported, importedRawText, new ExpenseRepository.ExpenseCallback() {
                        @Override
                        public void onSuccess(ExpenseEntity expense) {
                            if (getContext() != null) {
                                Toast.makeText(getContext(), "Trip expense saved successfully!", Toast.LENGTH_SHORT).show();
                            }
                        }

                        @Override
                        public void onError(Exception e) {
                            if (getContext() != null) {
                                Toast.makeText(getContext(), "Failed to save expense: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
        } catch (Exception e) {
            Toast.makeText(requireContext(), "Invalid amount format", Toast.LENGTH_SHORT).show();
        }
    }
}
