package com.zunari.pocketledger.database;

import static org.junit.Assert.assertEquals;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.zunari.pocketledger.models.Profile;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.UUID;

@RunWith(AndroidJUnit4.class)
public class ProfileDaoInstrumentedTest {

    private Context context;
    private DatabaseHelper helper;
    private String databaseName;

    @Before
    public void setUp() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        databaseName = "profile-test-" + UUID.randomUUID() + ".db";
        helper = DatabaseTestSupport.openIsolated(context, databaseName);
        SQLiteDatabase db = helper.getWritableDatabase();
        insertProfile(db, "profile-old", "2026-01-01T00:00:00.000Z", 0);
        insertProfile(db, "profile-current", "2026-02-01T00:00:00.000Z", 0);
        insertProfile(db, "profile-deleted", "2026-03-01T00:00:00.000Z", 1);
    }

    @After
    public void tearDown() {
        helper.close();
        context.deleteDatabase(databaseName);
    }

    @Test
    public void listsEveryActiveProfileWithoutDeletingOtherProfiles() {
        List<Profile> profiles = new ProfileDao(helper).findAllActive();

        assertEquals(2, profiles.size());
        assertEquals("profile-current", profiles.get(0).userId);
        assertEquals("profile-old", profiles.get(1).userId);
        assertEquals(3, count(helper.getReadableDatabase(),
                "SELECT COUNT(*) FROM profiles"));
    }

    private static void insertProfile(
            SQLiteDatabase db, String userId, String updatedAt, int deleted) {
        db.execSQL("INSERT INTO profiles(id,user_id,full_name,created_at,updated_at,deleted) " +
                        "VALUES(?,?,?, ?, ?,?)",
                new Object[]{userId, userId, userId, "2026-01-01T00:00:00.000Z",
                        updatedAt, deleted});
    }

    private static int count(SQLiteDatabase db, String sql) {
        try (android.database.Cursor cursor = db.rawQuery(sql, null)) {
            return cursor.moveToFirst() ? cursor.getInt(0) : 0;
        }
    }
}
