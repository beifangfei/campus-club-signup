package cn.campus.club.service;

import cn.campus.club.db.ActivityDao;
import cn.campus.club.db.ActivityDao.LockedActivity;
import cn.campus.club.db.Database;
import cn.campus.club.db.RegistrationDao;
import cn.campus.club.model.Models.Cancellation;
import cn.campus.club.model.Models.Registration;
import cn.campus.club.model.Models.Role;
import cn.campus.club.model.Models.Status;
import cn.campus.club.model.Models.User;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import static cn.campus.club.service.ActivityService.requireRole;

public record RegistrationService(Database database, ActivityDao activities, RegistrationDao registrations,
                                  Clock clock) {
    public List<Registration> history(User student) throws SQLException {
        requireRole(student, Role.STUDENT);
        return registrations.studentHistory(student.id());
    }

    public List<Registration> roster(User organizer, long activityId) throws SQLException {
        requireRole(organizer, Role.ORGANIZER);
        return registrations.roster(activityId, organizer.id());
    }

    public Status signUp(User student, long activityId) throws SQLException {
        requireRole(student, Role.STUDENT);
        return withActivity(activityId, (connection, activity, now) -> {
            requireOpen(activity, now);
            if (registrations.activeStatus(connection, activityId, student.id()).isPresent()) {
                throw new RuleViolation("你已经报名或进入候补，请查看「我的报名」。");
            }
            Status status = registrations.confirmedCount(connection, activityId) < activity.capacity()
                    ? Status.CONFIRMED : Status.WAITLISTED;
            registrations.insert(connection, activityId, student.id(), status, now);
            return status;
        });
    }

    public Cancellation cancel(User student, long activityId, long registrationId) throws SQLException {
        requireRole(student, Role.STUDENT);
        return withActivity(activityId, (connection, activity, now) -> {
            requireOpen(activity, now);
            var status = registrations.activeStatus(connection, activityId, student.id());
            if (status.isEmpty() || !registrations.cancel(connection, activityId, registrationId, student.id())) {
                throw new RuleViolation("报名记录已经变更，请刷新后重试。");
            }
            boolean promoted = status.get() == Status.CONFIRMED && registrations.promoteFirst(connection, activityId);
            return new Cancellation(promoted);
        });
    }

    public void checkIn(User organizer, long activityId, long registrationId) throws SQLException {
        requireRole(organizer, Role.ORGANIZER);
        withActivity(activityId, (connection, activity, now) -> {
            if (activity.organizerId() != organizer.id()) {
                throw new RuleViolation("无权为该活动签到。");
            }
            if (now.isBefore(activity.start())) {
                throw new RuleViolation("活动开始后才能签到。");
            }
            if (!registrations.checkIn(connection, activityId, registrationId, now)) {
                throw new RuleViolation("仅未签到的正式报名学生可以签到。");
            }
            return null;
        });
    }

    private static void requireOpen(LockedActivity activity, LocalDateTime now) {
        if (!now.isBefore(activity.deadline())) {
            throw new RuleViolation("报名已截止，不能报名或取消。");
        }
    }

    private <T> T withActivity(long activityId, ActivityOperation<T> operation) throws SQLException {
        try (var connection = database.connect()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            connection.setAutoCommit(false);
            try {
                // All writes for one activity take this row lock before reading registration state.
                var activity = activities.lock(connection, activityId)
                        .orElseThrow(() -> new RuleViolation("活动已不存在。"));
                T result = operation.run(connection, activity, LocalDateTime.now(clock).withNano(0));
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }
                throw exception;
            }
        }
    }

    @FunctionalInterface
    private interface ActivityOperation<T> {
        T run(Connection connection, LockedActivity activity, LocalDateTime now) throws SQLException;
    }
}
