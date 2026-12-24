package com.zunari.pocketledger.activities;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.zunari.pocketledger.R;
import com.zunari.pocketledger.adapters.RepaymentAdapter;
import com.zunari.pocketledger.models.Loan;
import com.zunari.pocketledger.models.LoanRepayment;
import com.zunari.pocketledger.repositories.LoanRepository;
import com.zunari.pocketledger.utils.AppExecutors;
import com.zunari.pocketledger.utils.Constants;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.LoadingStateHelper;
import com.zunari.pocketledger.utils.Money;
import com.zunari.pocketledger.utils.LocalAccount;
import com.zunari.pocketledger.utils.SubmissionGuard;
import com.zunari.pocketledger.utils.UiUtils;

import java.time.LocalDate;
import java.util.List;

public class LoanDetailActivity extends AppCompatActivity {

    public static final String EXTRA_LOAN_ID = "loan_id";

    private String loanId;
    private Loan loan;
    private LoanRepository repository;
    private RepaymentAdapter adapter;
    private View repaymentsEmpty;
    private LoadingStateHelper loadingHelper;
    private final SubmissionGuard repaymentGuard = new SubmissionGuard();
    private final SubmissionGuard deleteGuard = new SubmissionGuard();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_loan_detail);
        loanId = getIntent().getStringExtra(EXTRA_LOAN_ID);
        if (loanId == null) {
            finish();
            return;
        }
        repository = new LoanRepository(this);
        repaymentsEmpty = findViewById(R.id.repaymentsEmpty);
        loadingHelper = new LoadingStateHelper(
                findViewById(R.id.loanDetailContent),
                findViewById(R.id.loanDetailLoading));
        adapter = new RepaymentAdapter(this::confirmDeleteRepayment);
        androidx.recyclerview.widget.RecyclerView list = findViewById(R.id.repaymentsContainer);
        list.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        list.setAdapter(adapter);
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.editButton).setOnClickListener(v -> {
            Intent intent = new Intent(this, EditLoanActivity.class);
            intent.putExtra(EditLoanActivity.EXTRA_LOAN_ID, loanId);
            startActivity(intent);
        });
        findViewById(R.id.deleteButton).setOnClickListener(v -> confirmDeleteLoan());
        findViewById(R.id.addRepaymentButton).setOnClickListener(v -> addRepayment());
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        String userId = LocalAccount.userId(this);
        AppExecutors.io().execute(() -> {
            Loan loaded = repository.findLoan(userId, loanId);
            List<LoanRepayment> repayments = repository.repayments(userId, loanId);
            AppExecutors.main(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (loaded == null) {
                    finish();
                    return;
                }
                loan = loaded;
                bind(loaded, repayments);
                loadingHelper.hideLoading();
            });
        });
    }

    private void bind(Loan loan, List<LoanRepayment> repayments) {
        TextView remaining = findViewById(R.id.loanRemaining);
        TextView direction = findViewById(R.id.loanDirection);
        TextView person = findViewById(R.id.loanPerson);
        TextView principal = findViewById(R.id.loanPrincipal);
        TextView repaid = findViewById(R.id.loanRepaid);
        TextView date = findViewById(R.id.loanDate);
        TextView notes = findViewById(R.id.loanDescription);

        remaining.setText(Money.format(Math.max(0, loan.remainingMinor)));
        direction.setText(loan.isBorrowed() ? R.string.direction_borrowed : R.string.direction_lent);
        person.setText(loan.personName);
        principal.setText(Money.format(loan.principalMinor));
        repaid.setText(Money.format(loan.repaidMinor));
        date.setText(DateUtils.dateForDisplay(LocalDate.parse(loan.loanDate)));
        notes.setText(loan.description == null || loan.description.trim().isEmpty()
                ? "—" : loan.description);
        adapter.setItems(repayments);
        repaymentsEmpty.setVisibility(repayments.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void addRepayment() {
        if (loan == null) {
            return;
        }
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_repayment, null, false);
        TextInputEditText amountInput = view.findViewById(R.id.repaymentAmountInput);
        TextInputEditText notesInput = view.findViewById(R.id.repaymentNotesInput);
        TextView dateValue = view.findViewById(R.id.repaymentDateValue);
        View dateRow = view.findViewById(R.id.repaymentDateRow);
        View savingIndicator = view.findViewById(R.id.repaymentSavingIndicator);
        View modalClose = view.findViewById(R.id.repaymentModalClose);
        final LocalDate[] date = {DateUtils.today()};
        dateValue.setText(DateUtils.dateForDisplay(date[0]));
        dateRow.setOnClickListener(v -> {
            if (!repaymentGuard.isInFlight()) {
                new DatePickerDialog(this, (picker, year, month, dayOfMonth) -> {
                    date[0] = LocalDate.of(year, month + 1, dayOfMonth);
                    dateValue.setText(DateUtils.dateForDisplay(date[0]));
                }, date[0].getYear(), date[0].getMonthValue() - 1,
                        date[0].getDayOfMonth()).show();
            }
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.record_repayment)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, null)
                .create();
        if (modalClose != null) {
            modalClose.setOnClickListener(v -> {
                if (!repaymentGuard.isInFlight()) {
                    dialog.dismiss();
                }
            });
        }
        dialog.setOnShowListener(d -> {
            Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            Button negative = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            positive.setOnClickListener(v -> {
                if (repaymentGuard.isInFlight()) {
                    return;
                }
                amountInput.setError(null);
                String text = amountInput.getText() == null
                        ? "" : amountInput.getText().toString();
                if (!Money.isValidPositive(text)) {
                    amountInput.setError(getString(R.string.error_amount));
                    return;
                }
                long amountMinor = Money.parseMinor(text);
                long remainingMinor = Math.max(0, loan.principalMinor - loan.repaidMinor);
                if (amountMinor > remainingMinor) {
                    amountInput.setError(getString(R.string.error_repayment_too_large));
                    return;
                }
                String notes = notesInput.getText() == null
                        ? null : notesInput.getText().toString().trim();
                if (notes != null && notes.isEmpty()) {
                    notes = null;
                }
                String userId = LocalAccount.userId(this);
                String finalNotes = notes;
                if (!repaymentGuard.begin()) {
                    return;
                }
                positive.setEnabled(false);
                if (negative != null) {
                    negative.setEnabled(false);
                }
                if (modalClose != null) {
                    modalClose.setEnabled(false);
                }
                amountInput.setEnabled(false);
                notesInput.setEnabled(false);
                dateRow.setEnabled(false);
                dateRow.setClickable(false);
                dateRow.setAlpha(0.5f);
                savingIndicator.setVisibility(View.VISIBLE);
                dialog.setCancelable(false);
                dialog.setCanceledOnTouchOutside(false);
                AppExecutors.io().execute(() -> {
                    boolean failed = false;
                    String failureMessage = null;
                    try {
                        repository.addRepayment(userId, loanId, amountMinor,
                                date[0].toString(), finalNotes);
                    } catch (IllegalArgumentException e) {
                        failed = true;
                        failureMessage = e.getMessage();
                    } catch (Exception e) {
                        failed = true;
                    }
                    final boolean hadError = failed;
                    final String message = failureMessage;
                    AppExecutors.main(() -> {
                        repaymentGuard.end();
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        positive.setEnabled(true);
                        if (negative != null) {
                            negative.setEnabled(true);
                        }
                        if (modalClose != null) {
                            modalClose.setEnabled(true);
                        }
                        amountInput.setEnabled(true);
                        notesInput.setEnabled(true);
                        dateRow.setEnabled(true);
                        dateRow.setClickable(true);
                        dateRow.setAlpha(1f);
                        savingIndicator.setVisibility(View.GONE);
                        dialog.setCancelable(true);
                        dialog.setCanceledOnTouchOutside(true);
                        if (!hadError) {
                            dialog.dismiss();
                            load();
                        } else {
                            amountInput.setError(message != null && !message.trim().isEmpty()
                                    ? message : getString(R.string.error_save_failed));
                        }
                    });
                });
            });
        });
        dialog.show();
    }

    private void confirmDeleteRepayment(LoanRepayment repayment) {
        if (deleteGuard.isInFlight()) {
            return;
        }
        String userId = LocalAccount.userId(this);
        UiUtils.confirm(this, getString(R.string.delete_repayment),
                getString(R.string.delete_repayment_confirm), getString(R.string.yes_delete),
                () -> {
                    if (!deleteGuard.begin()) {
                        return;
                    }
                    loadingHelper.showLoading();
                    AppExecutors.io().execute(() -> {
                        boolean success = true;
                        try {
                            repository.deleteRepayment(userId, repayment.id);
                        } catch (Exception e) {
                            success = false;
                        }
                        final boolean deleted = success;
                        AppExecutors.main(() -> {
                            deleteGuard.end();
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            if (deleted) {
                                load();
                            } else {
                                loadingHelper.hideLoading();
                                Toast.makeText(this, R.string.error_delete_failed,
                                        Toast.LENGTH_LONG).show();
                            }
                        });
                    });
                });
    }

    private void confirmDeleteLoan() {
        if (loan == null || deleteGuard.isInFlight()) {
            return;
        }
        String userId = LocalAccount.userId(this);
        UiUtils.confirm(this, getString(R.string.confirm_delete_loan),
                getString(R.string.delete_loan_confirm), getString(R.string.yes_delete),
                () -> {
                    if (!deleteGuard.begin()) {
                        return;
                    }
                    loadingHelper.showLoading();
                    AppExecutors.io().execute(() -> {
                        boolean success = true;
                        try {
                            repository.deleteLoan(userId, loan.id);
                        } catch (Exception e) {
                            success = false;
                        }
                        final boolean deleted = success;
                        AppExecutors.main(() -> {
                            deleteGuard.end();
                            if (isFinishing() || isDestroyed()) {
                                return;
                            }
                            if (deleted) {
                                finish();
                            } else {
                                loadingHelper.hideLoading();
                                Toast.makeText(this, R.string.error_delete_failed,
                                        Toast.LENGTH_LONG).show();
                            }
                        });
                    });
                });
    }
}
