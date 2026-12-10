package cn.campus.club.service;

import cn.campus.club.db.UserDao;
import cn.campus.club.model.Models.User;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.sql.SQLException;
import java.util.HexFormat;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public record AuthService(UserDao users) {
    private static final String DUMMY_HASH = "00000000000000000000000000000000:"
            + "0000000000000000000000000000000000000000000000000000000000000000";

    public User login(String username, char[] password) throws SQLException {
        var credentials = users.find(username.strip());
        String hash = credentials.map(UserDao.Credentials::passwordHash).orElse(DUMMY_HASH);
        if (!matches(password, hash) || credentials.isEmpty()) {
            throw new RuleViolation("账号或密码不正确。");
        }
        return credentials.orElseThrow().user();
    }

    private static boolean matches(char[] password, String encoded) {
        var hex = HexFormat.of();
        var spec = new PBEKeySpec(password, hex.parseHex(encoded.substring(0, 32)), 600_000, 256);
        try {
            var actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return MessageDigest.isEqual(actual, hex.parseHex(encoded.substring(33)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("无法验证密码。", exception);
        } finally {
            spec.clearPassword();
        }
    }
}
