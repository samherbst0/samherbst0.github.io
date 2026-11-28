package com.samherbst.weighttracker.ui;

import com.samherbst.weighttracker.data.WeightEntry;
import com.samherbst.weighttracker.ui.FakeRepositories.FakeUserRepository;
import com.samherbst.weighttracker.ui.FakeRepositories.FakeWeightRepository;
import com.samherbst.weighttracker.ui.main.WeightViewModel;
import com.samherbst.weighttracker.ui.main.WeightViewModel.EntryErrors;
import com.samherbst.weighttracker.ui.main.WeightViewModel.GoalErrors;
import com.samherbst.weighttracker.ui.main.WeightViewModel.Message;
import com.samherbst.weighttracker.validation.PhoneValidator.PhoneError;
import com.samherbst.weighttracker.validation.WeightValidator.DateError;
import com.samherbst.weighttracker.validation.WeightValidator.WeightError;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class WeightViewModelTest {

    @Rule
    public InstantTaskExecutorRule instantLiveData = new InstantTaskExecutorRule();

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 11);

    private FakeUserRepository users;
    private FakeWeightRepository weights;
    private WeightViewModel viewModel;
    private long userId;

    @Before
    public void setUp() {
        users = new FakeUserRepository();
        weights = new FakeWeightRepository();
        userId = users.createUser("demo", "hash");
        // Runnable::run executes background work immediately, so each test is synchronous.
        viewModel = new WeightViewModel(weights, users, Runnable::run, () -> TODAY);
        viewModel.start(userId);
    }

    @Test
    public void start_withNoDataShowsEmptyState() {
        assertTrue(viewModel.getEntries().getValue().isEmpty());
        assertNull(viewModel.getCurrentWeight().getValue());
        assertNull(viewModel.getGoalWeight().getValue());
    }

    @Test
    public void addWeight_validEntryIsSavedAndListRefreshes() {
        EntryErrors errors = viewModel.addWeight("180.4", TODAY);

        assertTrue(errors.isValid());
        assertEquals(1, viewModel.getEntries().getValue().size());
        assertEquals(180.4, viewModel.getCurrentWeight().getValue(), 0.0);
        assertEquals(Message.WEIGHT_ADDED, viewModel.getMessages().getValue().peekContent());
    }

    @Test
    public void addWeight_invalidInputIsNotSaved() {
        EntryErrors errors = viewModel.addWeight("5000", TODAY.plusDays(2));

        assertFalse(errors.isValid());
        assertEquals(WeightError.TOO_HIGH, errors.weightError);
        assertEquals(DateError.IN_FUTURE, errors.dateError);
        assertTrue("nothing should reach the repository", weights.entries.isEmpty());
    }

    @Test
    public void currentWeight_isNewestDateNotNewestInsert() {
        viewModel.addWeight("185", TODAY);
        viewModel.addWeight("190", TODAY.minusDays(7));   // back-dated entry added later

        List<WeightEntry> list = viewModel.getEntries().getValue();
        assertEquals(TODAY, list.get(0).getDate());
        assertEquals(185.0, viewModel.getCurrentWeight().getValue(), 0.0);
    }

    @Test
    public void saveGoal_setsThenUpdates() {
        GoalErrors errors = viewModel.saveGoal("170", "");
        assertTrue(errors.isValid());
        assertEquals(170.0, viewModel.getGoalWeight().getValue(), 0.0);
        assertEquals(Message.GOAL_SET, viewModel.getMessages().getValue().peekContent());

        viewModel.saveGoal("165", "");
        assertEquals(165.0, viewModel.getGoalWeight().getValue(), 0.0);
        assertEquals(Message.GOAL_UPDATED, viewModel.getMessages().getValue().peekContent());
    }

    @Test
    public void saveGoal_storesNormalizedPhone() {
        viewModel.saveGoal("170", "(555) 123-4567");
        assertEquals("5551234567", viewModel.getSmsPhone().getValue());
    }

    @Test
    public void saveGoal_rejectsBadGoalAndBadPhone() {
        GoalErrors errors = viewModel.saveGoal("-5", "12345");

        assertEquals(WeightError.TOO_LOW, errors.goalError);
        assertEquals(PhoneError.WRONG_LENGTH, errors.phoneError);
        assertTrue(weights.goals.isEmpty());
    }

    @Test
    public void goalReached_firesWithPhoneWhenNewestEntryHitsGoal() {
        viewModel.saveGoal("170", "5551234567");
        viewModel.addWeight("172", TODAY.minusDays(1));
        assertNull("above goal: no alert", viewModel.getGoalReached().getValue());

        viewModel.addWeight("169.5", TODAY);

        WeightViewModel.GoalReached reached = viewModel.getGoalReached().getValue().peekContent();
        assertEquals("5551234567", reached.phone);
        assertEquals("demo", reached.username);
    }

    @Test
    public void goalReached_doesNotFireForBackdatedEntry() {
        viewModel.saveGoal("170", "");
        viewModel.addWeight("180", TODAY);
        viewModel.addWeight("165", TODAY.minusDays(30));   // old low weight, not current

        assertNull(viewModel.getGoalReached().getValue());
    }

    @Test
    public void goalReached_withNoPhoneStillFiresForInAppAlert() {
        viewModel.saveGoal("170", "");
        viewModel.addWeight("170", TODAY);

        assertEquals("", viewModel.getGoalReached().getValue().peekContent().phone);
    }

    @Test
    public void deleteWeight_removesEntryAndUpdatesCurrent() {
        viewModel.addWeight("180", TODAY.minusDays(1));
        viewModel.addWeight("178", TODAY);
        WeightEntry newest = viewModel.getEntries().getValue().get(0);

        viewModel.deleteWeight(newest);

        assertEquals(1, viewModel.getEntries().getValue().size());
        assertEquals(180.0, viewModel.getCurrentWeight().getValue(), 0.0);
        assertEquals(Message.WEIGHT_DELETED, viewModel.getMessages().getValue().peekContent());
    }

    @Test
    public void deleteWeight_cannotDeleteAnotherUsersEntry() {
        long otherUser = users.createUser("other", "hash");
        long otherEntryId = weights.addWeight(otherUser, TODAY, 200);

        viewModel.deleteWeight(new WeightEntry(otherEntryId, TODAY, 200));

        assertEquals(1, weights.getWeights(otherUser).size());
        assertEquals(Message.SAVE_FAILED, viewModel.getMessages().getValue().peekContent());
    }

    @Test
    public void storageFailure_isReportedInsteadOfCrashing() {
        weights.failWrites = true;

        EntryErrors errors = viewModel.addWeight("180", TODAY);

        assertTrue(errors.isValid());
        assertEquals(Message.SAVE_FAILED, viewModel.getMessages().getValue().peekContent());
    }

    @Test
    public void start_twiceForSameUserDoesNotReload() {
        viewModel.addWeight("180", TODAY);
        weights.entries.clear();   // if start() reloaded, the list would become empty

        viewModel.start(userId);

        assertEquals(1, viewModel.getEntries().getValue().size());
    }
}
