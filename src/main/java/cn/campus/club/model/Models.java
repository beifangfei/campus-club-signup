package cn.campus.club.model;

import java.time.LocalDateTime;

public final class Models {
    private Models() {}

    public enum Role { STUDENT, ORGANIZER }

    public enum Status {
        CONFIRMED("报名成功"), WAITLISTED("候补中"), CANCELLED("已取消");

        private final String label;

        Status(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record User(long id, String displayName, Role role) {}

    public record Club(long id, String name) {
        @Override public String toString() {
            return name;
        }
    }

    public record Activity(long id, long organizerId, String clubName, String title, String location,
                           String description, int capacity, LocalDateTime deadline, LocalDateTime start,
                           int confirmed, int waiting, int checkedIn) {
        public int remaining() {
            return capacity - confirmed;
        }
    }

    public record NewActivity(long clubId, String title, String location, String description,
                              int capacity, LocalDateTime deadline, LocalDateTime start) {}

    public record Registration(long id, long studentId, String studentName, String studentUsername,
                               long activityId, String activityTitle, Status status,
                               LocalDateTime submittedAt, LocalDateTime checkedInAt,
                               LocalDateTime deadline) {}

    public record Cancellation(boolean promoted) {}
}
