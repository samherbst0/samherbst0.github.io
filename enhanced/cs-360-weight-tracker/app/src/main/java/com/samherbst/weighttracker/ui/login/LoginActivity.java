package com.samherbst.weighttracker.ui.login;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.samherbst.weighttracker.R;
import com.samherbst.weighttracker.WeightTrackerApp;
import com.samherbst.weighttracker.data.User;
import com.samherbst.weighttracker.ui.ViewModelFactory;
import com.samherbst.weighttracker.ui.main.MainActivity;
import com.samherbst.weighttracker.validation.CredentialValidator.CredentialError;

/**
 * The login screen's view layer. It draws the screen, forwards taps to
 * {@link LoginViewModel}, and shows what the view model reports. It no longer reads the
 * database or decides whether a login is valid.
 */
public class LoginActivity extends AppCompatActivity {

    private TextInputLayout usernameLayout;
    private TextInputLayout passwordLayout;
    private TextInputEditText usernameInput;
    private TextInputEditText passwordInput;
    private MaterialButton loginButton;
    private MaterialButton createAccountButton;

    private LoginViewModel viewModel;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        usernameLayout = findViewById(R.id.usernameLayout);
        passwordLayout = findViewById(R.id.passwordLayout);
        usernameInput = findViewById(R.id.usernameInput);
        passwordInput = findViewById(R.id.passwordInput);
        loginButton = findViewById(R.id.loginButton);
        createAccountButton = findViewById(R.id.createAccountButton);

        viewModel = new ViewModelProvider(this,
                new ViewModelFactory((WeightTrackerApp) getApplication()))
                .get(LoginViewModel.class);

        loginButton.setOnClickListener(v -> {
            clearErrors();
            viewModel.login(text(usernameInput), text(passwordInput));
        });
        createAccountButton.setOnClickListener(v -> {
            clearErrors();
            viewModel.createAccount(text(usernameInput), text(passwordInput));
        });

        observeViewModel();
    }

    private void observeViewModel() {
        // Disable both buttons while the background work (hashing) runs, so a second tap
        // cannot start a second request.
        viewModel.isLoading().observe(this, loading -> {
            boolean enabled = !Boolean.TRUE.equals(loading);
            loginButton.setEnabled(enabled);
            createAccountButton.setEnabled(enabled);
        });

        viewModel.getInputErrors().observe(this, event -> {
            CredentialError error = event.getContentIfNotHandled();
            if (error != null) {
                showInputError(error);
            }
        });

        viewModel.getMessages().observe(this, event -> {
            LoginViewModel.Message message = event.getContentIfNotHandled();
            if (message == null) {
                return;
            }
            switch (message) {
                case LOGIN_FAILED:
                    toast(R.string.login_failed);
                    break;
                case ACCOUNT_EXISTS:
                    usernameLayout.setError(getString(R.string.account_exists));
                    break;
                case ACCOUNT_CREATED:
                    toast(R.string.account_created);
                    passwordInput.setText("");
                    passwordInput.requestFocus();
                    break;
            }
        });

        viewModel.getLoggedInUser().observe(this, event -> {
            User user = event.getContentIfNotHandled();
            if (user != null) {
                openMainScreen(user);
            }
        });
    }

    private void showInputError(CredentialError error) {
        switch (error) {
            case USERNAME_EMPTY:
                usernameLayout.setError(getString(R.string.error_username_empty));
                break;
            case USERNAME_LENGTH:
                usernameLayout.setError(getString(R.string.error_username_length));
                break;
            case USERNAME_CHARACTERS:
                usernameLayout.setError(getString(R.string.error_username_characters));
                break;
            case PASSWORD_EMPTY:
                passwordLayout.setError(getString(R.string.error_password_empty));
                break;
            case PASSWORD_TOO_SHORT:
                passwordLayout.setError(getString(R.string.error_password_too_short));
                break;
            case PASSWORD_TOO_LONG:
                passwordLayout.setError(getString(R.string.error_password_too_long));
                break;
        }
    }

    private void openMainScreen(User user) {
        toast(R.string.login_success);
        Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_USER_ID, user.getId());
        startActivity(intent);
        finish();
    }

    private void clearErrors() {
        usernameLayout.setError(null);
        passwordLayout.setError(null);
    }

    private void toast(@StringRes int message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private static String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }
}
