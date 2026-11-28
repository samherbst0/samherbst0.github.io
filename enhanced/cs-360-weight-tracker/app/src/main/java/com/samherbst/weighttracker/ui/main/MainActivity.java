package com.samherbst.weighttracker.ui.main;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.telephony.SmsManager;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.samherbst.weighttracker.R;
import com.samherbst.weighttracker.WeightTrackerApp;
import com.samherbst.weighttracker.data.WeightEntry;
import com.samherbst.weighttracker.ui.ViewModelFactory;
import com.samherbst.weighttracker.ui.login.LoginActivity;
import com.samherbst.weighttracker.validation.PhoneValidator.PhoneError;
import com.samherbst.weighttracker.validation.WeightValidator.DateError;
import com.samherbst.weighttracker.validation.WeightValidator.WeightError;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The main screen's view layer: it draws the weight list and header, shows dialogs, and
 * sends SMS alerts. Validation, database access, and goal logic now live in
 * {@link WeightViewModel}; this class only observes its LiveData and forwards user
 * actions to it.
 */
public class MainActivity extends AppCompatActivity implements WeightAdapter.OnItemClickListener {

    public static final String EXTRA_USER_ID = "com.samherbst.weighttracker.USER_ID";
    private static final String TAG = "WeightTracker";
    private static final DateTimeFormatter DISPLAY_DATE =
            DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US);

    private TextView currentWeightText;
    private TextView goalWeightText;
    private MaterialButton setGoalButton;
    private RecyclerView weightRecyclerView;
    private LinearLayout emptyStateLayout;

    private WeightAdapter adapter;
    private WeightViewModel viewModel;

    private final ActivityResultLauncher<String> smsPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted ->
                    toast(granted ? R.string.sms_enabled : R.string.sms_disabled));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        long userId = getIntent().getLongExtra(EXTRA_USER_ID, -1L);
        if (userId <= 0) {
            // Defensive: the original carried on with user ID -1 and showed an empty
            // screen. Without a valid user, go back to the login screen instead.
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);
        initializeViews();

        viewModel = new ViewModelProvider(this,
                new ViewModelFactory((WeightTrackerApp) getApplication()))
                .get(WeightViewModel.class);
        observeViewModel();
        viewModel.start(userId);
    }

    private void initializeViews() {
        currentWeightText = findViewById(R.id.currentWeightText);
        goalWeightText = findViewById(R.id.goalWeightText);
        setGoalButton = findViewById(R.id.setGoalButton);
        weightRecyclerView = findViewById(R.id.weightRecyclerView);
        emptyStateLayout = findViewById(R.id.emptyStateLayout);
        FloatingActionButton addWeightFab = findViewById(R.id.addWeightFab);
        MaterialButton addWeightButton = findViewById(R.id.addWeightButton);

        adapter = new WeightAdapter(this);
        weightRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        weightRecyclerView.setHasFixedSize(true);
        weightRecyclerView.setAdapter(adapter);

        setGoalButton.setOnClickListener(v -> showSetGoalDialog());
        addWeightFab.setOnClickListener(v -> showAddWeightDialog());
        addWeightButton.setOnClickListener(v -> showAddWeightDialog());
    }

    private void observeViewModel() {
        viewModel.getEntries().observe(this, entries -> {
            adapter.submitList(entries);
            boolean empty = entries.isEmpty();
            weightRecyclerView.setVisibility(empty ? View.GONE : View.VISIBLE);
            emptyStateLayout.setVisibility(empty ? View.VISIBLE : View.GONE);
        });

        viewModel.getCurrentWeight().observe(this, weight ->
                currentWeightText.setText(formatWeight(weight)));

        viewModel.getGoalWeight().observe(this, goal -> {
            goalWeightText.setText(formatWeight(goal));
            setGoalButton.setText(goal == null ? R.string.set_goal : R.string.edit_goal);
        });

        viewModel.getMessages().observe(this, event -> {
            WeightViewModel.Message message = event.getContentIfNotHandled();
            if (message == null) {
                return;
            }
            switch (message) {
                case WEIGHT_ADDED:
                    toast(R.string.weight_added);
                    break;
                case WEIGHT_DELETED:
                    toast(R.string.weight_deleted);
                    break;
                case GOAL_SET:
                    toast(R.string.goal_set);
                    break;
                case GOAL_UPDATED:
                    toast(R.string.goal_updated);
                    break;
                case SAVE_FAILED:
                    toast(R.string.save_failed);
                    break;
            }
        });

        viewModel.getGoalReached().observe(this, event -> {
            WeightViewModel.GoalReached reached = event.getContentIfNotHandled();
            if (reached != null) {
                notifyGoalReached(reached);
            }
        });
    }

    // ---- Dialogs ----

    private void showAddWeightDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_weight, null);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(dialogView).create();

        TextInputLayout weightLayout = dialogView.findViewById(R.id.weightInputLayout);
        TextInputLayout dateLayout = dialogView.findViewById(R.id.dateInputLayout);
        TextInputEditText weightInput = dialogView.findViewById(R.id.weightInput);
        TextInputEditText dateInput = dialogView.findViewById(R.id.dateInput);
        MaterialButton saveButton = dialogView.findViewById(R.id.saveButton);
        MaterialButton cancelButton = dialogView.findViewById(R.id.cancelButton);

        // One-element array so the date picker's lambda can update the chosen date.
        final LocalDate[] selectedDate = {LocalDate.now()};
        dateInput.setText(DISPLAY_DATE.format(selectedDate[0]));

        dateInput.setOnClickListener(v -> {
            LocalDate current = selectedDate[0];
            DatePickerDialog picker = new DatePickerDialog(this,
                    (view, year, month, day) -> {
                        selectedDate[0] = LocalDate.of(year, month + 1, day);
                        dateInput.setText(DISPLAY_DATE.format(selectedDate[0]));
                        dateLayout.setError(null);
                    },
                    current.getYear(), current.getMonthValue() - 1, current.getDayOfMonth());
            // Stop future dates in the picker; the view model also rejects them.
            picker.getDatePicker().setMaxDate(LocalDate.now()
                    .atStartOfDay(ZoneId.systemDefault()).plusDays(1).toInstant().toEpochMilli() - 1);
            picker.show();
        });

        saveButton.setOnClickListener(v -> {
            WeightViewModel.EntryErrors errors =
                    viewModel.addWeight(text(weightInput), selectedDate[0]);
            weightLayout.setError(errors.weightError == null ? null
                    : getString(weightErrorMessage(errors.weightError)));
            dateLayout.setError(errors.dateError == null ? null
                    : getString(dateErrorMessage(errors.dateError)));
            if (errors.isValid()) {
                dialog.dismiss();
            }
        });
        cancelButton.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void showSetGoalDialog() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_set_goal, null);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(dialogView).create();

        TextView dialogTitle = dialogView.findViewById(R.id.dialogTitle);
        TextInputLayout goalLayout = dialogView.findViewById(R.id.goalWeightInputLayout);
        TextInputEditText goalInput = dialogView.findViewById(R.id.goalWeightInput);
        TextInputLayout phoneLayout = dialogView.findViewById(R.id.phoneInputLayout);
        TextInputEditText phoneInput = dialogView.findViewById(R.id.phoneInput);
        MaterialButton saveButton = dialogView.findViewById(R.id.saveButton);
        MaterialButton cancelButton = dialogView.findViewById(R.id.cancelButton);

        Double existingGoal = viewModel.getGoalWeight().getValue();
        if (existingGoal != null) {
            dialogTitle.setText(R.string.update_goal_weight);
            goalInput.setText(String.format(Locale.US, "%.1f", existingGoal));
        } else {
            dialogTitle.setText(R.string.set_goal_weight);
        }
        phoneInput.setText(viewModel.getSmsPhone().getValue());

        saveButton.setOnClickListener(v -> {
            String phone = text(phoneInput);
            WeightViewModel.GoalErrors errors = viewModel.saveGoal(text(goalInput), phone);
            goalLayout.setError(errors.goalError == null ? null
                    : getString(weightErrorMessage(errors.goalError)));
            phoneLayout.setError(errors.phoneError == null ? null
                    : getString(phoneErrorMessage(errors.phoneError)));
            if (errors.isValid()) {
                dialog.dismiss();
                // Ask for SMS permission only when the user actually turns SMS alerts on,
                // instead of on every launch as the original did.
                if (!phone.trim().isEmpty() && !hasSmsPermission()) {
                    smsPermissionLauncher.launch(Manifest.permission.SEND_SMS);
                }
            }
        });
        cancelButton.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    @Override
    public void onDeleteClick(WeightEntry entry) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.confirm_delete)
                .setMessage(R.string.confirm_delete_message)
                .setPositiveButton(R.string.yes, (d, which) -> viewModel.deleteWeight(entry))
                .setNegativeButton(R.string.no, null)
                .show();
    }

    // ---- Goal notification ----

    private void notifyGoalReached(WeightViewModel.GoalReached reached) {
        if (!reached.phone.isEmpty() && hasSmsPermission()) {
            sendGoalReachedSms(reached);
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.goal_reached_title)
                .setMessage(R.string.goal_reached)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    @SuppressWarnings("deprecation") // getDefault() is used only below API 31
    private void sendGoalReachedSms(WeightViewModel.GoalReached reached) {
        try {
            SmsManager smsManager = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    ? getSystemService(SmsManager.class)
                    : SmsManager.getDefault();
            String message = getString(R.string.sms_goal_message, reached.username);
            smsManager.sendTextMessage(reached.phone, null, message, null, null);
            toast(R.string.sms_sent);
        } catch (RuntimeException e) {
            // Log the failure type only. The original logged the phone number and full
            // message text, which end up in system logs other tools can read.
            Log.e(TAG, "SMS send failed: " + e.getClass().getSimpleName());
            toast(R.string.sms_failed);
        }
    }

    private boolean hasSmsPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
                == PackageManager.PERMISSION_GRANTED;
    }

    // ---- Error-code-to-message mapping ----

    @StringRes
    private static int weightErrorMessage(WeightError error) {
        switch (error) {
            case EMPTY:
                return R.string.error_weight_empty;
            case NOT_A_NUMBER:
                return R.string.error_weight_not_number;
            case TOO_LOW:
                return R.string.error_weight_too_low;
            case TOO_HIGH:
            default:
                return R.string.error_weight_too_high;
        }
    }

    @StringRes
    private static int dateErrorMessage(DateError error) {
        return error == DateError.IN_FUTURE ? R.string.error_date_future : R.string.error_date_missing;
    }

    @StringRes
    private static int phoneErrorMessage(PhoneError error) {
        return error == PhoneError.INVALID_CHARACTERS
                ? R.string.error_phone_characters : R.string.error_phone_length;
    }

    // ---- Small helpers ----

    private static String formatWeight(Double weight) {
        return weight == null ? "--" : String.format(Locale.US, "%.1f", weight);
    }

    private void toast(@StringRes int message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private static String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }
}
