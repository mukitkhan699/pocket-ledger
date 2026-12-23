package com.zunari.pocketledger.repositories;

import android.content.Context;

import com.zunari.pocketledger.database.LoanDao;
import com.zunari.pocketledger.models.Loan;
import com.zunari.pocketledger.models.LoanRepayment;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.Ids;
import com.zunari.pocketledger.utils.Money;

import java.math.BigDecimal;
import java.util.List;

public class LoanRepository {

    private final LoanDao loanDao;

    public LoanRepository(Context context) {
        this.loanDao = new LoanDao(context);
    }

    public Loan saveLoan(Loan loan) {
        String now = DateUtils.nowIso();
        if (loan.id == null || loan.id.isEmpty()) {
            loan.id = Ids.newId();
        }
        if (loan.createdAt == null) {
            loan.createdAt = now;
        }
        loan.updatedAt = now;
        loan.deleted = false;
        loanDao.upsert(loan);
        return loan;
    }

    public void deleteLoan(String userId, String loanId) {
        String now = DateUtils.nowIso();
        for (LoanRepayment repayment : loanDao.repayments(userId, loanId)) {
            loanDao.softDeleteRepayment(userId, repayment.id, now);
        }
        loanDao.softDelete(userId, loanId, now);
    }

    public Loan findLoan(String userId, String loanId) {
        return loanDao.findById(userId, loanId);
    }

    public List<Loan> list(String userId, String direction) {
        return loanDao.list(userId, direction);
    }

    public List<Loan> listAll(String userId) {
        return loanDao.listAll(userId);
    }

    public List<LoanRepayment> repayments(String userId, String loanId) {
        return loanDao.repayments(userId, loanId);
    }

    public long outstanding(String userId, String direction) {
        return loanDao.outstanding(userId, direction);
    }

    public long balanceContribution(String userId) {
        return loanDao.balanceContribution(userId);
    }

    public long remaining(String userId, String loanId) {
        Loan loan = loanDao.findById(userId, loanId);
        if (loan == null) {
            return 0L;
        }
        return Math.max(0L, loan.principalMinor - loan.repaidMinor);
    }

    public LoanRepayment addRepayment(String userId, String loanId, long amountMinor, String date, String notes)
            throws IllegalArgumentException {
        if (amountMinor <= 0) {
            throw new IllegalArgumentException("Enter a valid repayment amount.");
        }
        BigDecimal remaining = Money.of(remaining(userId, loanId));
        BigDecimal amount = Money.of(amountMinor);
        if (amount.compareTo(remaining) > 0) {
            throw new IllegalArgumentException("Repayment cannot exceed the remaining amount.");
        }
        LoanRepayment repayment = new LoanRepayment();
        repayment.id = Ids.newId();
        repayment.userId = userId;
        repayment.loanId = loanId;
        repayment.amountMinor = amountMinor;
        repayment.repaymentDate = date;
        repayment.notes = notes;
        repayment.createdAt = DateUtils.nowIso();
        repayment.updatedAt = repayment.createdAt;
        repayment.deleted = false;
        loanDao.upsertRepayment(repayment);
        return repayment;
    }

    public void deleteRepayment(String userId, String repaymentId) {
        loanDao.softDeleteRepayment(userId, repaymentId, DateUtils.nowIso());
    }
}
