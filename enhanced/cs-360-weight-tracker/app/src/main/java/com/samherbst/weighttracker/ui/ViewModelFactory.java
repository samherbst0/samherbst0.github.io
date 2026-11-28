package com.samherbst.weighttracker.ui;

import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.samherbst.weighttracker.WeightTrackerApp;
import com.samherbst.weighttracker.ui.login.LoginViewModel;
import com.samherbst.weighttracker.ui.main.WeightViewModel;

import java.time.LocalDate;

/**
 * Creates view models with their dependencies from {@link WeightTrackerApp}. Android
 * keeps the created view model alive across rotations, so its state is not reloaded.
 */
public class ViewModelFactory implements ViewModelProvider.Factory {

    private final WeightTrackerApp app;

    public ViewModelFactory(WeightTrackerApp app) {
        this.app = app;
    }

    @NonNull
    @Override
    @SuppressWarnings("unchecked")
    public <T extends ViewModel> T create(@NonNull Class<T> modelClass) {
        if (modelClass.isAssignableFrom(LoginViewModel.class)) {
            return (T) new LoginViewModel(app.getUserRepository(), app.getPasswordHasher(),
                    app.getIoExecutor());
        }
        if (modelClass.isAssignableFrom(WeightViewModel.class)) {
            return (T) new WeightViewModel(app.getWeightRepository(), app.getUserRepository(),
                    app.getIoExecutor(), LocalDate::now);
        }
        throw new IllegalArgumentException("Unknown ViewModel: " + modelClass.getName());
    }
}
