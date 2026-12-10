package cn.campus.club;

import cn.campus.club.db.ActivityDao;
import cn.campus.club.db.Database;
import cn.campus.club.db.RegistrationDao;
import cn.campus.club.db.UserDao;
import cn.campus.club.model.Models.NewActivity;
import cn.campus.club.model.Models.Registration;
import cn.campus.club.model.Models.Status;
import cn.campus.club.model.Models.User;
import cn.campus.club.service.ActivityService;
import cn.campus.club.service.AuthService;
import cn.campus.club.service.RegistrationService;
import cn.campus.club.service.RuleViolation;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class MySqlVerification {
    private static final String DEMO_PASSWORD = System.getenv("CLUB_DEMO_PASSWORD");
    private final Clock openClock = Clock.fixed(Instant.now(), ZoneId.of("Asia/Shanghai"));
    private final Database database;
    private final ActivityService activities;
    private final RegistrationService registrations;
    private final AuthService auth;
    private final ActivityDao activityDao;
    private final RegistrationDao registrationDao;
    private final List<Long> created = new ArrayList<>();
    private final String label = "联调-" + UUID.randomUUID().toString().substring(0, 8);
    private final LocalDateTime deadline = LocalDateTime.now(openClock).plusHours(1).withNano(0);
    private final LocalDateTime start = deadline.plusHours(1);

    private MySqlVerification(Database database) {
        this.database = database;
        activityDao = new ActivityDao(database);
        registrationDao = new RegistrationDao(database);
        auth = new AuthService(new UserDao(database));
        activities = new ActivityService(activityDao, openClock);
        registrations = new RegistrationService(database, activityDao, registrationDao, openClock);
    }

    public static void main(String[] args) throws Exception {
        if (DEMO_PASSWORD == null || DEMO_PASSWORD.isEmpty()) {
            throw new IllegalArgumentException("Set CLUB_DEMO_PASSWORD to the local demo account password.");
        }
        var verification = new MySqlVerification(Database.load(Path.of(args.length == 0 ? "config.properties" : args[0])));
        try {
            verification.verify();
        } finally {
            verification.cleanUp();
        }
    }

    private void verify() throws Exception {
        User organizer = demoUser("organizer");
        User outsider = demoUser("organizer2");
        User studentA = demoUser("student1");
        User studentB = demoUser("student2");
        User studentC = demoUser("student3");
        rejected(() -> auth.login("student1", "wrong password".toCharArray()), "wrong password");
        long club = activities.clubs(organizer).get(0).id();
        rejected(() -> activities.publish(outsider, form(club, "-unauthorized", 1)), "club ownership");
        rejected(() -> activities.publish(studentA, form(club, "-role", 1)), "student cannot publish");
        rejected(() -> activities.publish(organizer, form(club, "-invalid", 0)), "zero capacity");
        rejected(() -> activities.publish(organizer,
                new NewActivity(club, " ", "教室", "", 1, deadline, start)), "blank title");
        rejected(() -> activities.publish(organizer,
                new NewActivity(club, "时间检查", "教室", "", 1, deadline, deadline.minusMinutes(1))),
                "start before deadline");
        long activity = publish(organizer, form(club, "-报名", 1));
        require(activities.browse(studentA).stream().anyMatch(a -> a.id() == activity), "published activity is visible");
        require(activities.managed(outsider).stream().noneMatch(a -> a.id() == activity), "foreign activity hidden");
        System.out.println("PASS: login, validation, publishing and club ownership");

        require(registrations.signUp(studentA, activity) == Status.CONFIRMED, "first signup confirmed");
        rejected(() -> registrations.signUp(studentA, activity), "duplicate signup");
        require(registrations.signUp(studentB, activity) == Status.WAITLISTED, "student B waitlisted");
        require(registrations.signUp(studentC, activity) == Status.WAITLISTED, "student C waitlisted");
        var a = record(organizer, activity, studentA);
        var b = record(organizer, activity, studentB);
        rejected(() -> registrations.cancel(studentA, activity, b.id()), "cannot cancel for someone else");
        require(!registrations.cancel(studentB, activity, b.id()).promoted(), "waitlist cancellation does not promote");
        require(registrations.signUp(studentB, activity) == Status.WAITLISTED, "rejoined candidate");
        rejected(() -> registrations.cancel(studentB, activity, b.id()), "stale cancellation after rejoining");
        require(registrations.cancel(studentA, activity, a.id()).promoted(), "cancel promotes");
        var c = record(organizer, activity, studentC);
        require(c.status() == Status.CONFIRMED, "earliest active candidate promoted");
        require(record(organizer, activity, studentB).status() == Status.WAITLISTED, "rejoining goes to end");
        require(registrations.history(studentA).stream().anyMatch(r -> r.id() == a.id()
                && r.status() == Status.CANCELLED), "cancellation retained");
        require(registrations.roster(outsider, activity).isEmpty(), "foreign roster hidden");
        System.out.println("PASS: duplicate prevention, cancellation history, waitlist ordering and automatic promotion");

        var closed = new RegistrationService(database, activityDao, registrationDao, clockAt(deadline));
        rejected(() -> closed.signUp(studentA, activity), "exact signup deadline");
        rejected(() -> closed.cancel(studentC, activity, c.id()), "exact cancellation deadline");
        rejected(() -> closed.checkIn(organizer, activity, c.id()), "check-in before start");
        var started = new RegistrationService(database, activityDao, registrationDao, clockAt(start));
        rejected(() -> started.checkIn(outsider, activity, c.id()), "organizer ownership for check-in");
        rejected(() -> started.checkIn(organizer, activity, record(organizer, activity, studentB).id()),
                "waitlisted student cannot check in");
        started.checkIn(organizer, activity, c.id());
        rejected(() -> started.checkIn(organizer, activity, c.id()), "duplicate check-in");
        var summary = activities.managed(organizer).stream().filter(row -> row.id() == activity).findFirst().orElseThrow();
        require(summary.confirmed() == 1 && summary.waiting() == 1 && summary.checkedIn() == 1, "aggregate counts");
        var reopened = new RegistrationService(database, new ActivityDao(database), new RegistrationDao(database),
                clockAt(start));
        require(reopened.history(studentC).stream().anyMatch(r -> r.id() == c.id() && r.checkedInAt() != null),
                "check-in persists across service instances");
        System.out.println("PASS: deadline boundaries, check-in eligibility, repeat check-in and statistics");
        verifyConcurrency(organizer, studentA, studentB, studentC, club);
    }

    private void verifyConcurrency(User organizer, User studentA, User studentB, User studentC, long club)
            throws Exception {
        long race = publish(organizer, form(club, "-并发", 1));
        var results = concurrent(() -> registrations.signUp(studentA, race), () -> registrations.signUp(studentB, race));
        require(results.contains(Status.CONFIRMED) && results.contains(Status.WAITLISTED), "one slot, two signups");
        var roster = registrations.roster(organizer, race);
        require(roster.size() == 2 && roster.stream().filter(r -> r.status() == Status.CONFIRMED).count() == 1,
                "exactly one persistent confirmation");
        System.out.println("PASS: concurrent signups for the last seat");

        long duplicate = publish(organizer, form(club, "-同时点击", 2));
        var submissions = concurrent(() -> tryDuplicateSignup(studentA, duplicate),
                () -> tryDuplicateSignup(studentA, duplicate));
        require(submissions.contains(true) && submissions.contains(false), "only one duplicate request succeeds");
        var original = record(organizer, duplicate, studentA);
        require(registrations.roster(organizer, duplicate).size() == 1, "one active row for the same student");
        require(!registrations.cancel(studentA, duplicate, original.id()).promoted(), "no candidate to promote");
        require(registrations.signUp(studentA, duplicate) == Status.CONFIRMED, "can reapply to available seat");
        require(record(organizer, duplicate, studentA).id() != original.id(), "reapplication creates a new row");
        System.out.println("PASS: simultaneous duplicate requests and reopening without a waitlist");

        long promotion = publish(organizer, form(club, "-补位竞争", 1));
        require(registrations.signUp(studentA, promotion) == Status.CONFIRMED, "initial seat");
        require(registrations.signUp(studentB, promotion) == Status.WAITLISTED, "existing waiting student");
        var confirmed = record(organizer, promotion, studentA);
        var competing = concurrent(() -> {
            require(registrations.cancel(studentA, promotion, confirmed.id()).promoted(), "cancellation promotes");
            return Status.CANCELLED;
        }, () -> registrations.signUp(studentC, promotion));
        require(competing.get(1) == Status.WAITLISTED, "new entrant cannot take the old candidate's seat");
        require(record(organizer, promotion, studentB).status() == Status.CONFIRMED, "older candidate gets seat");
        require(record(organizer, promotion, studentC).status() == Status.WAITLISTED, "new entrant remains waiting");
        System.out.println("PASS: simultaneous cancellation and signup preserve waitlist priority");
    }

    private boolean tryDuplicateSignup(User student, long activity) throws SQLException {
        try {
            require(registrations.signUp(student, activity) == Status.CONFIRMED, "seat is available");
            return true;
        } catch (RuleViolation duplicate) {
            require(duplicate.getMessage().contains("已经报名"), "duplicate rejection reason");
            return false;
        }
    }

    private static <T> List<T> concurrent(Callable<T> left, Callable<T> right) throws Exception {
        var gate = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(() -> {
                gate.await();
                return left.call();
            });
            var second = pool.submit(() -> {
                gate.await();
                return right.call();
            });
            gate.countDown();
            return List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }
    }

    private User demoUser(String username) throws SQLException {
        return auth.login(username, DEMO_PASSWORD.toCharArray());
    }

    private NewActivity form(long club, String suffix, int capacity) {
        return new NewActivity(club, label + suffix, "学生活动中心", "集成验证", capacity, deadline, start);
    }

    private long publish(User actor, NewActivity form) throws SQLException {
        long id = activities.publish(actor, form);
        created.add(id);
        return id;
    }

    private Registration record(User organizer, long activity, User student) throws SQLException {
        return registrations.roster(organizer, activity).stream().filter(r -> r.studentId() == student.id())
                .findFirst().orElseThrow();
    }

    private Clock clockAt(LocalDateTime timestamp) {
        return Clock.fixed(timestamp.atZone(openClock.getZone()).toInstant(), openClock.getZone());
    }

    private void cleanUp() throws SQLException {
        if (created.isEmpty()) {
            return;
        }
        try (var connection = database.connect();
             var registrations = connection.prepareStatement("DELETE FROM registrations WHERE activity_id = ?");
             var activities = connection.prepareStatement("DELETE FROM activities WHERE id = ?")) {
            connection.setAutoCommit(false);
            for (long id : created) {
                registrations.setLong(1, id);
                registrations.executeUpdate();
                activities.setLong(1, id);
                activities.executeUpdate();
            }
            connection.commit();
        }
    }

    private static void rejected(Check check, String caseName) throws Exception {
        try {
            check.run();
        } catch (RuleViolation expected) {
            return;
        }
        throw new AssertionError("Expected rejection: " + caseName);
    }

    private static void require(boolean condition, String caseName) {
        if (!condition) {
            throw new AssertionError(caseName);
        }
    }

    @FunctionalInterface
    private interface Check {
        void run() throws Exception;
    }
}
