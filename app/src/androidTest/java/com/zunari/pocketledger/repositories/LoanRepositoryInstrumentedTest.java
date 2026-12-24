package com.zunari.pocketledger.repositories;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.zunari.pocketledger.database.DatabaseHelper;
import com.zunari.pocketledger.database.DatabaseTestSupport;
import com.zunari.pocketledger.database.LoanDao;
import com.zunari.pocketledger.models.Loan;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

@RunWith(AndroidJUnit4.class)
public class LoanRepositoryInstrumentedTest {

    private static final String USER_ID = "loan-test-user";
    private static final String LOAN_ID = "loan-test-record";

    private Context context;
    private DatabaseHelper helper;
    private String databaseName;
    private LoanRepository repository;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        databaseName = "loan-test-" + UUID.randomUUID() + ".db";
        helper = DatabaseTestSupport.openIsolated(context, databaseName);
        repository = new LoanRepository(new LoanDao(helper));
        SQLiteDatabase db = helper.getWritableDatabase();
        db.execSQL("INSERT INTO profiles(id,user_id,created_at,updated_at,deleted) " +
                        "VALUES(?,?,?, ?,0)",
                new Object[]{USER_ID, USER_ID, "2026-01-01T00:00:00.000Z",
                        "2026-01-01T00:00:00.000Z"});
        Loan loan = new Loan();
        loan.id = LOAN_ID;
        loan.userId = USER_ID;
        loan.direction = "BORROWED";
        loan.personName = "Test";
        loan.principalMinor = 10000L;
        loan.loanDate = "2026-01-01";
        repository.saveLoan(loan);
    }

    @After
    public void tearDown() {
        helper.close();
        context.deleteDatabase(databaseName);
    }

    @Test
    public void concurrentRepaymentsCannotExceedRemainingBalance() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<Boolean> first = executor.submit(() -> submitRepayment(ready, start));
            Future<Boolean> second = executor.submit(() -> submitRepayment(ready, start));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();

            boolean firstSucceeded = first.get(10, TimeUnit.SECONDS);
            boolean secondSucceeded = second.get(10, TimeUnit.SECONDS);
            assertTrue(firstSucceeded ^ secondSucceeded);
            assertEquals(6000L, repository.findLoan(USER_ID, LOAN_ID).repaidMinor);
            assertEquals(4000L, repository.remaining(USER_ID, LOAN_ID));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    public void loanAndRepaymentDeletionRollBackTogether() {
        SQLiteDatabase db = helper.getWritableDatabase();
        insertRepayment(db, "repayment-1");
        insertRepayment(db, "repayment-2");
        db.execSQL("CREATE TRIGGER fail_repayment_delete " +
                "BEFORE UPDATE OF deleted ON loan_repayments " +
                "WHEN NEW.deleted=1 BEGIN SELECT RAISE(ABORT,'forced failure'); END");

        try {
            repository.deleteLoan(USER_ID, LOAN_ID);
            throw new AssertionError("Expected the forced loan update failure.");
        } catch (RuntimeException expected) {
            assertEquals(0, count(db,
                    "SELECT COUNT(*) FROM loans WHERE id='" + LOAN_ID + "' AND deleted=1"));
            assertEquals(2, count(db,
                    "SELECT COUNT(*) FROM loan_repayments WHERE loan_id='" + LOAN_ID +
                            "' AND deleted=0"));
        }

        db.execSQL("DROP TRIGGER fail_repayment_delete");
        repository.deleteLoan(USER_ID, LOAN_ID);
        assertEquals(1, count(db,
                "SELECT COUNT(*) FROM loans WHERE id='" + LOAN_ID + "' AND deleted=1"));
        assertEquals(2, count(db,
                "SELECT COUNT(*) FROM loan_repayments WHERE loan_id='" + LOAN_ID +
                        "' AND deleted=1"));
    }

    private boolean submitRepayment(CountDownLatch ready, CountDownLatch start) throws Exception {
        ready.countDown();
        start.await();
        try {
            repository.addRepayment(USER_ID, LOAN_ID, 6000L,
                    "2026-01-02", null);
            return true;
        } catch (IllegalArgumentException expected) {
            return false;
        }
    }

    private static void insertRepayment(SQLiteDatabase db, String id) {
        db.execSQL("INSERT INTO loan_repayments(id,user_id,loan_id,amount_minor,repayment_date," +
                        "created_at,updated_at,deleted) VALUES(?,?,?,1000,?,?,?,0)",
                new Object[]{id, USER_ID, LOAN_ID, "2026-01-02",
                        "2026-01-02T00:00:00.000Z", "2026-01-02T00:00:00.000Z"});
    }

    private static int count(SQLiteDatabase db, String sql) {
        try (android.database.Cursor cursor = db.rawQuery(sql, null)) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }
}
