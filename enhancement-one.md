---
layout: page
title: Software Design
permalink: /enhancement-one/
---

**Enhancement One: Software Design and Engineering**

| | |
|---|---|
| Artifact | Weight Tracker Android app, CS-360 |
| Tools | Java, SQLite, Android, JUnit |
| Enhanced code | [enhanced/cs-360-weight-tracker](https://github.com/samherbst0/samherbst0.github.io/tree/main/enhanced/cs-360-weight-tracker) |
| Original code | [reference/cs-360-weight-tracker](https://github.com/samherbst0/samherbst0.github.io/tree/main/reference/cs-360-weight-tracker) |
| Submitted | Milestone Two, November 2026 |

The narrative below explains why I chose this artifact, how I enhanced it, which course outcomes it shows, and what I learned.

## Artifact Description

The artifact for this enhancement is the Weight Tracker, an Android app I wrote in Java for CS-360, Mobile Architecture and Programming. I built it between November and December 2025 as the course's final project. A user creates an account, logs in, records daily weights in a list, sets a goal weight, and receives an alert by text message when they reach the goal. All data is stored on the phone in an SQLite database. For CS-499, I kept the same screens and features but rebuilt how the app is organized, secured how it handles passwords and input, and added automated tests. The enhanced version is 2.0, and the original is included unchanged next to it so the two can be compared.

## Justification for Inclusion

I chose the Weight Tracker because it is the largest application I built entirely myself, and my code review in Milestone One showed that its problems were problems of design, not just individual bugs. MainActivity was 421 lines long. It drew the screen, parsed input, ran database queries, decided whether the goal was reached, and handled text-message permissions, all in one class. Because of that, none of its logic could be tested without running the whole app on a phone. Passwords were stored and compared as plain text. The only input check caught non-numeric text, so the app accepted a weight of 5,000 pounds, which I demonstrated in my code review video. The database upgrade method dropped every table, so any future schema change would have erased every user’s data. Every query also ran on the user interface thread. These are the issues software design and engineering exist to prevent, which made this artifact a good fit for the category. They also match my work as a quality assurance engineer, where I find weaknesses, fix them, and prove the fixes with evidence.

Several components of the enhanced artifact show my skills in software development. The first is the Model-View-ViewModel (MVVM) architecture. Following Android’s guide to app architecture (Android Developers, n.d.), the activities now only draw the screen and forward user actions. LoginViewModel and WeightViewModel hold the logic and expose the screen’s state through LiveData. Two repository interfaces are the only route to the database. MainActivity no longer contains any database or validation code. The view models receive their dependencies through their constructors, including the background executor and even the source of today’s date, so tests can replace each one.

The second is secure authentication. A new PasswordHasher class uses PBKDF2 with HMAC-SHA256 at 600,000 iterations, the work factor the OWASP Password Storage Cheat Sheet recommends (OWASP Foundation, n.d.). Every user gets a random 128-bit salt, and hashes are compared in constant time. Each stored hash records its own iteration count, so the work factor can be raised later without breaking existing accounts. When someone tries to sign in with a username that does not exist, the app still runs a full hash, so the response time does not reveal which usernames are registered.

The third is defensive programming. Validators for weights, dates, credentials, and phone numbers return error codes rather than text, which keeps them free of Android dependencies and easy to test. The app shows a specific message on the field that needs fixing. A version 2 database migration rebuilds the users table, hashes each existing password, and keeps every user, weight, and goal.

The fourth is automated testing: 55 unit tests that run on a computer in under a second, and two instrumented tests that run on an emulator against a real database. The following table outlines the improvements:

| Area | Original (CS-360) | Enhanced (CS-499) |
|-----------|---------------------------------------------------------|--------------------------------------------------------------|
| Structure | All logic in two activities; MainActivity was 421 lines | MVVM: activities, view models, repository interfaces, SQLite |
| Passwords | Stored and compared as plain text                       | Salted PBKDF2-HMAC-SHA256, 600,000 iterations                |
| Input     | Accepted 5,000 lb, negatives, “NaN,” and future dates   | Validators with a specific error on each field               |
| Upgrades  | onUpgrade dropped every table                           | Version 2 migration keeps all users, weights, and goals      |
| Threading | Every query on the UI thread                            | One background executor; results via LiveData                |
| SMS       | Hard-coded test number; number logged                   | Per-user setting; permission asked in context                |
| Tests     | None                                                    | 55 JVM unit tests, 2 on-device tests                         |

## Course Outcomes

In Module One, I planned for this enhancement to show progress toward two outcomes. The first was Outcome 4, using well-founded techniques and tools to deliver value. I met it with the MVVM refactor, the repository layer, background threading, and JUnit tests that use in-memory fake repositories. The second was Outcome 5, developing a security mindset. I met it with salted PBKDF2 hashing, constant-time comparison, and protection against username enumeration. Reading the code with a security mindset also turned up issues I had not planned for. The delete method removed any entry by its ID, whatever user owned it, and the text-message code wrote the phone number and message to the system log. Both are now fixed.

The enhancement also made progress toward two outcomes I had not tied to it. For Outcome 3, I weighed design trade-offs and documented them in the code. Raising the minimum Android version from 7.0 to 8.0 (API 26) drops support for a small number of older devices, but it guarantees the PBKDF2 algorithm the app needs instead of requiring me to write my own cryptographic code. A single background thread is slower than a pool of threads, but it keeps two quick taps from interleaving their database writes. I also chose to keep SQLiteOpenHelper instead of moving to the Room library, so the migration logic stays visible and the before-and-after comparison stays direct. For Outcome 1, the project now has a README that explains every change and how to run the tests, and its comments explain why the code works as it does. Interfaces and tests make it safe for another developer to change the code. My outcome-coverage plan is unchanged. When I publish the ePortfolio repository, I will still create a GitHub issue for each enhancement and keep the original code in a reference folder.

## Reflection

The most important thing I learned is that architecture determines what can be tested. In the original app, checking whether a weight was valid meant launching the app and typing into a dialog. Once that logic moved into a view model that depends on interfaces, I could test it with fake repositories in milliseconds. Testability is a design decision made at the start, not something added at the end. That changed how I think about my own work in quality assurance, because many hard-to-test systems are hard to test for the same reason this app was.

I also learned that security decisions affect the rest of the design. A 600,000-iteration hash took about 150 milliseconds on my computer and will take longer on a phone. That made background threading a requirement, not just good practice. It also meant disabling the login buttons while a request runs, so a second tap cannot start a second hash. Compatibility created a similar challenge. Version 1 had no minimum password length and trimmed spaces from passwords. If the login screen enforced the new rules, existing users would be locked out. I applied the new rules only when creating an account, and the login screen still accepts passwords created under the old rules.

The hardest technical challenge was the database migration. Removing the plain-text password column meant rebuilding the users table. SQLite requires foreign-key enforcement to be turned off during a rebuild, and that setting cannot change inside a transaction (SQLite, n.d.). Android runs the upgrade method inside a transaction. I solved this by turning on foreign keys only after the database opens, once any migration has finished. I then wrote an instrumented test that creates a database with the original app’s exact SQL, upgrades it, and checks that the account, its weights, and its goal survived and that the old password still works.

Testing LiveData was another challenge. LiveData delivers values on Android’s main thread, which does not exist in a plain Java test, so I wrote a small test rule that makes it deliver values immediately. Finally, I wanted proof that the tests check real behavior, not just that they pass. I deliberately broke the weight range check and the hash comparison, and five tests failed, as they should. Rewriting the code line by line also exposed defects I had missed in my review. For example, Java’s Double.parseDouble accepts the text “NaN” and “Infinity,” so the original validation let them through, and back-dating an old low weight could trigger a goal alert. Refactoring forced me to read every line, and that close reading found problems that a quick review missed.

## References

Android Developers. (n.d.). *Guide to app architecture*. Google. Retrieved November 11, 2026, from <https://developer.android.com/architecture>

OWASP Foundation. (n.d.). *Password storage cheat sheet*. OWASP Cheat Sheet Series. Retrieved November 11, 2026, from <https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html>

SQLite. (n.d.). *ALTER TABLE*. Retrieved November 11, 2026, from <https://www.sqlite.org/lang_altertable.html>
