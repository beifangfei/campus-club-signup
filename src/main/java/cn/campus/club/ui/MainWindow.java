package cn.campus.club.ui;

import cn.campus.club.model.Models.Role;
import cn.campus.club.model.Models.User;
import cn.campus.club.service.ActivityService;
import cn.campus.club.service.AuthService;
import cn.campus.club.service.RegistrationService;
import cn.campus.club.service.RuleViolation;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.sql.SQLException;
import java.time.Clock;
import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

public final class MainWindow extends JFrame {
    private static final String SYSTEM_TITLE = "校园社团活动报名系统";
    private static final System.Logger LOG = System.getLogger(MainWindow.class.getName());
    private final AuthService auth;
    private final ActivityService activities;
    private final RegistrationService registrations;
    private final Clock clock;
    private final JPanel body = new JPanel(new BorderLayout());
    private final JLabel session = new JLabel();
    private final JLabel message = Ui.note("请登录");
    private final JButton logout = Ui.button("退出登录", false);
    private boolean busy;

    public MainWindow(AuthService auth, ActivityService activities, RegistrationService registrations, Clock clock) {
        super(SYSTEM_TITLE);
        this.auth = auth;
        this.activities = activities;
        this.registrations = registrations;
        this.clock = clock;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(880, 580));
        setSize(1090, 710);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        add(header(), BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
        message.setBorder(BorderFactory.createEmptyBorder(8, 20, 10, 20));
        message.setOpaque(true);
        message.setBackground(Ui.PAGE);
        add(message, BorderLayout.SOUTH);
        getGlassPane().addMouseListener(new MouseAdapter() {});
        getGlassPane().setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        logout.addActionListener(event -> {
            if (!busy) {
                loginPage();
            }
        });
        loginPage();
    }

    private JPanel header() {
        var header = new JPanel(new BorderLayout(14, 0));
        header.setBackground(Ui.INK);
        header.setBorder(BorderFactory.createEmptyBorder(12, 25, 12, 25));
        var title = new JLabel(SYSTEM_TITLE);
        title.setForeground(Color.WHITE);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 21f));
        header.add(title, BorderLayout.WEST);
        session.setForeground(Color.WHITE);
        header.add(Ui.actions(session, logout), BorderLayout.EAST);
        return header;
    }

    private void loginPage() {
        session.setText("");
        logout.setVisible(false);
        setMessage("请输入账号和密码。", false);
        var page = Ui.page(0);
        page.setBorder(BorderFactory.createEmptyBorder(26, 36, 16, 36));
        var card = new JPanel(new GridLayout(1, 2));
        card.setBorder(BorderFactory.createLineBorder(Ui.LINE));
        card.add(new CampusIllustration());
        var loginSide = new JPanel(new GridBagLayout());
        loginSide.setBackground(Ui.PAPER);
        var form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        var title = Ui.heading("账号登录");
        title.setFont(title.getFont().deriveFont(32f));
        var role = new JComboBox<>(new String[]{"学生", "负责人"});
        var roleRender = new javax.swing.DefaultListCellRenderer();
        roleRender.setHorizontalAlignment(JLabel.CENTER);
        role.setRenderer(roleRender);
        role.getAccessibleContext().setAccessibleName("登录身份");
        var account = new JTextField(22);
        var password = new JPasswordField(22);
        var login = Ui.button("登录", true);
        form.add(title, formCell(0, 11, 16));
        addLoginField(form, "身份", role, 1);
        addLoginField(form, "账号", account, 3);
        addLoginField(form, "密码", password, 5);
        form.add(login, formCell(7, 12, 0));
        loginSide.add(form);
        card.add(loginSide);
        page.add(card, BorderLayout.CENTER);
        login.addActionListener(event -> {
            if (busy) {
                return;
            }
            String username = account.getText().strip();
            char[] secret = password.getPassword();
            if (username.isEmpty() || secret.length == 0) {
                Arrays.fill(secret, '\0');
                setMessage("请同时填写账号和密码。", true);
                return;
            }
            Role selectedRole = role.getSelectedIndex() == 0 ? Role.STUDENT : Role.ORGANIZER;
            password.setText("");
            run("正在登录…", () -> {
                try {
                    User user = auth.login(username, secret);
                    if (user.role() != selectedRole) {
                        throw new RuleViolation("该账号不属于所选的登录身份。");
                    }
                    return user;
                } finally {
                    Arrays.fill(secret, '\0');
                }
            }, this::workspace);
        });
        showPage(page);
        getRootPane().setDefaultButton(login);
        SwingUtilities.invokeLater(account::requestFocusInWindow);
    }

    private static GridBagConstraints formCell(int y, int top, int bottom) {
        var constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = y;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        constraints.insets = new Insets(top, 0, bottom, 0);
        return constraints;
    }

    private static void addLoginField(JPanel form, String text, javax.swing.JComponent field, int row) {
        var label = new JLabel(text);
        label.setForeground(Ui.INK);
        label.setLabelFor(field);
        field.getAccessibleContext().setAccessibleName(text);
        if (field instanceof JTextField textField) {
            Ui.styleField(textField);
        }
        form.add(label, formCell(row, 0, 5));
        form.add(field, formCell(row + 1, 0, 12));
    }

    private void workspace(User user) {
        getRootPane().setDefaultButton(null);
        logout.setVisible(true);
        if (user.role() == Role.STUDENT) {
            session.setText(user.displayName() + " · 学生");
            var panel = new StudentPanel(this, user, activities, registrations, clock);
            showPage(panel);
            panel.refresh("请选择活动查看详情。");
        } else {
            session.setText(user.displayName() + " · 社团负责人");
            var panel = new OrganizerPanel(this, user, activities, registrations, clock);
            showPage(panel);
            panel.refresh(0, "可发布新活动或查看已有活动名单。");
        }
    }

    private void showPage(JPanel panel) {
        body.removeAll();
        body.add(panel, BorderLayout.CENTER);
        body.revalidate();
        body.repaint();
    }

    void setMessage(String text, boolean error) {
        message.setForeground(error ? new Color(156, 44, 39) : Ui.MUTED);
        message.setText(text);
    }

    boolean busy() {
        return busy;
    }

    <T> void run(String label, Callable<T> operation, Consumer<T> onSuccess) {
        if (busy) {
            return;
        }
        busy = true;
        getGlassPane().setVisible(true);
        setMessage(label, false);
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception {
                return operation.call();
            }

            @Override protected void done() {
                busy = false;
                getGlassPane().setVisible(false);
                try {
                    onSuccess.accept(get());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    setMessage("操作已中断，请刷新后重试。", true);
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause();
                    if (cause instanceof RuleViolation) {
                        setMessage(cause.getMessage(), true);
                    } else {
                        LOG.log(System.Logger.Level.ERROR, "Operation failed", cause);
                        String text = cause instanceof SQLException
                                ? "数据库操作未能完成。请检查 MySQL 和连接配置，再刷新确认结果。"
                                : "操作未能完成，请查看程序日志。";
                        setMessage(text, true);
                    }
                }
            }
        }.execute();
    }
}
