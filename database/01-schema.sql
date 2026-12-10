CREATE DATABASE IF NOT EXISTS campus_club CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE campus_club;

CREATE TABLE IF NOT EXISTS users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(32) NOT NULL UNIQUE,
    display_name VARCHAR(40) NOT NULL,
    password_hash VARCHAR(150) NOT NULL,
    role ENUM('STUDENT', 'ORGANIZER') NOT NULL
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS clubs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(60) NOT NULL UNIQUE,
    organizer_id BIGINT NOT NULL,
    FOREIGN KEY (organizer_id) REFERENCES users(id)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS activities (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    club_id BIGINT NOT NULL,
    title VARCHAR(80) NOT NULL,
    location VARCHAR(80) NOT NULL,
    description VARCHAR(500) NOT NULL,
    capacity INT NOT NULL,
    signup_deadline DATETIME NOT NULL,
    starts_at DATETIME NOT NULL,
    FOREIGN KEY (club_id) REFERENCES clubs(id),
    CHECK (capacity BETWEEN 1 AND 999),
    CHECK (signup_deadline <= starts_at),
    INDEX idx_activities_start (starts_at)
) ENGINE = InnoDB;

CREATE TABLE IF NOT EXISTS registrations (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    activity_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    status ENUM('CONFIRMED', 'WAITLISTED', 'CANCELLED') NOT NULL,
    submitted_at DATETIME NOT NULL,
    checked_in_at DATETIME NULL,
    active_student_id BIGINT GENERATED ALWAYS AS (
        CASE WHEN status <> 'CANCELLED' THEN student_id ELSE NULL END
    ) STORED,
    FOREIGN KEY (activity_id) REFERENCES activities(id),
    FOREIGN KEY (student_id) REFERENCES users(id),
    UNIQUE KEY uq_active_registration (activity_id, active_student_id),
    INDEX idx_activity_queue (activity_id, status, id),
    INDEX idx_student_history (student_id, id),
    CHECK (checked_in_at IS NULL OR status = 'CONFIRMED')
) ENGINE = InnoDB;
