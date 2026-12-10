package cn.campus.club;

import cn.campus.club.db.ActivityDao;
import cn.campus.club.db.Database;
import cn.campus.club.db.RegistrationDao;
import cn.campus.club.db.UserDao;
import cn.campus.club.service.ActivityService;
import cn.campus.club.service.AuthService;
import cn.campus.club.service.RegistrationService;
import cn.campus.club.ui.MainWindow;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneId;
import java.util.Arrays;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;

public final class App {
    private App() {}

    public static void main(String[] args) {
        Path config = Path.of(args.length == 0 ? "config.properties" : args[0]);
        SwingUtilities.invokeLater(() -> {
            configureAppearance();
            try {
                Database database = Database.load(config);
                var clock = Clock.system(ZoneId.of("Asia/Shanghai"));
                var activityDao = new ActivityDao(database);
                new MainWindow(new AuthService(new UserDao(database)), new ActivityService(activityDao, clock),
                        new RegistrationService(database, activityDao, new RegistrationDao(database), clock), clock)
                        .setVisible(true);
            } catch (IOException exception) {
                JOptionPane.showMessageDialog(null, "读取数据库配置失败，请检查 " + config,
                        "启动失败", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    static void configureAppearance() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException exception) {
            System.getLogger(App.class.getName()).log(System.Logger.Level.DEBUG, "Using default Swing look", exception);
        }
        String preferred = "Microsoft YaHei UI";
        var environment = GraphicsEnvironment.getLocalGraphicsEnvironment();
        if (Arrays.stream(environment.getAvailableFontFamilyNames()).noneMatch(preferred::equalsIgnoreCase)) {
            return;
        }
        var defaults = UIManager.getLookAndFeelDefaults();
        for (var key : defaults.keySet()) {
            if (key instanceof String name && name.endsWith(".font")) {
                var original = defaults.getFont(key);
                if (original != null) {
                    defaults.put(key, new FontUIResource(new Font(preferred, original.getStyle(),
                            Math.max(14, original.getSize()))));
                }
            }
        }
    }
}
