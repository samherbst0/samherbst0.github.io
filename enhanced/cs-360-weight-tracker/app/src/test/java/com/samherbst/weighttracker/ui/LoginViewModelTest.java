package com.samherbst.weighttracker.ui;

import com.samherbst.weighttracker.data.User;
import com.samherbst.weighttracker.security.PasswordHasher;
import com.samherbst.weighttracker.ui.FakeRepositories.FakeUserRepository;
import com.samherbst.weighttracker.ui.login.LoginViewModel;
import com.samherbst.weighttracker.ui.login.LoginViewModel.Message;
import com.samherbst.weighttracker.validation.CredentialValidator.CredentialError;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LoginViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantLiveData = new InstantTaskExecutorRule();

    private FakeUserRepository users;
    private PasswordHasher hasher;
    private QueuedExecutor executor;
    private LoginViewModel viewModel;

    /** Holds background tasks until the test runs them, so "in progress" can be checked. */
    static class QueuedExecutor implements Executor {
        final List<Runnable> pending = new ArrayList<>();

        @Override
        public void execute(Runnable task) {
            pending.add(task);
        }

        void runAll() {
            while (!pending.isEmpty()) {
                pending.remove(0).run();
            }
        }
    }

    @Before
    public void setUp() {
        users = new FakeUserRepository();
        hasher = new PasswordHasher(1_000, new SecureRandom());
        executor = new QueuedExecutor();
        viewModel = new LoginViewModel(users, hasher, executor);
    }

    @Test
    public void createAccount_storesHashNotPassword() {
        viewModel.createAccount("demo", "demo1234");
        executor.runAll();

        assertEquals(Message.ACCOUNT_CREATED, viewModel.getMessages().getValue().peekContent());
        User stored = users.findByUsername("demo");
        assertNotEquals("demo1234", stored.getPasswordHash());
        assertTrue(hasher.verify("demo1234", stored.getPasswordHash()));
    }

    @Test
    public void createAccount_duplicateUsernameIsRejected() {
        viewModel.createAccount("demo", "demo1234");
        executor.runAll();
        viewModel.createAccount("demo", "different99");
        executor.runAll();

        assertEquals(Message.ACCOUNT_EXISTS, viewModel.getMessages().getValue().peekContent());
        assertEquals(1, users.users.size());
    }

    @Test
    public void createAccount_shortPasswordFailsBeforeAnyBackgroundWork() {
        viewModel.createAccount("demo", "short");

        assertEquals(CredentialError.PASSWORD_TOO_SHORT,
                viewModel.getInputErrors().getValue().peekContent());
        assertTrue("no database work should be queued", executor.pending.isEmpty());
    }

    @Test
    public void login_succeedsWithCorrectPassword() {
        users.createUser("demo", hasher.hash("demo1234"));

        viewModel.login("demo", "demo1234");
        executor.runAll();

        assertEquals("demo", viewModel.getLoggedInUser().getValue().peekContent().getUsername());
    }

    @Test
    public void login_trimsUsername() {
        users.createUser("demo", hasher.hash("demo1234"));

        viewModel.login("  demo ", "demo1234");
        executor.runAll();

        assertEquals("demo", viewModel.getLoggedInUser().getValue().peekContent().getUsername());
    }

    @Test
    public void login_failsWithWrongPassword() {
        users.createUser("demo", hasher.hash("demo1234"));

        viewModel.login("demo", "wrongpass");
        executor.runAll();

        assertNull(viewModel.getLoggedInUser().getValue());
        assertEquals(Message.LOGIN_FAILED, viewModel.getMessages().getValue().peekContent());
    }

    @Test
    public void login_unknownUserGivesSameMessageAsWrongPassword() {
        // The response must not reveal whether the username exists.
        viewModel.login("nobody", "whatever1");
        executor.runAll();

        assertEquals(Message.LOGIN_FAILED, viewModel.getMessages().getValue().peekContent());
    }

    @Test
    public void login_emptyFieldsAreRejectedImmediately() {
        viewModel.login("", "");

        assertEquals(CredentialError.USERNAME_EMPTY,
                viewModel.getInputErrors().getValue().peekContent());
        assertTrue(executor.pending.isEmpty());
    }

    @Test
    public void loading_isTrueWhileWorkingAndBlocksDoubleTaps() {
        users.createUser("demo", hasher.hash("demo1234"));

        viewModel.login("demo", "demo1234");
        assertTrue(viewModel.isLoading().getValue());

        viewModel.login("demo", "demo1234");   // second tap while busy
        assertEquals("second tap must be ignored", 1, executor.pending.size());

        executor.runAll();
        assertFalse(viewModel.isLoading().getValue());
    }

    @Test
    public void event_isDeliveredOnlyOnce() {
        viewModel.login("", "");
        Event<CredentialError> event = viewModel.getInputErrors().getValue();

        assertEquals(CredentialError.USERNAME_EMPTY, event.getContentIfNotHandled());
        assertNull("a rotated screen must not show the error again", event.getContentIfNotHandled());
    }
}
