package com.zunari.pocketledger.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.zunari.pocketledger.R;
import com.zunari.pocketledger.adapters.LoanAdapter;
import com.zunari.pocketledger.customviews.SegmentedControl;
import com.zunari.pocketledger.models.Loan;
import com.zunari.pocketledger.repositories.LoanRepository;
import com.zunari.pocketledger.utils.AppExecutors;
import com.zunari.pocketledger.utils.Constants;
import com.zunari.pocketledger.utils.LoadingStateHelper;
import com.zunari.pocketledger.utils.Money;
import com.zunari.pocketledger.utils.LocalAccount;

import java.util.List;

public class LoansActivity extends AppCompatActivity {

    private SegmentedControl filter;
    private TextView borrowedTotal;
    private TextView lentTotal;
    private RecyclerView list;
    private View empty;
    private LoanAdapter adapter;
    private String direction = "";
    private LoadingStateHelper loadingHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_loans);
        filter = findViewById(R.id.loanFilter);
        borrowedTotal = findViewById(R.id.borrowedTotal);
        lentTotal = findViewById(R.id.lentTotal);
        list = findViewById(R.id.loansList);
        empty = findViewById(R.id.loansEmpty);
        filter.setItems(new String[]{"All", "Borrowed", "Lent"},
                new String[]{"", Constants.LOAN_BORROWED, Constants.LOAN_LENT});
        filter.setOnSelectionChanged((index, value) -> {
            direction = value == null ? "" : value;
            load();
        });
        adapter = new LoanAdapter(loan -> {
            Intent intent = new Intent(this, LoanDetailActivity.class);
            intent.putExtra(LoanDetailActivity.EXTRA_LOAN_ID, loan.id);
            startActivity(intent);
        });
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        findViewById(R.id.addLoanButton).setOnClickListener(v ->
                startActivity(new Intent(this, EditLoanActivity.class)));
        loadingHelper = new LoadingStateHelper(
                findViewById(R.id.loansContent),
                findViewById(R.id.loansLoading));
    }

    @Override
    protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        String userId = LocalAccount.userId(this);
        loadingHelper.showLoading();
        AppExecutors.io().execute(() -> {
            LoanRepository repository = new LoanRepository(this);
            List<Loan> loans = direction.isEmpty()
                    ? repository.listAll(userId)
                    : repository.list(userId, direction);
            long borrowed = repository.outstanding(userId, Constants.LOAN_BORROWED);
            long lent = repository.outstanding(userId, Constants.LOAN_LENT);
            AppExecutors.main(() -> {
                loadingHelper.hideLoading();
                if (isFinishing()) {
                    return;
                }
                adapter.setItems(loans);
                boolean isEmpty = loans.isEmpty();
                list.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
                empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
                borrowedTotal.setText(Money.format(borrowed));
                lentTotal.setText(Money.format(lent));
            });
        });
    }
}
