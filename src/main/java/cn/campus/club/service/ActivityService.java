package cn.campus.club.service;

import cn.campus.club.db.ActivityDao;
import cn.campus.club.model.Models.Activity;
import cn.campus.club.model.Models.Club;
import cn.campus.club.model.Models.NewActivity;
import cn.campus.club.model.Models.Role;
import cn.campus.club.model.Models.User;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

public record ActivityService(ActivityDao activities, Clock clock) {
    public List<Activity> browse(User actor) throws SQLException {
        requireRole(actor, Role.STUDENT);
        return activities.browse();
    }

    public List<Activity> managed(User actor) throws SQLException {
        requireRole(actor, Role.ORGANIZER);
        return activities.managedBy(actor.id());
    }

    public List<Club> clubs(User actor) throws SQLException {
        requireRole(actor, Role.ORGANIZER);
        return activities.clubsManagedBy(actor.id());
    }

    public long publish(User actor, NewActivity form) throws SQLException {
        requireRole(actor, Role.ORGANIZER);
        String title = field(form.title(), "活动名称", 80);
        String location = field(form.location(), "地点", 80);
        String description = form.description().strip();
        if (description.codePointCount(0, description.length()) > 500) {
            throw new RuleViolation("介绍最多 500 字。");
        }
        if (form.capacity() < 1 || form.capacity() > 999) {
            throw new RuleViolation("名额应在 1 至 999 之间。");
        }
        if (form.deadline() == null || form.start() == null) {
            throw new RuleViolation("请填写报名截止时间和活动开始时间。");
        }
        var deadline = form.deadline().withNano(0);
        var start = form.start().withNano(0);
        if (!deadline.isAfter(LocalDateTime.now(clock)) || start.isBefore(deadline) || start.getYear() > 9999) {
            throw new RuleViolation("报名截止时间须晚于当前时间，活动开始时间须在截止时刻或之后。");
        }
        return activities.publish(actor.id(),
                new NewActivity(form.clubId(), title, location, description, form.capacity(), deadline, start))
                .orElseThrow(() -> new RuleViolation("无权为该社团发布活动。"));
    }

    private static String field(String value, String label, int max) {
        String trimmed = value.strip();
        if (trimmed.isEmpty() || trimmed.codePointCount(0, trimmed.length()) > max) {
            throw new RuleViolation(label + "须填写且最多 " + max + " 字。");
        }
        return trimmed;
    }

    static void requireRole(User actor, Role role) {
        if (actor.role() != role) {
            throw new RuleViolation("当前账号无权执行此操作。");
        }
    }
}
