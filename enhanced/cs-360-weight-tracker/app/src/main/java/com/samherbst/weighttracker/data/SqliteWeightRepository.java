package com.samherbst.weighttracker.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static com.samherbst.weighttracker.data.DatabaseHelper.COL_DATE;
import static com.samherbst.weighttracker.data.DatabaseHelper.COL_GOAL_USER_ID;
import static com.samherbst.weighttracker.data.DatabaseHelper.COL_GOAL_WEIGHT;
import static com.samherbst.weighttracker.data.DatabaseHelper.COL_WEIGHT;
import static com.samherbst.weighttracker.data.DatabaseHelper.COL_WEIGHT_ID;
import static com.samherbst.weighttracker.data.DatabaseHelper.COL_WEIGHT_USER_ID;
import static com.samherbst.weighttracker.data.DatabaseHelper.TABLE_GOAL;
import static com.samherbst.weighttracker.data.DatabaseHelper.TABLE_WEIGHTS;

/**
 * SQLite-backed {@link WeightRepository}. Dates are stored as ISO-8601 text
 * (yyyy-MM-dd), the same format as version 1, so text order equals date order and no
 * data conversion was needed in the migration.
 */
public class SqliteWeightRepository implements WeightRepository {

    private final DatabaseHelper dbHelper;

    public SqliteWeightRepository(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    @Override
    public long addWeight(long userId, LocalDate date, double weight) {
        ContentValues values = new ContentValues();
        values.put(COL_WEIGHT_USER_ID, userId);
        values.put(COL_DATE, date.toString());
        values.put(COL_WEIGHT, weight);
        return dbHelper.getWritableDatabase().insertOrThrow(TABLE_WEIGHTS, null, values);
    }

    @Override
    public List<WeightEntry> getWeights(long userId) {
        List<WeightEntry> entries = new ArrayList<>();
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        // The weight_id tie-breaker makes "latest" well defined when a user logs two
        // entries on the same date; the original query left that order undefined.
        try (Cursor cursor = db.query(TABLE_WEIGHTS,
                new String[]{COL_WEIGHT_ID, COL_DATE, COL_WEIGHT},
                COL_WEIGHT_USER_ID + " = ?", new String[]{String.valueOf(userId)},
                null, null, COL_DATE + " DESC, " + COL_WEIGHT_ID + " DESC")) {
            while (cursor.moveToNext()) {
                entries.add(new WeightEntry(cursor.getLong(0),
                        LocalDate.parse(cursor.getString(1)), cursor.getDouble(2)));
            }
        }
        return entries;
    }

    @Override
    public boolean deleteWeight(long userId, long weightId) {
        int rows = dbHelper.getWritableDatabase().delete(TABLE_WEIGHTS,
                COL_WEIGHT_ID + " = ? AND " + COL_WEIGHT_USER_ID + " = ?",
                new String[]{String.valueOf(weightId), String.valueOf(userId)});
        return rows > 0;
    }

    @Override
    public Double getGoal(long userId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_GOAL, new String[]{COL_GOAL_WEIGHT},
                COL_GOAL_USER_ID + " = ?", new String[]{String.valueOf(userId)},
                null, null, null, "1")) {
            return cursor.moveToFirst() ? cursor.getDouble(0) : null;
        }
    }

    @Override
    public void setGoal(long userId, double goalWeight) {
        ContentValues values = new ContentValues();
        values.put(COL_GOAL_USER_ID, userId);
        values.put(COL_GOAL_WEIGHT, goalWeight);
        // user_id is UNIQUE, so REPLACE turns this into a single-statement upsert. The
        // original ran a query and then a separate insert or update.
        dbHelper.getWritableDatabase().insertWithOnConflict(TABLE_GOAL, null, values,
                SQLiteDatabase.CONFLICT_REPLACE);
    }
}
