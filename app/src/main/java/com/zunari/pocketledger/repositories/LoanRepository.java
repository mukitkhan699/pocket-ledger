package com.zunari.pocketledger.repositories;

import android.content.Context;

import com.zunari.pocketledger.database.LoanDao;
import com.zunari.pocketledger.models.Loan;
import com.zunari.pocketledger.models.LoanRepayment;
import com.zunari.pocketledger.utils.DateUtils;
import com.zunari.pocketledger.utils.Ids;

import java.util.List;

public class LoanRepository {

    private final LoanDao loanDao;

    public LoanRepository(Context context) {
        this(new LoanDao(context));
    }

    LoanRepository(LoanDao loanDao) {
        this.loanDao = loanDao;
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
        loanDao.softDeleteLoanAndRepayments(userId, loanId, DateUtils.nowIso());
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
        loanDao.insertRepaymentIfWithinBalance(repayment);
        return repayment;
    }

    public void deleteRepayment(String userId, String repaymentId) {
        loanDao.softDeleteRepayment(userId, repaymentId, DateUtils.nowIso());
    }
}
