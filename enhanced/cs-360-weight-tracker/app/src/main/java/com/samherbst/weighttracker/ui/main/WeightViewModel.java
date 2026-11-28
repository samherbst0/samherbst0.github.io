package com.samherbst.weighttracker.ui.main;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.samherbst.weighttracker.data.User;
import com.samherbst.weighttracker.data.UserRepository;
import com.samherbst.weighttracker.data.WeightEntry;
import com.samherbst.weighttracker.data.WeightRepository;
import com.samherbst.weighttracker.ui.Event;
import com.samherbst.weighttracker.validation.PhoneValidator;
import com.samherbst.weighttracker.validation.PhoneValidator.PhoneError;
import com.samherbst.weighttracker.validation.ValidationResult;
import com.samherbst.weighttracker.validation.WeightValidator;
import com.samherbst.weighttracker.validation.WeightValidator.DateError;
import com.samherbst.weighttracker.validation.WeightValidator.WeightError;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

/**
 * State and logic for the main screen, moved out of the original 421-line
 * {@code MainActivity}. It holds the user's entries, current weight, goal, and SMS
 * number as LiveData, validates input, and decides when a goal has been reached.
 *
 * <p>All database work runs on {@code ioExecutor}; results come back with
 * {@code postValue}. The original ran every query on the UI thread.
 *
 * <p>Sending the SMS stays in the activity because it needs a {@code Context} and a
 * runtime permission. This class decides <em>whether</em> to notify; the activity
 * decides <em>how</em>.
 */
public class WeightViewModel extends ViewModel {

    /** Messages the screen can show; the activity maps each to a string resource. */
    public enum Message {
        WEIGHT_ADDED,
        WEIGHT_DELETED,
        GOAL_SET,
        GOAL_UPDATED,
        SAVE_FAILED
    }

    /** Field errors for the add-weight dialog. Both null means the input was accepted. */
    public static final class EntryErrors {
        public final WeightError weightError;
        public final DateError dateError;

        EntryErrors(WeightError weightError, DateError dateError) {
            this.weightError = weightError;
            this.dateError = dateError;
        }

        public boolean isValid() {
            return weightError == null && dateError == null;
        }
    }

    /** Field errors for the goal dialog. Both null means the input was accepted. */
    public static final class GoalErrors {
        public final WeightError goalError;
        public final PhoneError phoneError;

        GoalErrors(WeightError goalError, PhoneError phoneError) {
            this.goalError = goalError;
            this.phoneError = phoneError;
        }

        public boolean isValid() {
            return goalError == null && phoneError == null;
        }
    }

    /** Sent when a new entry reaches the goal. {@code phone} is empty if SMS is off. */
    public static final class GoalReached {
        public final String username;
        public final String phone;

        GoalReached(String username, String phone) {
            this.username = username;
            this.phone = phone;
        }
    }

    private final WeightRepository weightRepository;
    private final UserRepository userRepository;
    private final Executor ioExecutor;
    private final Supplier<LocalDate> today;

    private final MutableLiveData<List<WeightEntry>> entries =
            new MutableLiveData<>(Collections.emptyList());
    private final MutableLiveData<Double> currentWeight = new MutableLiveData<>();
    private final MutableLiveData<Double> goalWeight = new MutableLiveData<>();
    private final MutableLiveData<String> smsPhone = new MutableLiveData<>("");
    private final MutableLiveData<Event<Message>> messages = new MutableLiveData<>();
    private final MutableLiveData<Event<GoalReached>> goalReached = new MutableLiveData<>();

    private long userId = -1;

    public WeightViewModel(WeightRepository weightRepository, UserRepository userRepository,
                           Executor ioExecutor, Supplier<LocalDate> today) {
        this.weightRepository = weightRepository;
        this.userRepository = userRepository;
        this.ioExecutor = ioExecutor;
        this.today = today;
    }

    /**
     * Binds this view model to a user and loads their data. Safe to call again after a
     * rotation: the second call for the same user does nothing.
     */
    public void start(long userId) {
        if (this.userId == userId) {
            return;
        }
        this.userId = userId;
        refresh();
    }

    public LiveData<List<WeightEntry>> getEntries() {
        return entries;
    }

    /** Most recent weight, or null when there are no entries. */
    public LiveData<Double> getCurrentWeight() {
        return currentWeight;
    }

    /** Goal weight, or null when none is set. */
    public LiveData<Double> getGoalWeight() {
        return goalWeight;
    }

    public LiveData<String> getSmsPhone() {
        return smsPhone;
    }

    public LiveData<Event<Message>> getMessages() {
        return messages;
    }

    public LiveData<Event<GoalReached>> getGoalReached() {
        return goalReached;
    }

    /**
     * Validates a new entry. If it is valid, saves it in the background and returns no
     * errors, so the dialog can close. If not, returns the errors and saves nothing, so
     * the dialog stays open and shows them.
     */
    public EntryErrors addWeight(String rawWeight, LocalDate date) {
        ValidationResult<Double, WeightError> weight = WeightValidator.validateWeight(rawWeight);
        ValidationResult<LocalDate, DateError> checkedDate =
                WeightValidator.validateDate(date, today.get());
        EntryErrors errors = new EntryErrors(weight.getError(), checkedDate.getError());
        if (!errors.isValid()) {
            return errors;
        }

        final long uid = userId;
        final double value = weight.getValue();
        ioExecutor.execute(() -> {
            try {
                long newId = weightRepository.addWeight(uid, date, value);
                messages.postValue(new Event<>(Message.WEIGHT_ADDED));
                checkGoalReached(uid, newId, value);
            } catch (RuntimeException e) {
                messages.postValue(new Event<>(Message.SAVE_FAILED));
            }
            loadInto(uid);
        });
        return errors;
    }

    /**
     * Validates and saves the goal weight and the SMS number together, since both are
     * edited in the goal dialog.
     */
    public GoalErrors saveGoal(String rawGoal, String rawPhone) {
        ValidationResult<Double, WeightError> goal = WeightValidator.validateWeight(rawGoal);
        ValidationResult<String, PhoneError> phone = PhoneValidator.normalize(rawPhone);
        GoalErrors errors = new GoalErrors(goal.getError(), phone.getError());
        if (!errors.isValid()) {
            return errors;
        }

        final long uid = userId;
        final boolean hadGoal = goalWeight.getValue() != null;
        ioExecutor.execute(() -> {
            try {
                weightRepository.setGoal(uid, goal.getValue());
                userRepository.updateSmsPhone(uid, phone.getValue());
                messages.postValue(new Event<>(hadGoal ? Message.GOAL_UPDATED : Message.GOAL_SET));
            } catch (RuntimeException e) {
                messages.postValue(new Event<>(Message.SAVE_FAILED));
            }
            loadInto(uid);
        });
        return errors;
    }

    public void deleteWeight(WeightEntry entry) {
        final long uid = userId;
        ioExecutor.execute(() -> {
            boolean deleted;
            try {
                deleted = weightRepository.deleteWeight(uid, entry.getId());
            } catch (RuntimeException e) {
                deleted = false;
            }
            messages.postValue(new Event<>(deleted ? Message.WEIGHT_DELETED : Message.SAVE_FAILED));
            loadInto(uid);
        });
    }

    /** Reloads everything for the current user. */
    public void refresh() {
        final long uid = userId;
        ioExecutor.execute(() -> loadInto(uid));
    }

    // ---- Background-thread helpers ----

    /**
     * The goal counts as reached when the new entry is now the user's most recent entry
     * and it is at or below the goal. The original checked only the second condition, so
     * back-dating an old low weight would also trigger an alert.
     */
    private void checkGoalReached(long uid, long newEntryId, double newWeight) {
        Double goal = weightRepository.getGoal(uid);
        if (goal == null || newWeight > goal) {
            return;
        }
        List<WeightEntry> all = weightRepository.getWeights(uid);
        if (all.isEmpty() || all.get(0).getId() != newEntryId) {
            return;
        }
        User user = userRepository.findById(uid);
        String phone = user == null ? "" : user.getSmsPhone();
        String name = user == null ? "" : user.getUsername();
        goalReached.postValue(new Event<>(new GoalReached(name, phone)));
    }

    private void loadInto(long uid) {
        List<WeightEntry> list = weightRepository.getWeights(uid);
        entries.postValue(Collections.unmodifiableList(list));
        currentWeight.postValue(list.isEmpty() ? null : list.get(0).getWeight());
        goalWeight.postValue(weightRepository.getGoal(uid));
        User user = userRepository.findById(uid);
        if (user != null) {
            smsPhone.postValue(user.getSmsPhone());
        }
    }
}
