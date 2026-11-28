package com.samherbst.weighttracker.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import static com.samherbst.weighttracker.data.DatabaseHelper.COL_PASSWORD_HASH;
import static com.samherbst.weighttracker.data.DatabaseHelper.COL_SMS_PHONE;
import static com.samherbst.weighttracker.data.DatabaseHelper.COL_USERNAME;
import static com.samherbst.weighttracker.data.DatabaseHelper.COL_USER_ID;
import static com.samherbst.weighttracker.data.DatabaseHelper.TABLE_USERS;

/** SQLite-backed {@link UserRepository}. All queries use bound parameters. */
public class SqliteUserRepository implements UserRepository {

    private static final String[] USER_COLUMNS =
            {COL_USER_ID, COL_USERNAME, COL_PASSWORD_HASH, COL_SMS_PHONE};

    private final DatabaseHelper dbHelper;

    public SqliteUserRepository(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    @Override
    public long createUser(String username, String passwordHash) {
        ContentValues values = new ContentValues();
        values.put(COL_USERNAME, username);
        values.put(COL_PASSWORD_HASH, passwordHash);
        // insert() returns -1 when the UNIQUE constraint on username rejects the row.
        long id = dbHelper.getWritableDatabase().insert(TABLE_USERS, null, values);
        return id == -1 ? USERNAME_TAKEN : id;
    }

    @Override
    public User findByUsername(String username) {
        return findOne(COL_USERNAME + " = ?", username);
    }

    @Override
    public User findById(long userId) {
        return findOne(COL_USER_ID + " = ?", String.valueOf(userId));
    }

    @Override
    public void updateSmsPhone(long userId, String phoneDigits) {
        ContentValues values = new ContentValues();
        values.put(COL_SMS_PHONE, phoneDigits);
        dbHelper.getWritableDatabase().update(TABLE_USERS, values,
                COL_USER_ID + " = ?", new String[]{String.valueOf(userId)});
    }

    private User findOne(String selection, String arg) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_USERS, USER_COLUMNS, selection,
                new String[]{arg}, null, null, null, "1")) {
            if (!cursor.moveToFirst()) {
                return null;
            }
            return new User(cursor.getLong(0), cursor.getString(1),
                    cursor.getString(2), cursor.getString(3));
        }
    }
}
