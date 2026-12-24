package com.zunari.pocketledger.activities;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.zunari.pocketledger.R;
import com.zunari.pocketledger.customviews.SegmentedControl;
import com.zunari.pocketledger.models.Loan;
import com.zunari.pocketledger.repositories.LoanRepository;
import com.zunari.pocketledger.utils.AppExecutors;
import com.zunari.pocketledger.utils.Constants;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.Money;
import com.zunari.pocketledger.utils.LocalAccount;
import com.zunari.pocketledger.utils.SubmissionGuard;

import java.time.LocalDate;

public class EditLoanActivity extends AppCompatActivity {

    public static final String EXTRA_LOAN_ID = "loan_id";

    private SegmentedControl directionControl;
    private TextInputEditText personInput;
    private TextInputEditText principalInput;
    private TextInputEditText notesInput;
    private TextView dateValue;
    private TextView errorText;
    private View saveButton;
    private View savingIndicator;
    private View backButton;
    private View dateRow;

    private String loanId;
    private Loan existing;
    private String direction = Constants.LOAN_BORROWED;
    private LocalDate date = DateUtils.today();
    private final SubmissionGuard saveGuard = new SubmissionGuard();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_loan);
        loanId = getIntent().getStringExtra(EXTRA_LOAN_ID);
        directionControl = findViewById(R.id.directionControl);
        personInput = findViewById(R.id.personInput);
        principalInput = findViewById(R.id.principalInput);
        notesInput = findViewById(R.id.notesInput);
        dateValue = findViewById(R.id.dateValue);
        errorText = findViewById(R.id.editError);
        saveButton = findViewById(R.id.saveButton);
        savingIndicator = findViewById(R.id.savingIndicator);
        backButton = findViewById(R.id.backButton);
        dateRow = findViewById(R.id.dateRow);

        directionControl.setItems(new String[]{"Borrowed", "Lent"},
                new String[]{Constants.LOAN_BORROWED, Constants.LOAN_LENT});
        directionControl.setSelectedValue(direction);
        directionControl.setOnSelectionChanged((index, value) -> direction = value);
        updateDate();
        backButton.setOnClickListener(v -> {
            if (!saveGuard.isInFlight()) {
                finish();
            }
        });
        dateRow.setOnClickListener(v -> {
            if (!saveGuard.isInFlight()) {
                pickDate();
            }
        });
        saveButton.setOnClickListener(v -> save());
        load();
    }

    private void load() {
        String userId = LocalAccount.userId(this);
        if (loanId == null) {
            ((TextView) findViewById(R.id.screenTitle)).setText(R.string.add_loan);
            return;
        }
        ((TextView) findViewById(R.id.screenTitle)).setText(R.string.edit_loan);
        AppExecutors.io().execute(() -> {
            Loan loan = new LoanRepository(this).findLoan(userId, loanId);
            AppExecutors.main(() -> {
                if (isFinishing()) {
                    return;
                }
                if (loan == null) {
                    finish();
                    return;
                }
                existing = loan;
                direction = loan.direction;
                directionControl.setSelectedValue(direction);
                personInput.setText(loan.personName);
                principalInput.setText(Money.decimal(loan.principalMinor));
                notesInput.setText(loan.description);
                date = LocalDate.parse(loan.loanDate);
                updateDate();
            });
        });
    }

    private void updateDate() {
        dateValue.setText(DateUtils.dateForDisplay(date));
    }

    private void pickDate() {
        new DatePickerDialog(this, (view, year, month, dayOfMonth) -> {
            date = LocalDate.of(year, month + 1, dayOfMonth);
            updateDate();
        }, date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth()).show();
    }

    private void save() {
        if (saveGuard.isInFlight()) {
            return;
        }
        hideError();
        String userId = LocalAccount.userId(this);
        String person = personInput.getText() == null
                ? "" : personInput.getText().toString().trim();
        if (person.isEmpty()) {
            showError(getString(R.string.error_person));
            return;
        }
        String principalText = principalInput.getText() == null
                ? "" : principalInput.getText().toString();
        if (!Money.isValidPositive(principalText)) {
            showError(getString(R.string.error_amount));
            return;
        }
        long principalMinor = Money.parseMinor(principalText);
        if (existing != null && principalMinor < existing.repaidMinor) {
            showError(getString(R.string.error_principal_repaid));
            return;
        }
        String notes = notesInput.getText() == null
                ? null : notesInput.getText().toString().trim();
        if (notes != null && notes.isEmpty()) {
            notes = null;
        }
        Loan loan = existing == null ? new Loan() : existing;
        loan.userId = userId;
        loan.direction = direction;
        loan.personName = person;
        loan.principalMinor = principalMinor;
        loan.loanDate = date.toString();
        loan.description = notes;
        if (!saveGuard.begin()) {
            return;
        }
        setSaving(true);
        AppExecutors.io().execute(() -> {
            boolean saved = true;
            try {
                new LoanRepository(this).saveLoan(loan);
            } catch (Exception e) {
                saved = false;
            }
            final boolean success = saved;
            AppExecutors.main(() -> {
                saveGuard.end();
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSaving(false);
                if (success) {
                    finish();
                } else {
                    showError(getString(R.string.error_save_failed));
                }
            });
        });
    }

    private void setSaving(boolean saving) {
        savingIndicator.setVisibility(saving ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(!saving);
        backButton.setEnabled(!saving);
        personInput.setEnabled(!saving);
        principalInput.setEnabled(!saving);
        notesInput.setEnabled(!saving);
        directionControl.setControlEnabled(!saving);
        dateRow.setEnabled(!saving);
        dateRow.setClickable(!saving);
        dateRow.setAlpha(saving ? 0.5f : 1f);
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        errorText.setVisibility(View.GONE);
    }
}
