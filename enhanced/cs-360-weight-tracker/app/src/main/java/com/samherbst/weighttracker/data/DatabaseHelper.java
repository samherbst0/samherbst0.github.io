package com.samherbst.weighttracker.data;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.samherbst.weighttracker.security.PasswordHasher;

/**
 * Owns the SQLite schema and its migrations. Only the repository classes use this
 * helper; activities and view models never touch the database directly.
 *
 * <p>Schema history:
 * <ul>
 *   <li>Version 1 (CS-360 original): {@code users.password} held plain-text passwords.</li>
 *   <li>Version 2 (CS 499): {@code users.password_hash} holds a salted PBKDF2 hash, a new
 *       {@code users.sms_phone} column replaces the hard-coded SMS number, and an index
 *       on {@code daily_weights(user_id, date)} supports the main screen's query.</li>
 * </ul>
 *
 * <p>The original {@code onUpgrade} dropped every table, so any schema change would have
 * erased all users and weights. Upgrades now migrate data step by step and never drop
 * user data.
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    static final String DATABASE_NAME = "WeightTracker.db";
    static final int DATABASE_VERSION = 2;

    // users
    static final String TABLE_USERS = "users";
    static final String COL_USER_ID = "user_id";
    static final String COL_USERNAME = "username";
    static final String COL_PASSWORD_HASH = "password_hash";
    static final String COL_SMS_PHONE = "sms_phone";
    /** Version 1 only: the plain-text column removed by the migration. */
    static final String COL_LEGACY_PASSWORD = "password";

    // daily_weights
    static final String TABLE_WEIGHTS = "daily_weights";
    static final String COL_WEIGHT_ID = "weight_id";
    static final String COL_DATE = "date";
    static final String COL_WEIGHT = "weight";
    static final String COL_WEIGHT_USER_ID = "user_id";

    // goal_weight
    static final String TABLE_GOAL = "goal_weight";
    static final String COL_GOAL_ID = "goal_id";
    static final String COL_GOAL_WEIGHT = "goal_weight";
    static final String COL_GOAL_USER_ID = "user_id";

    static final String INDEX_WEIGHTS_USER_DATE = "idx_daily_weights_user_date";

    private final PasswordHasher passwordHasher;

    public DatabaseHelper(Context context, PasswordHasher passwordHasher) {
        this(context, DATABASE_NAME, passwordHasher);
    }

    /** Lets instrumented tests use a separate database file. */
    DatabaseHelper(Context context, String databaseName, PasswordHasher passwordHasher) {
        super(context, databaseName, null, DATABASE_VERSION);
        this.passwordHasher = passwordHasher;
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // Fresh installs get the current schema directly.
        db.execSQL(createUsersTableSql(TABLE_USERS));
        db.execSQL("CREATE TABLE " + TABLE_WEIGHTS + " ("
                + COL_WEIGHT_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_DATE + " TEXT NOT NULL, "
                + COL_WEIGHT + " REAL NOT NULL, "
                + COL_WEIGHT_USER_ID + " INTEGER NOT NULL, "
                + "FOREIGN KEY(" + COL_WEIGHT_USER_ID + ") REFERENCES "
                + TABLE_USERS + "(" + COL_USER_ID + "))");
        db.execSQL("CREATE TABLE " + TABLE_GOAL + " ("
                + COL_GOAL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_GOAL_WEIGHT + " REAL NOT NULL, "
                + COL_GOAL_USER_ID + " INTEGER UNIQUE NOT NULL, "
                + "FOREIGN KEY(" + COL_GOAL_USER_ID + ") REFERENCES "
                + TABLE_USERS + "(" + COL_USER_ID + "))");
        db.execSQL(createWeightsIndexSql());
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Each step moves the schema forward one version. SQLiteOpenHelper already runs
        // this method inside a transaction, so a failure rolls back the whole upgrade and
        // leaves the version-1 data untouched.
        if (oldVersion < 2) {
            migrateV1ToV2(db);
        }
    }

    @Override
    public void onOpen(SQLiteDatabase db) {
        super.onOpen(db);
        // Foreign keys are enabled here, after any migration, rather than in onConfigure:
        // the v2 migration rebuilds the users table, and SQLite cannot turn foreign-key
        // enforcement off inside the upgrade transaction.
        if (!db.isReadOnly()) {
            db.execSQL("PRAGMA foreign_keys = ON");
        }
    }

    /**
     * Version 1 to 2: replace plain-text passwords with salted hashes and add the SMS
     * phone column. SQLite on older Android versions cannot drop a column, so the users
     * table is rebuilt: create the new table, copy each row (hashing its password), drop
     * the old table, and rename. User IDs are copied unchanged, so existing weights and
     * goals still point at the right user.
     */
    private void migrateV1ToV2(SQLiteDatabase db) {
        final String tempTable = TABLE_USERS + "_v2";
        db.execSQL(createUsersTableSql(tempTable));

        try (Cursor cursor = db.query(TABLE_USERS,
                new String[]{COL_USER_ID, COL_USERNAME, COL_LEGACY_PASSWORD},
                null, null, null, null, null)) {
            while (cursor.moveToNext()) {
                ContentValues values = new ContentValues();
                values.put(COL_USER_ID, cursor.getLong(0));
                values.put(COL_USERNAME, cursor.getString(1));
                values.put(COL_PASSWORD_HASH, passwordHasher.hash(cursor.getString(2)));
                db.insertOrThrow(tempTable, null, values);
            }
        }

        db.execSQL("DROP TABLE " + TABLE_USERS);
        db.execSQL("ALTER TABLE " + tempTable + " RENAME TO " + TABLE_USERS);
        db.execSQL(createWeightsIndexSql());
    }

    private static String createUsersTableSql(String tableName) {
        return "CREATE TABLE " + tableName + " ("
                + COL_USER_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, "
                + COL_USERNAME + " TEXT UNIQUE NOT NULL, "
                + COL_PASSWORD_HASH + " TEXT NOT NULL, "
                + COL_SMS_PHONE + " TEXT)";
    }

    private static String createWeightsIndexSql() {
        return "CREATE INDEX IF NOT EXISTS " + INDEX_WEIGHTS_USER_DATE
                + " ON " + TABLE_WEIGHTS + "(" + COL_WEIGHT_USER_ID + ", " + COL_DATE + ")";
    }
}
