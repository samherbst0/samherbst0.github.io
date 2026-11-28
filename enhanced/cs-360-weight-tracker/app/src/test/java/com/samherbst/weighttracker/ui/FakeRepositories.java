package com.samherbst.weighttracker.ui;

import com.samherbst.weighttracker.data.User;
import com.samherbst.weighttracker.data.UserRepository;
import com.samherbst.weighttracker.data.WeightEntry;
import com.samherbst.weighttracker.data.WeightRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory stand-ins for the SQLite repositories. Because the view models depend on
 * the repository interfaces, tests can swap these in and run on the JVM in milliseconds,
 * with no emulator or database file.
 */
public final class FakeRepositories {

    private FakeRepositories() {
    }

    public static class FakeUserRepository implements UserRepository {
        public final Map<Long, User> users = new HashMap<>();
        private long nextId = 1;

        @Override
        public long createUser(String username, String passwordHash) {
            if (findByUsername(username) != null) {
                return USERNAME_TAKEN;
            }
            long id = nextId++;
            users.put(id, new User(id, username, passwordHash, ""));
            return id;
        }

        @Override
        public User findByUsername(String username) {
            for (User u : users.values()) {
                if (u.getUsername().equals(username)) {
                    return u;
                }
            }
            return null;
        }

        @Override
        public User findById(long userId) {
            return users.get(userId);
        }

        @Override
        public void updateSmsPhone(long userId, String phoneDigits) {
            User u = users.get(userId);
            users.put(userId, new User(u.getId(), u.getUsername(), u.getPasswordHash(), phoneDigits));
        }
    }

    public static class FakeWeightRepository implements WeightRepository {
        public final List<WeightEntry> entries = new ArrayList<>();
        private final Map<Long, Long> entryOwner = new HashMap<>();
        public final Map<Long, Double> goals = new HashMap<>();
        public boolean failWrites;
        private long nextId = 1;

        @Override
        public long addWeight(long userId, LocalDate date, double weight) {
            if (failWrites) {
                throw new RuntimeException("simulated disk failure");
            }
            long id = nextId++;
            entries.add(new WeightEntry(id, date, weight));
            entryOwner.put(id, userId);
            return id;
        }

        @Override
        public List<WeightEntry> getWeights(long userId) {
            List<WeightEntry> result = new ArrayList<>();
            for (WeightEntry e : entries) {
                if (entryOwner.get(e.getId()) == userId) {
                    result.add(e);
                }
            }
            // Same order as the SQL: date descending, then ID descending.
            result.sort(Comparator.comparing(WeightEntry::getDate)
                    .thenComparingLong(WeightEntry::getId).reversed());
            return result;
        }

        @Override
        public boolean deleteWeight(long userId, long weightId) {
            Long owner = entryOwner.get(weightId);
            if (owner == null || owner != userId) {
                return false;
            }
            entryOwner.remove(weightId);
            return entries.removeIf(e -> e.getId() == weightId);
        }

        @Override
        public Double getGoal(long userId) {
            return goals.get(userId);
        }

        @Override
        public void setGoal(long userId, double goalWeight) {
            if (failWrites) {
                throw new RuntimeException("simulated disk failure");
            }
            goals.put(userId, goalWeight);
        }
    }
}
