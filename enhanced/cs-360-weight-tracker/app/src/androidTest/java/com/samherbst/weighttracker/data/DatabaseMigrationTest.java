package com.samherbst.weighttracker.data;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.samherbst.weighttracker.security.PasswordHasher;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/**
 * Runs on a device or emulator against real SQLite. It builds a database exactly as the
 * original CS-360 app (version 1) did, then opens it with the enhanced helper and checks
 * that the upgrade kept every user, weight, and goal while removing plain-text passwords.
 *
 * <p>Run in Android Studio: right-click this file and choose Run, with an emulator open.
 */
@RunWith(AndroidJUnit4.class)
public class DatabaseMigrationTest {

    private static final String TEST_DB = "migration-test.db";

    private Context context;
    private PasswordHasher hasher;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        context.deleteDatabase(TEST_DB);
        hasher = new PasswordHasher(1_000, new SecureRandom());
    }

    @After
    public void tearDown() {
        context.deleteDatabase(TEST_DB);
    }

    /** Creates the version-1 schema and data, using the original app's SQL. */
    private void createVersion1Database() {
        SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(
                context.getDatabasePath(TEST_DB), null);
        db.execSQL("CREATE TABLE users (user_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "username TEXT UNIQUE NOT NULL, password TEXT NOT NULL)");
        db.execSQL("CREATE TABLE daily_weights (weight_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "date TEXT NOT NULL, weight REAL NOT NULL, user_id INTEGER, "
                + "FOREIGN KEY(user_id) REFERENCES users(user_id))");
        db.execSQL("CREATE TABLE goal_weight (goal_id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "goal_weight REAL NOT NULL, user_id INTEGER UNIQUE, "
                + "FOREIGN KEY(user_id) REFERENCES users(user_id))");
        db.execSQL("INSERT INTO users (user_id, username, password) VALUES (7, 'demo', 'demo1234')");
        db.execSQL("INSERT INTO daily_weights (date, weight, user_id) VALUES ('2026-11-01', 182.0, 7)");
        db.execSQL("INSERT INTO daily_weights (date, weight, user_id) VALUES ('2026-11-05', 180.5, 7)");
        db.execSQL("INSERT INTO goal_weight (goal_weight, user_id) VALUES (170.0, 7)");
        db.setVersion(1);
        db.close();
    }

    @Test
    public void upgradeFromVersion1_keepsDataAndHashesPasswords() {
        createVersion1Database();

        DatabaseHelper helper = new DatabaseHelper(context, TEST_DB, hasher);
        SqliteUserRepository users = new SqliteUserRepository(helper);
        SqliteWeightRepository weights = new SqliteWeightRepository(helper);

        // The account still exists, with the same ID, and its old password still works.
        User demo = users.findByUsername("demo");
        assertNotNull(demo);
        assertEquals(7, demo.getId());
        assertFalse("plain text must be gone", demo.getPasswordHash().contains("demo1234"));
        assertTrue(hasher.verify("demo1234", demo.getPasswordHash()));

        // Weights and goal are intact and still linked to the same user.
        List<WeightEntry> list = weights.getWeights(7);
        assertEquals(2, list.size());
        assertEquals(LocalDate.of(2026, 11, 5), list.get(0).getDate());
        assertEquals(170.0, weights.getGoal(7), 0.0);

        // The plain-text column no longer exists.
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery("PRAGMA table_info(users)", null)) {
            while (c.moveToNext()) {
                assertFalse(DatabaseHelper.COL_LEGACY_PASSWORD.equals(c.getString(1)));
            }
        }
        assertEquals(DatabaseHelper.DATABASE_VERSION, db.getVersion());
        helper.close();
    }

    @Test
    public void freshInstall_repositoriesWorkEndToEnd() {
        DatabaseHelper helper = new DatabaseHelper(context, TEST_DB, hasher);
        SqliteUserRepository users = new SqliteUserRepository(helper);
        SqliteWeightRepository weights = new SqliteWeightRepository(helper);

        long id = users.createUser("sam", hasher.hash("password1"));
        assertEquals(UserRepository.USERNAME_TAKEN, users.createUser("sam", "x"));

        long other = users.createUser("other", hasher.hash("password2"));
        long entryId = weights.addWeight(id, LocalDate.of(2026, 11, 10), 175.0);
        assertFalse("another user must not delete it", weights.deleteWeight(other, entryId));
        assertTrue(weights.deleteWeight(id, entryId));

        weights.setGoal(id, 165.0);
        weights.setGoal(id, 160.0);   // upsert replaces, does not duplicate
        assertEquals(160.0, weights.getGoal(id), 0.0);

        users.updateSmsPhone(id, "5551234567");
        assertEquals("5551234567", users.findById(id).getSmsPhone());
        helper.close();
    }
}
