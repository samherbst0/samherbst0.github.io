package com.samherbst.weighttracker;

import android.app.Application;

import com.samherbst.weighttracker.data.DatabaseHelper;
import com.samherbst.weighttracker.data.SqliteUserRepository;
import com.samherbst.weighttracker.data.SqliteWeightRepository;
import com.samherbst.weighttracker.data.UserRepository;
import com.samherbst.weighttracker.data.WeightRepository;
import com.samherbst.weighttracker.security.PasswordHasher;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Builds the app's shared objects once and hands them out. This is simple manual
 * dependency injection: each class receives what it needs through its constructor
 * instead of creating it, which is what lets tests pass in fakes.
 *
 * <p>Previously each activity created its own {@code DatabaseHelper}.
 */
public class WeightTrackerApp extends Application {

    private PasswordHasher passwordHasher;
    private UserRepository userRepository;
    private WeightRepository weightRepository;
    private ExecutorService ioExecutor;

    @Override
    public void onCreate() {
        super.onCreate();
        passwordHasher = new PasswordHasher();
        DatabaseHelper dbHelper = new DatabaseHelper(this, passwordHasher);
        userRepository = new SqliteUserRepository(dbHelper);
        weightRepository = new SqliteWeightRepository(dbHelper);
        // One background thread for all database work. A single thread also serializes
        // writes, so two quick taps cannot interleave their inserts.
        ioExecutor = Executors.newSingleThreadExecutor();
    }

    public PasswordHasher getPasswordHasher() {
        return passwordHasher;
    }

    public UserRepository getUserRepository() {
        return userRepository;
    }

    public WeightRepository getWeightRepository() {
        return weightRepository;
    }

    public ExecutorService getIoExecutor() {
        return ioExecutor;
    }
}
