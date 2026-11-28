package com.samherbst.weighttracker.ui.login;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.samherbst.weighttracker.data.User;
import com.samherbst.weighttracker.data.UserRepository;
import com.samherbst.weighttracker.security.PasswordHasher;
import com.samherbst.weighttracker.ui.Event;
import com.samherbst.weighttracker.validation.CredentialValidator;
import com.samherbst.weighttracker.validation.CredentialValidator.CredentialError;

import java.util.concurrent.Executor;

/**
 * Login and account-creation logic, moved out of {@code LoginActivity}.
 *
 * <p>The activity forwards button taps here and observes the results. This class never
 * touches Android views or the database directly: it works through
 * {@link UserRepository} and runs that work on a background {@link Executor}, because
 * PBKDF2 hashing deliberately takes a noticeable amount of time.
 */
public class LoginViewModel extends ViewModel {

    /** Messages the screen can show. The activity maps each one to a string resource. */
    public enum Message {
        LOGIN_FAILED,
        ACCOUNT_CREATED,
        ACCOUNT_EXISTS
    }

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final Executor ioExecutor;

    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private final MutableLiveData<Event<Message>> messages = new MutableLiveData<>();
    private final MutableLiveData<Event<CredentialError>> inputErrors = new MutableLiveData<>();
    private final MutableLiveData<Event<User>> loggedInUser = new MutableLiveData<>();

    /**
     * A real hash used when the username does not exist, so a failed login takes about
     * as long whether or not the account exists. Otherwise the fast "no such user" path
     * would reveal which usernames are registered. Built lazily on the background thread.
     */
    private volatile String dummyHash;

    public LoginViewModel(UserRepository userRepository, PasswordHasher passwordHasher,
                          Executor ioExecutor) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.ioExecutor = ioExecutor;
    }

    public LiveData<Boolean> isLoading() {
        return loading;
    }

    public LiveData<Event<Message>> getMessages() {
        return messages;
    }

    public LiveData<Event<CredentialError>> getInputErrors() {
        return inputErrors;
    }

    /** Emits the signed-in user once; the activity then opens the main screen. */
    public LiveData<Event<User>> getLoggedInUser() {
        return loggedInUser;
    }

    public void login(String rawUsername, String rawPassword) {
        if (isBusy()) {
            return;
        }
        String username = normalizeUsername(rawUsername);
        String password = normalizePassword(rawPassword);
        CredentialError error = CredentialValidator.validateLogin(username, password);
        if (error != null) {
            inputErrors.setValue(new Event<>(error));
            return;
        }

        loading.setValue(true);
        ioExecutor.execute(() -> {
            User user = userRepository.findByUsername(username);
            boolean ok;
            if (user == null) {
                passwordHasher.verify(password, getDummyHash());
                ok = false;
            } else {
                ok = passwordHasher.verify(password, user.getPasswordHash());
            }
            if (ok) {
                loggedInUser.postValue(new Event<>(user));
            } else {
                messages.postValue(new Event<>(Message.LOGIN_FAILED));
            }
            loading.postValue(false);
        });
    }

    public void createAccount(String rawUsername, String rawPassword) {
        if (isBusy()) {
            return;
        }
        String username = normalizeUsername(rawUsername);
        String password = normalizePassword(rawPassword);
        CredentialError error = CredentialValidator.validateNewAccount(username, password);
        if (error != null) {
            inputErrors.setValue(new Event<>(error));
            return;
        }

        loading.setValue(true);
        ioExecutor.execute(() -> {
            Message result;
            if (userRepository.findByUsername(username) != null) {
                result = Message.ACCOUNT_EXISTS;   // skip the expensive hash
            } else {
                long id = userRepository.createUser(username, passwordHasher.hash(password));
                result = id == UserRepository.USERNAME_TAKEN
                        ? Message.ACCOUNT_EXISTS   // lost a race with another insert
                        : Message.ACCOUNT_CREATED;
            }
            messages.postValue(new Event<>(result));
            loading.postValue(false);
        });
    }

    private boolean isBusy() {
        return Boolean.TRUE.equals(loading.getValue());
    }

    private String getDummyHash() {
        if (dummyHash == null) {
            dummyHash = passwordHasher.hash("dummy-password-for-timing");
        }
        return dummyHash;
    }

    private static String normalizeUsername(String raw) {
        return raw == null ? "" : raw.trim();
    }

    /**
     * Version 1 trimmed passwords before storing them, and the migration hashed those
     * stored values. Trimming here too keeps existing accounts able to sign in.
     */
    private static String normalizePassword(String raw) {
        return raw == null ? "" : raw.trim();
    }
}
