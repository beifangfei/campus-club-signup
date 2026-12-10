import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HexFormat;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class GenerateDemoData {
    public static void main(String[] args) throws Exception {
        String configured = System.getenv("CLUB_DEMO_PASSWORD");
        var console = System.console();
        char[] password = configured != null ? configured.toCharArray()
                : console == null ? null : console.readPassword("Demo account password: ");
        if (password == null || password.length == 0) {
            throw new IllegalArgumentException("Enter a demo account password or set CLUB_DEMO_PASSWORD.");
        }

        try {
            String sql = Files.readString(Path.of("database", "02-demo-data.template.sql"));
            var random = new SecureRandom();
            var factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            var hex = HexFormat.of();
            for (int i = 1; i <= 5; i++) {
                byte[] salt = new byte[16];
                random.nextBytes(salt);
                var spec = new PBEKeySpec(password, salt, 600_000, 256);
                try {
                    byte[] hash = factory.generateSecret(spec).getEncoded();
                    sql = sql.replace("{{DEMO_HASH_" + i + "}}", hex.formatHex(salt) + ":" + hex.formatHex(hash));
                } finally {
                    spec.clearPassword();
                }
            }
            Path output = Path.of("database", "02-demo-data.local.sql");
            Files.writeString(output, sql);
            System.out.println("Created " + output);
        } finally {
            Arrays.fill(password, '\0');
        }
    }
}
