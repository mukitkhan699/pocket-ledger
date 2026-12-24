package com.zunari.pocketledger.backup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.zunari.pocketledger.database.DatabaseHelper;
import com.zunari.pocketledger.database.DatabaseTestSupport;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@RunWith(AndroidJUnit4.class)
public class BackupManagerInstrumentedTest {

    private Context context;
    private DatabaseHelper source;
    private DatabaseHelper destination;
    private String sourceName;
    private String destinationName;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        sourceName = "backup-source-" + UUID.randomUUID() + ".db";
        destinationName = "backup-destination-" + UUID.randomUUID() + ".db";
        source = DatabaseTestSupport.openIsolated(context, sourceName);
        destination = DatabaseTestSupport.openIsolated(context, destinationName);
    }

    @After
    public void tearDown() {
        source.close();
        destination.close();
        context.deleteDatabase(sourceName);
        context.deleteDatabase(destinationName);
    }

    @Test
    public void roundTripIncludesDeletedCategoryReferencedByActiveTransaction() throws Exception {
        SQLiteDatabase sourceDb = source.getWritableDatabase();
        insertProfile(sourceDb, "source-user");
        insertCategory(sourceDb, "referenced-deleted", "source-user", 1);
        insertCategory(sourceDb, "unreferenced-deleted", "source-user", 1);
        insertTransaction(sourceDb, "transaction-1", "source-user", "referenced-deleted");

        String backup = BackupManager.exportJson(sourceDb, "source-user");
        int imported = BackupManager.restoreJson(
                destination.getWritableDatabase(), "destination-user", backup);

        assertTrue(imported > 0);
        assertEquals(1, count(destination.getReadableDatabase(),
                "SELECT COUNT(*) FROM transactions WHERE id='transaction-1'"));
        assertEquals(1, count(destination.getReadableDatabase(),
                "SELECT COUNT(*) FROM categories WHERE id='referenced-deleted' AND deleted=1"));
        assertEquals(0, count(destination.getReadableDatabase(),
                "SELECT COUNT(*) FROM categories WHERE id='unreferenced-deleted'"));
        try (Cursor cursor = destination.getReadableDatabase().rawQuery(
                "PRAGMA foreign_key_check", null)) {
            assertFalse(cursor.moveToFirst());
        }
    }

    @Test
    public void rejectsCrossProfileCategoryReferenceWithoutChangingEitherProfile()
            throws Exception {
        SQLiteDatabase destinationDb = destination.getWritableDatabase();
        insertProfile(destinationDb, "destination-user");
        insertProfile(destinationDb, "other-user");
        setProfileName(destinationDb, "destination-user", "Destination before");
        setProfileName(destinationDb, "other-user", "Other before");
        insertCategory(destinationDb, "destination-category", "destination-user", 0);
        insertTransaction(destinationDb, "destination-transaction",
                "destination-user", "destination-category");
        insertCategory(destinationDb, "other-category", "other-user", 0);
        insertTransaction(destinationDb, "other-transaction", "other-user", "other-category");

        JSONObject backup = new JSONObject(backupWithRows(new JSONArray(), new JSONArray()));
        JSONObject transaction = new JSONObject()
                .put("id", "incoming-transaction")
                .put("user_id", "source-user")
                .put("type", "expense")
                .put("category_id", "other-category")
                .put("amount_minor", 100)
                .put("occurred_at", "2026-01-02T00:00:00.000Z")
                .put("created_at", "2026-01-02T00:00:00.000Z")
                .put("updated_at", "2026-01-02T00:00:00.000Z")
                .put("deleted", 0);
        backup.getJSONObject("tables").put("transactions",
                new JSONArray().put(transaction));

        assertRestoreRejected(backup.toString());

        assertEquals("Destination before", scalar(destinationDb,
                "SELECT full_name FROM profiles WHERE user_id='destination-user'"));
        assertEquals("Other before", scalar(destinationDb,
                "SELECT full_name FROM profiles WHERE user_id='other-user'"));
        assertEquals(1, count(destinationDb,
                "SELECT COUNT(*) FROM categories WHERE user_id='destination-user'"));
        assertEquals(1, count(destinationDb,
                "SELECT COUNT(*) FROM transactions WHERE user_id='destination-user'"));
        assertEquals(1, count(destinationDb,
                "SELECT COUNT(*) FROM categories WHERE user_id='other-user'"));
        assertEquals(1, count(destinationDb,
                "SELECT COUNT(*) FROM transactions WHERE user_id='other-user'"));
    }

    @Test
    public void rejectsCrossProfileLoanReferenceWithoutChangingEitherProfile()
            throws Exception {
        SQLiteDatabase destinationDb = destination.getWritableDatabase();
        insertProfile(destinationDb, "destination-user");
        insertProfile(destinationDb, "other-user");
        setProfileName(destinationDb, "destination-user", "Destination before");
        setProfileName(destinationDb, "other-user", "Other before");
        insertLoan(destinationDb, "destination-loan", "destination-user");
        insertRepayment(destinationDb, "destination-repayment",
                "destination-user", "destination-loan", 700);
        insertLoan(destinationDb, "other-loan", "other-user");
        insertRepayment(destinationDb, "other-repayment", "other-user", "other-loan", 500);

        JSONObject repayment = new JSONObject()
                .put("id", "incoming-repayment")
                .put("user_id", "source-user")
                .put("loan_id", "other-loan")
                .put("amount_minor", 100)
                .put("repayment_date", "2026-01-02")
                .put("created_at", "2026-01-02T00:00:00.000Z")
                .put("updated_at", "2026-01-02T00:00:00.000Z")
                .put("deleted", 0);
        String backup = backupWithRows(new JSONArray(), new JSONArray(),
                new JSONArray().put(repayment));

        assertRestoreRejected(backup);

        assertEquals("Destination before", scalar(destinationDb,
                "SELECT full_name FROM profiles WHERE user_id='destination-user'"));
        assertEquals("Other before", scalar(destinationDb,
                "SELECT full_name FROM profiles WHERE user_id='other-user'"));
        assertEquals(1, count(destinationDb,
                "SELECT COUNT(*) FROM loans WHERE user_id='destination-user'"));
        assertEquals(1, count(destinationDb,
                "SELECT COUNT(*) FROM loan_repayments WHERE user_id='destination-user'"));
        assertEquals(1, count(destinationDb,
                "SELECT COUNT(*) FROM loans WHERE user_id='other-user' AND id='other-loan'"));
        assertEquals(1, count(destinationDb,
                "SELECT COUNT(*) FROM loan_repayments " +
                        "WHERE user_id='other-user' AND id='other-repayment'"));
        assertEquals(500, count(destinationDb,
                "SELECT SUM(amount_minor) FROM loan_repayments WHERE user_id='other-user'"));
        assertEquals(700, count(destinationDb,
                "SELECT SUM(amount_minor) FROM loan_repayments WHERE user_id='destination-user'"));
    }

    @Test
    public void exportKeepsRelatedRowsOnOneSnapshotDuringConcurrentWrites() throws Exception {
        SQLiteDatabase sourceDb = source.getWritableDatabase();
        insertProfile(sourceDb, "source-user");

        // The backup database must be in WAL mode so a writer can commit while a reader
        // retains an earlier snapshot.
        try (Cursor cursor = sourceDb.rawQuery("PRAGMA journal_mode", null)) {
            assertTrue(cursor.moveToFirst());
            assertEquals("wal", cursor.getString(0));
        }

        // snapshotCaptured: export has read and collected its snapshot and is paused
        // mid read-transaction (the transaction has not ended yet).
        CountDownLatch snapshotCaptured = new CountDownLatch(1);
        // exportReleased: the test allows export to resume reading the remaining tables
        // and to end its read transaction.
        CountDownLatch exportReleased = new CountDownLatch(1);
        // writerCommitted: the writer has finished its commit attempt on a separate
        // connection while the export snapshot was still active.
        CountDownLatch writerCommitted = new CountDownLatch(1);
        AtomicReference<Exception> writerFailure = new AtomicReference<>();
        ExecutorService writer = Executors.newSingleThreadExecutor();

        // The writer waits until the export has captured its snapshot before it commits,
        // so the commit genuinely races against an active read transaction.
        writer.execute(() -> {
            DatabaseHelper writerHelper = null;
            try {
                snapshotCaptured.await();
                writerHelper = DatabaseTestSupport.openIsolated(context, sourceName);
                SQLiteDatabase writerDb = writerHelper.getWritableDatabase();
                writerDb.beginTransaction();
                try {
                    insertCategory(writerDb, "concurrent-category", "source-user", 0);
                    insertTransaction(writerDb, "concurrent-transaction",
                            "source-user", "concurrent-category");
                    insertLoan(writerDb, "concurrent-loan", "source-user");
                    insertRepayment(writerDb, "concurrent-repayment",
                            "source-user", "concurrent-loan", 500);
                    writerDb.setTransactionSuccessful();
                } finally {
                    writerDb.endTransaction();
                }
            } catch (Exception e) {
                writerFailure.set(e);
            } finally {
                try {
                    if (writerHelper != null) {
                        writerHelper.close();
                    }
                } catch (Exception ignored) {
                }
                // Always release the paused export so the test cannot hang, and signal
                // that the writer has completed its commit attempt.
                writerCommitted.countDown();
                exportReleased.countDown();
            }
        });

        try {
            String backup = BackupManager.exportJson(sourceDb, "source-user", () -> {
                // Invoked on the export thread after categories (and profiles) have been
                // collected, while the read transaction is still open. The WAL snapshot is
                // now pinned; a concurrent commit must not change what export sees.
                snapshotCaptured.countDown();
                try {
                    assertTrue(exportReleased.await(30, TimeUnit.SECONDS));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(e);
                }
            });

            // Export has ended its read transaction. The writer must have committed
            // successfully before that happened (WAL allows a writer to commit while a
            // reader holds a snapshot; we do not assert the writer had to wait).
            assertTrue(writerCommitted.await(30, TimeUnit.SECONDS));
            if (writerFailure.get() != null) {
                throw new AssertionError(
                        "Concurrent database write failed: " + writerFailure.get());
            }

            // The serialized export must represent the earlier, pre-commit snapshot across
            // all related tables. Tables read after the writer committed (transactions,
            // loans, loan_repayments) must still show the snapshot, which also proves export
            // read every table inside a single consistent transaction.
            JSONObject tables = new JSONObject(backup).getJSONObject("tables");
            assertEquals(0, tables.getJSONArray("categories").length());
            assertEquals(0, tables.getJSONArray("transactions").length());
            assertEquals(0, tables.getJSONArray("loans").length());
            assertEquals(0, tables.getJSONArray("loan_repayments").length());

            // The committed records must be visible in the database after export.
            assertEquals(1, count(sourceDb,
                    "SELECT COUNT(*) FROM categories WHERE id='concurrent-category'"));
            assertEquals(1, count(sourceDb,
                    "SELECT COUNT(*) FROM transactions WHERE id='concurrent-transaction'"));
            assertEquals(1, count(sourceDb,
                    "SELECT COUNT(*) FROM loans WHERE id='concurrent-loan'"));
            assertEquals(1, count(sourceDb,
                    "SELECT COUNT(*) FROM loan_repayments WHERE id='concurrent-repayment'"));
        } finally {
            writer.shutdownNow();
            try {
                assertTrue(writer.awaitTermination(30, TimeUnit.SECONDS));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AssertionError(e);
            }
        }
    }

    @Test
    public void constraintFailureRollsBackEarlierRestoreUpdates() throws Exception {
        SQLiteDatabase destinationDb = destination.getWritableDatabase();
        insertProfile(destinationDb, "destination-user");
        destinationDb.execSQL("UPDATE profiles SET full_name='Before' WHERE user_id=?",
                new Object[]{"destination-user"});

        JSONObject tables = new JSONObject();
        tables.put("profiles", new JSONArray().put(new JSONObject()
                .put("id", "source-user")
                .put("user_id", "source-user")
                .put("full_name", "After")
                .put("created_at", "2026-01-01T00:00:00.000Z")
                .put("updated_at", "2026-01-01T00:00:00.000Z")
                .put("deleted", 0)));
        tables.put("categories", new JSONArray()
                .put(categoryRow("valid-category", "expense"))
                .put(categoryRow("invalid-category", "unsupported")));
        tables.put("transactions", new JSONArray());
        tables.put("loans", new JSONArray());
        tables.put("loan_repayments", new JSONArray());
        tables.put("user_settings", new JSONArray());

        try {
            BackupManager.restoreJson(destinationDb, "destination-user",
                    new JSONObject().put("tables", tables).toString());
            fail("Expected invalid category type to abort the restore.");
        } catch (SQLiteConstraintException expected) {
            // The failed row must roll back all earlier updates in the transaction.
        }

        assertEquals("Before", scalar(destinationDb,
                "SELECT full_name FROM profiles WHERE user_id='destination-user'"));
        assertEquals(0, count(destinationDb, "SELECT COUNT(*) FROM categories"));
        assertEquals(0, count(destinationDb, "SELECT COUNT(*) FROM transactions"));
    }

    @Test
    public void rejectsUnsupportedBackupVersionWithoutWritingRows() throws Exception {
        JSONObject backup = new JSONObject(backupWithLoanDate("2026-02-01"));
        backup.put("format", BackupManager.FORMAT_VERSION + 1);

        assertRestoreRejected(backup.toString());
        assertEquals(0, count(destination.getReadableDatabase(),
                "SELECT COUNT(*) FROM profiles"));
    }

    @Test
    public void acceptsLegacyBackupWithoutFormatField() throws Exception {
        int imported = BackupManager.restoreJson(destination.getWritableDatabase(),
                "destination-user", backupWithLoanDate("2026-02-01"));

        assertEquals(2, imported);
        assertEquals(1, count(destination.getReadableDatabase(),
                "SELECT COUNT(*) FROM profiles"));
        assertEquals(1, count(destination.getReadableDatabase(),
                "SELECT COUNT(*) FROM loans"));
    }

    @Test
    public void invalidFinancialDatesAreRejectedBeforeAnyRowsAreWritten() throws Exception {
        String[] invalidDates = {"2026-02-30", "2026-2-1", "01/02/2026"};
        for (String date : invalidDates) {
            assertRestoreRejected(backupWithLoanDate(date));
            assertEquals(0, count(destination.getReadableDatabase(),
                    "SELECT COUNT(*) FROM profiles"));
        }
        assertRestoreRejected(backupWithTransactionDate("not-a-timestamp"));
        assertEquals(0, count(destination.getReadableDatabase(),
                "SELECT COUNT(*) FROM profiles"));
        assertRestoreRejected(backupWithRepaymentDate("2026-02-30"));
        assertEquals(0, count(destination.getReadableDatabase(),
                "SELECT COUNT(*) FROM profiles"));

        JSONObject malformedTimestamp = new JSONObject(backupWithLoanDate("2026-02-01"));
        malformedTimestamp.getJSONObject("tables").getJSONArray("profiles")
                .getJSONObject(0).put("updated_at", "not-a-timestamp");
        assertRestoreRejected(malformedTimestamp.toString());
        assertEquals(0, count(destination.getReadableDatabase(),
                "SELECT COUNT(*) FROM profiles"));
    }

    @Test
    public void validLeapDayLoanDateRestores() throws Exception {
        BackupManager.restoreJson(destination.getWritableDatabase(), "destination-user",
                backupWithLoanDate("2024-02-29"));
        assertEquals(1, count(destination.getReadableDatabase(),
                "SELECT COUNT(*) FROM loans WHERE id='loan-1' AND loan_date='2024-02-29'"));
    }

    @Test
    public void oversizedRestoreIsRejectedBeforeDatabaseWrites() throws Exception {
        char[] oversizedChars = new char[BackupManager.MAX_BACKUP_BYTES + 1];
        java.util.Arrays.fill(oversizedChars, ' ');
        String oversized = new String(oversizedChars);
        try {
            BackupManager.restoreJson(
                    destination.getWritableDatabase(), "destination-user", oversized);
            fail("Expected an oversized backup to be rejected.");
        } catch (IllegalArgumentException expected) {
            assertEquals(0, count(destination.getReadableDatabase(),
                    "SELECT COUNT(*) FROM profiles"));
        }
    }

    @Test
    public void exportRejectsDataLargerThanRestoreLimit() throws Exception {
        SQLiteDatabase sourceDb = source.getWritableDatabase();
        insertProfile(sourceDb, "source-user");
        insertTransaction(sourceDb, "large-transaction", "source-user", null);
        char[] notes = new char[BackupManager.MAX_BACKUP_BYTES];
        java.util.Arrays.fill(notes, 'x');
        sourceDb.execSQL("UPDATE transactions SET notes=? WHERE id=?",
                new Object[]{new String(notes), "large-transaction"});

        try {
            BackupManager.exportJson(sourceDb, "source-user");
            fail("Expected export data larger than the restore limit to be rejected.");
        } catch (IllegalArgumentException expected) {
            assertEquals(1, count(sourceDb,
                    "SELECT COUNT(*) FROM transactions WHERE id='large-transaction'"));
        }
    }

    private static JSONObject categoryRow(String id, String type) throws Exception {
        return new JSONObject()
                .put("id", id)
                .put("user_id", "source-user")
                .put("name", id)
                .put("type", type)
                .put("created_at", "2026-01-01T00:00:00.000Z")
                .put("updated_at", "2026-01-01T00:00:00.000Z")
                .put("deleted", 0);
    }

    private void assertRestoreRejected(String json) throws Exception {
        try {
            BackupManager.restoreJson(destination.getWritableDatabase(), "destination-user", json);
            fail("Expected invalid backup to be rejected.");
        } catch (IllegalArgumentException expected) {
            // Validation happens before opening the restore transaction.
        }
    }

    private static String backupWithLoanDate(String date) throws Exception {
        JSONObject loan = new JSONObject()
                .put("id", "loan-1")
                .put("user_id", "source-user")
                .put("direction", "BORROWED")
                .put("person_name", "Test")
                .put("principal_minor", 10000)
                .put("loan_date", date)
                .put("created_at", "2026-01-01T00:00:00.000Z")
                .put("updated_at", "2026-01-01T00:00:00.000Z")
                .put("deleted", 0);
        return backupWithRows(new JSONArray().put(loan), new JSONArray());
    }

    private static String backupWithTransactionDate(String date) throws Exception {
        JSONObject transaction = new JSONObject()
                .put("id", "transaction-1")
                .put("user_id", "source-user")
                .put("type", "expense")
                .put("amount_minor", 100)
                .put("occurred_at", date)
                .put("created_at", "2026-01-01T00:00:00.000Z")
                .put("updated_at", "2026-01-01T00:00:00.000Z")
                .put("deleted", 0);
        return backupWithRows(new JSONArray(), new JSONArray().put(transaction));
    }

    private static String backupWithRepaymentDate(String date) throws Exception {
        JSONObject loan = new JSONObject()
                .put("id", "loan-1")
                .put("user_id", "source-user")
                .put("direction", "BORROWED")
                .put("person_name", "Test")
                .put("principal_minor", 10000)
                .put("loan_date", "2026-02-01")
                .put("created_at", "2026-01-01T00:00:00.000Z")
                .put("updated_at", "2026-01-01T00:00:00.000Z")
                .put("deleted", 0);
        JSONObject repayment = new JSONObject()
                .put("id", "repayment-1")
                .put("user_id", "source-user")
                .put("loan_id", "loan-1")
                .put("amount_minor", 100)
                .put("repayment_date", date)
                .put("created_at", "2026-01-01T00:00:00.000Z")
                .put("updated_at", "2026-01-01T00:00:00.000Z")
                .put("deleted", 0);
        return backupWithRows(new JSONArray().put(loan), new JSONArray(),
                new JSONArray().put(repayment));
    }

    private static String backupWithRows(JSONArray loans, JSONArray transactions)
            throws Exception {
        return backupWithRows(loans, transactions, new JSONArray());
    }

    private static String backupWithRows(
            JSONArray loans, JSONArray transactions, JSONArray repayments) throws Exception {
        JSONObject profile = new JSONObject()
                .put("id", "source-user")
                .put("user_id", "source-user")
                .put("full_name", "Test User")
                .put("created_at", "2026-01-01T00:00:00.000Z")
                .put("updated_at", "2026-01-01T00:00:00.000Z")
                .put("deleted", 0);
        JSONObject tables = new JSONObject()
                .put("profiles", new JSONArray().put(profile))
                .put("categories", new JSONArray())
                .put("transactions", transactions)
                .put("loans", loans)
                .put("loan_repayments", repayments)
                .put("user_settings", new JSONArray());
        return new JSONObject().put("tables", tables).toString();
    }

    private static void insertProfile(SQLiteDatabase db, String userId) {
        db.execSQL("INSERT INTO profiles(id,user_id,full_name,created_at,updated_at,deleted) " +
                "VALUES(?,?,?, ?, ?,0)",
                new Object[]{userId, userId, "Test User", "2026-01-01T00:00:00.000Z",
                        "2026-01-01T00:00:00.000Z"});
    }

    private static void setProfileName(SQLiteDatabase db, String userId, String name) {
        db.execSQL("UPDATE profiles SET full_name=? WHERE user_id=?",
                new Object[]{name, userId});
    }

    private static void insertLoan(SQLiteDatabase db, String id, String userId) {
        db.execSQL("INSERT INTO loans(id,user_id,direction,person_name,principal_minor," +
                        "loan_date,created_at,updated_at,deleted) " +
                        "VALUES(?,?,'BORROWED','Test',10000,'2026-01-01',?,?,0)",
                new Object[]{id, userId, "2026-01-01T00:00:00.000Z",
                        "2026-01-01T00:00:00.000Z"});
    }

    private static void insertRepayment(
            SQLiteDatabase db, String id, String userId, String loanId, int amount) {
        db.execSQL("INSERT INTO loan_repayments(id,user_id,loan_id,amount_minor,repayment_date," +
                        "created_at,updated_at,deleted) VALUES(?,?,?,?,?,?,?,0)",
                new Object[]{id, userId, loanId, amount, "2026-01-02",
                        "2026-01-02T00:00:00.000Z", "2026-01-02T00:00:00.000Z"});
    }

    private static void insertCategory(SQLiteDatabase db, String id, String userId, int deleted) {
        db.execSQL("INSERT INTO categories(id,user_id,name,type,created_at,updated_at,deleted) " +
                "VALUES(?,?,?,'expense',?,?,?)",
                new Object[]{id, userId, id, "2026-01-01T00:00:00.000Z",
                        "2026-01-01T00:00:00.000Z", deleted});
    }

    private static void insertTransaction(SQLiteDatabase db, String id, String userId,
                                          String categoryId) {
        db.execSQL("INSERT INTO transactions(id,user_id,type,category_id,amount_minor,occurred_at," +
                        "created_at,updated_at,deleted) VALUES(?,?,'expense',?,100," +
                        "'2026-01-01T00:00:00.000Z','2026-01-01T00:00:00.000Z'," +
                        "'2026-01-01T00:00:00.000Z',0)",
                new Object[]{id, userId, categoryId});
    }

    private static int count(SQLiteDatabase db, String sql) {
        try (Cursor cursor = db.rawQuery(sql, null)) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }

    private static String scalar(SQLiteDatabase db, String sql) {
        try (Cursor cursor = db.rawQuery(sql, null)) {
            return cursor.moveToFirst() ? cursor.getString(0) : null;
        }
    }
}
