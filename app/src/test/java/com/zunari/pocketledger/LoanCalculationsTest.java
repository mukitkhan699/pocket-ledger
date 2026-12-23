package com.zunari.pocketledger;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.zunari.pocketledger.models.Loan;
import com.zunari.pocketledger.utils.Constants;
import com.zunari.pocketledger.utils.Money;

/**
 * Pure-Java tests of the loan repayment calculations. These exercise the model
 * and money helpers directly, without any database or Android framework.
 */
public class LoanCalculationsTest {

    private static Loan loan(long principalMinor, long repaidMinor, String direction) {
        Loan loan = new Loan();
        loan.principalMinor = principalMinor;
        loan.repaidMinor = repaidMinor;
        // Mirrors Loan.fromCursor: remaining is principal minus total repaid.
        loan.remainingMinor = Math.max(0L, principalMinor - repaidMinor);
        loan.direction = direction;
        return loan;
    }

    @Test
    public void borrowedLoanContributionIsPositiveOutstanding() {
        Loan borrowed = loan(10000L, 4000L, Constants.LOAN_BORROWED);
        assertEquals(6000L, borrowed.balanceContributionMinor());
    }

    @Test
    public void lentLoanContributionIsNegativeOutstanding() {
        Loan lent = loan(10000L, 4000L, "LENT");
        assertEquals(-6000L, lent.balanceContributionMinor());
    }

    @Test
    public void fullyRepaidLoanContributesZero() {
        Loan borrowed = loan(10000L, 10000L, "BORROWED");
        assertEquals(0L, borrowed.balanceContributionMinor());
        Loan lent = loan(10000L, 10000L, "LENT");
        assertEquals(0L, lent.balanceContributionMinor());
    }

    @Test
    public void remainingNeverGoesNegative() {
        Loan overpaid = loan(10000L, 15000L, "BORROWED");
        assertEquals(0L, overpaid.remainingMinor);
        assertEquals(-5000L, overpaid.balanceContributionMinor());
    }

    @Test
    public void moneyParsingAndFormattingRoundTrips() {
        assertEquals(137500L, Money.parseMinor("1,375.00"));
        assertEquals("1375.00", Money.decimal(137500L));
        assertEquals("+৳1,375.00", Money.signed(137500L, true));
        assertEquals("-৳500.00", Money.signed(-50000L, false));
    }
}
