package cn.campus.club.db;

import cn.campus.club.model.Models.Activity;
import cn.campus.club.model.Models.Club;
import cn.campus.club.model.Models.NewActivity;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record ActivityDao(Database database) {
    public record LockedActivity(long organizerId, int capacity, LocalDateTime deadline, LocalDateTime start) {}

    public List<Activity> browse() throws SQLException {
        return list(null);
    }

    public List<Activity> managedBy(long organizerId) throws SQLException {
        return list(organizerId);
    }

    private List<Activity> list(Long organizerId) throws SQLException {
        String filter = organizerId == null ? "" : " WHERE c.organizer_id = ?";
        try (var connection = database.connect();
             var query = connection.prepareStatement("""
                     SELECT a.id, a.title, a.location, a.description, a.capacity, a.signup_deadline, a.starts_at,
                            c.name AS club_name, c.organizer_id,
                            COALESCE(t.confirmed, 0) AS confirmed, COALESCE(t.waiting, 0) AS waiting,
                            COALESCE(t.checked_in, 0) AS checked_in
                     FROM activities a
                     JOIN clubs c ON a.club_id = c.id
                     LEFT JOIN (
                         SELECT activity_id, SUM(status = 'CONFIRMED') AS confirmed,
                                SUM(status = 'WAITLISTED') AS waiting, COUNT(checked_in_at) AS checked_in
                         FROM registrations GROUP BY activity_id
                     ) t ON t.activity_id = a.id
                     """ + filter + " ORDER BY a.starts_at, a.id")) {
            if (organizerId != null) {
                query.setLong(1, organizerId);
            }
            try (var rows = query.executeQuery()) {
                var activities = new ArrayList<Activity>();
                while (rows.next()) {
                    activities.add(readActivity(rows));
                }
                return activities;
            }
        }
    }

    public List<Club> clubsManagedBy(long organizerId) throws SQLException {
        try (var connection = database.connect();
             var query = connection.prepareStatement("SELECT id, name FROM clubs WHERE organizer_id = ? ORDER BY name")) {
            query.setLong(1, organizerId);
            try (var rows = query.executeQuery()) {
                var clubs = new ArrayList<Club>();
                while (rows.next()) {
                    clubs.add(new Club(rows.getLong("id"), rows.getString("name")));
                }
                return clubs;
            }
        }
    }

    public Optional<Long> publish(long organizerId, NewActivity activity) throws SQLException {
        try (var connection = database.connect();
             var insert = connection.prepareStatement("""
                     INSERT INTO activities (club_id, title, location, description, capacity, signup_deadline, starts_at)
                     SELECT id, ?, ?, ?, ?, ?, ? FROM clubs WHERE id = ? AND organizer_id = ?
                     """, Statement.RETURN_GENERATED_KEYS)) {
            insert.setString(1, activity.title());
            insert.setString(2, activity.location());
            insert.setString(3, activity.description());
            insert.setInt(4, activity.capacity());
            insert.setObject(5, activity.deadline());
            insert.setObject(6, activity.start());
            insert.setLong(7, activity.clubId());
            insert.setLong(8, organizerId);
            if (insert.executeUpdate() == 0) {
                return Optional.empty();
            }
            try (var keys = insert.getGeneratedKeys()) {
                if (keys.next()) {
                    return Optional.of(keys.getLong(1));
                }
                throw new SQLException("Missing generated activity ID");
            }
        }
    }

    public Optional<LockedActivity> lock(Connection connection, long activityId) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT a.capacity, a.signup_deadline, a.starts_at, c.organizer_id
                FROM activities a JOIN clubs c ON a.club_id = c.id
                WHERE a.id = ? FOR UPDATE OF a
                """)) {
            query.setLong(1, activityId);
            try (var rows = query.executeQuery()) {
                if (!rows.next()) {
                    return Optional.empty();
                }
                return Optional.of(new LockedActivity(rows.getLong("organizer_id"), rows.getInt("capacity"),
                        rows.getObject("signup_deadline", LocalDateTime.class),
                        rows.getObject("starts_at", LocalDateTime.class)));
            }
        }
    }

    private static Activity readActivity(ResultSet rows) throws SQLException {
        return new Activity(rows.getLong("id"), rows.getLong("organizer_id"), rows.getString("club_name"),
                rows.getString("title"), rows.getString("location"), rows.getString("description"),
                rows.getInt("capacity"), rows.getObject("signup_deadline", LocalDateTime.class),
                rows.getObject("starts_at", LocalDateTime.class), rows.getInt("confirmed"),
                rows.getInt("waiting"), rows.getInt("checked_in"));
    }
}
