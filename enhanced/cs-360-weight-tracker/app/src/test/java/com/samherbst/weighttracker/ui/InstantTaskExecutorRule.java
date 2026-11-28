package com.samherbst.weighttracker.ui;

import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;

import org.junit.rules.TestWatcher;
import org.junit.runner.Description;

/**
 * Makes LiveData deliver values immediately on the test thread. On a phone, LiveData
 * hands values to Android's main thread, which does not exist in a JVM unit test.
 * Same approach as {@code androidx.arch.core:core-testing}'s rule of the same name,
 * written out here so the project needs no extra test dependency.
 */
public class InstantTaskExecutorRule extends TestWatcher {

    @Override
    protected void starting(Description description) {
        ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
            @Override
            public void executeOnDiskIO(Runnable runnable) {
                runnable.run();
            }

            @Override
            public void postToMainThread(Runnable runnable) {
                runnable.run();
            }

            @Override
            public boolean isMainThread() {
                return true;
            }
        });
    }

    @Override
    protected void finished(Description description) {
        ArchTaskExecutor.getInstance().setDelegate(null);
    }
}
