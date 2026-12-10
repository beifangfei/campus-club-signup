package cn.campus.club.service;

public final class RuleViolation extends RuntimeException {
    public RuleViolation(String message) {
        super(message);
    }
}
