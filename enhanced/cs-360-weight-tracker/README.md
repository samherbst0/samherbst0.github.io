# Weight Tracker: CS 499 Enhancement One (Software Design and Engineering)

An Android app (Java, SQLite) for logging daily weights against a goal weight, first built
for CS-360 Mobile Architecture and Programming and enhanced for the CS 499 Computer
Science Capstone at SNHU.

## What changed

| Area | Original (CS-360) | Enhanced (CS 499) |
|---|---|---|
| Architecture | All logic in two Activities; `MainActivity` was 421 lines covering UI, parsing, database, goals, and SMS | MVVM: Activities draw the screen; `LoginViewModel` and `WeightViewModel` hold logic; repositories are the only classes that touch SQLite |
| Passwords | Stored and compared as plain text | Salted PBKDF2-HMAC-SHA256 (600,000 iterations, 128-bit random salt per user, constant-time comparison) |
| Input validation | Only caught `NumberFormatException`; accepted 5,000 lb, negative weights, "NaN", "Infinity", and future dates | `WeightValidator` (50–1,000 lb, no future dates), `CredentialValidator` (username rules, 8-character minimum password), `PhoneValidator`; each error shown on its field |
| Schema upgrades | `onUpgrade` dropped every table, deleting all data | Version 2 migration rebuilds the users table, hashes existing passwords, and keeps every user, weight, and goal |
| Threading | Every query ran on the UI thread | One background `ExecutorService`; results return through `LiveData` |
| SMS alerts | Sent to a hard-coded test number; phone number and message written to the system log | Number is a per-user setting in the goal dialog; permission requested only when the user turns SMS on; no personal data logged |
| Data access | `deleteWeight` deleted any entry ID, whatever user owned it | Every query is scoped to the signed-in user |
| Tests | Template placeholders only | 55 JVM unit tests plus 2 on-device database tests |

## Project layout

```
app/src/main/java/com/samherbst/weighttracker/
├── WeightTrackerApp.java          Builds shared objects (manual dependency injection)
├── data/                          Model and data layer
│   ├── DatabaseHelper.java        Schema and v1→v2 migration
│   ├── UserRepository.java        Interface  ─┐ view models depend on these,
│   ├── WeightRepository.java      Interface  ─┘ so tests can use in-memory fakes
│   ├── SqliteUserRepository.java
│   ├── SqliteWeightRepository.java
│   ├── User.java, WeightEntry.java
├── security/PasswordHasher.java
├── validation/                    Pure Java, no Android dependencies
│   ├── WeightValidator.java, CredentialValidator.java, PhoneValidator.java
│   └── ValidationResult.java
└── ui/
    ├── Event.java                 One-time LiveData events (no repeats on rotation)
    ├── ViewModelFactory.java
    ├── login/  LoginActivity.java, LoginViewModel.java
    └── main/   MainActivity.java, WeightViewModel.java, WeightAdapter.java
```

## Running the tests

From the project root (or with Android Studio's Run button on each test file):

```bash
./gradlew testDebugUnitTest            # 55 JVM unit tests, no emulator needed
./gradlew connectedDebugAndroidTest    # 2 database tests; start an emulator first
```

* `security/PasswordHasherTest`: hash format, salting, wrong passwords, malformed values
* `validation/WeightValidatorTest`, `CredentialAndPhoneValidatorTest`: boundaries and bad input
* `ui/LoginViewModelTest`, `ui/WeightViewModelTest`: view-model logic with fake repositories
* `androidTest/.../DatabaseMigrationTest`: builds a real version-1 database and upgrades it

## Requirements

* Android Studio with Android SDK 36
* `minSdk` raised from 24 to 26 (Android 8.0). API 26 is the first release that
  guarantees `PBKDF2WithHmacSHA256`, `java.time`, and `java.util.Base64`.
