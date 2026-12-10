package cn.campus.club.db;

import cn.campus.club.model.Models.Registration;
import cn.campus.club.model.Models.Status;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record RegistrationDao(Database database) {
    private static final String DETAILS = """
            SELECT r.id, r.activity_id, r.student_id, r.status, r.submitted_at, r.checked_in_at,
                   a.title, a.signup_deadline, u.display_name, u.username
            FROM registrations r JOIN activities a ON r.activity_id = a.id
            JOIN users u ON r.student_id = u.id
            """;

    public List<Registration> studentHistory(long studentId) throws SQLException {
        return details(" WHERE r.student_id = ? ORDER BY r.id DESC", studentId);
    }

    public List<Registration> roster(long activityId, long organizerId) throws SQLException {
        return details("""
                 JOIN clubs c ON a.club_id = c.id
                 WHERE r.activity_id = ? AND c.organizer_id = ? AND r.status <> 'CANCELLED'
                 ORDER BY r.status, r.id
                """, activityId, organizerId);
    }

    private List<Registration> details(String filter, long... ids) throws SQLException {
        try (var connection = database.connect();
             var query = connection.prepareStatement(DETAILS + filter)) {
            for (int i = 0; i < ids.length; i++) {
                query.setLong(i + 1, ids[i]);
            }
            try (var rows = query.executeQuery()) {
                var result = new ArrayList<Registration>();
                while (rows.next()) {
                    result.add(new Registration(rows.getLong("id"), rows.getLong("student_id"),
                            rows.getString("display_name"), rows.getString("username"),
                            rows.getLong("activity_id"), rows.getString("title"),
                            Status.valueOf(rows.getString("status")),
                            rows.getObject("submitted_at", LocalDateTime.class),
                            rows.getObject("checked_in_at", LocalDateTime.class),
                            rows.getObject("signup_deadline", LocalDateTime.class)));
                }
                return result;
            }
        }
    }

    public Optional<Status> activeStatus(Connection connection, long activityId, long studentId) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT status FROM registrations WHERE activity_id = ? AND active_student_id = ?
                """)) {
            query.setLong(1, activityId);
            query.setLong(2, studentId);
            try (var rows = query.executeQuery()) {
                return rows.next() ? Optional.of(Status.valueOf(rows.getString(1))) : Optional.empty();
            }
        }
    }

    public int confirmedCount(Connection connection, long activityId) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT COUNT(*) FROM registrations WHERE activity_id = ? AND status = 'CONFIRMED'
                """)) {
            query.setLong(1, activityId);
            try (var rows = query.executeQuery()) {
                rows.next();
                return rows.getInt(1);
            }
        }
    }

    public void insert(Connection connection, long activityId, long studentId, Status status,
                       LocalDateTime submittedAt) throws SQLException {
        try (var insert = connection.prepareStatement("""
                INSERT INTO registrations (activity_id, student_id, status, submitted_at) VALUES (?, ?, ?, ?)
                """)) {
            insert.setLong(1, activityId);
            insert.setLong(2, studentId);
            insert.setString(3, status.name());
            insert.setObject(4, submittedAt);
            insert.executeUpdate();
        }
    }

    public boolean cancel(Connection connection, long activityId, long registrationId, long studentId)
            throws SQLException {
        try (var update = connection.prepareStatement("""
                UPDATE registrations SET status = 'CANCELLED'
                WHERE activity_id = ? AND id = ? AND student_id = ?
                    AND status <> 'CANCELLED' AND checked_in_at IS NULL
                """)) {
            update.setLong(1, activityId);
            update.setLong(2, registrationId);
            update.setLong(3, studentId);
            return update.executeUpdate() == 1;
        }
    }

    public boolean promoteFirst(Connection connection, long activityId) throws SQLException {
        try (var update = connection.prepareStatement("""
                UPDATE registrations SET status = 'CONFIRMED'
                WHERE activity_id = ? AND status = 'WAITLISTED' ORDER BY id LIMIT 1
                """)) {
            update.setLong(1, activityId);
            return update.executeUpdate() == 1;
        }
    }

    public boolean checkIn(Connection connection, long activityId, long registrationId, LocalDateTime now)
            throws SQLException {
        try (var update = connection.prepareStatement("""
                UPDATE registrations SET checked_in_at = ?
                WHERE activity_id = ? AND id = ? AND status = 'CONFIRMED' AND checked_in_at IS NULL
                """)) {
            update.setObject(1, now);
            update.setLong(2, activityId);
            update.setLong(3, registrationId);
            return update.executeUpdate() == 1;
        }
    }
}
