package cn.campus.club.ui;

import cn.campus.club.model.Models.Activity;
import cn.campus.club.model.Models.Registration;
import cn.campus.club.model.Models.Status;
import cn.campus.club.model.Models.User;
import cn.campus.club.service.ActivityService;
import cn.campus.club.service.RegistrationService;
import java.awt.BorderLayout;
import java.awt.Graphics;
import java.awt.Insets;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicTabbedPaneUI;
import javax.swing.table.TableModel;
import javax.swing.table.TableRowSorter;

final class StudentPanel extends JPanel {
    private record Snapshot(List<Activity> activities, List<Registration> registrations) {}

    private final MainWindow window;
    private final User student;
    private final ActivityService activities;
    private final RegistrationService registrations;
    private final Clock clock;
    private final JTabbedPane tabs = new JTabbedPane();
    private final JTextField search = new JTextField(20);
    private final JTextArea description = new JTextArea(4, 30);
    private final JButton signUp = Ui.button("报名 / 候补", true);
    private final JButton cancel = Ui.button("取消所选报名", false);
    private final RecordTable<Registration> history = new RecordTable<>(List.of(
            new RecordTable.Column<>("活动", Registration::activityTitle),
            new RecordTable.Column<>("状态", row -> row.status().label()),
            new RecordTable.Column<>("报名时间", row -> Ui.date(row.submittedAt())),
            new RecordTable.Column<>("签到时间", row -> Ui.date(row.checkedInAt())),
            new RecordTable.Column<>("报名截止", row -> Ui.date(row.deadline()))));
    private final RecordTable<Activity> catalog;

    StudentPanel(MainWindow window, User student, ActivityService activities, RegistrationService registrations,
                 Clock clock) {
        super(new BorderLayout());
        this.window = window;
        this.student = student;
        this.activities = activities;
        this.registrations = registrations;
        this.clock = clock;
        catalog = new RecordTable<>(List.of(
                new RecordTable.Column<>("活动", Activity::title),
                new RecordTable.Column<>("社团", Activity::clubName),
                new RecordTable.Column<>("地点", Activity::location),
                new RecordTable.Column<>("报名状态", activity -> Ui.phase(activity, now())),
                new RecordTable.Column<>("剩余名额", Integer.class, Activity::remaining),
                new RecordTable.Column<>("报名截止", activity -> Ui.date(activity.deadline())),
                new RecordTable.Column<>("活动开始", activity -> Ui.date(activity.start()))));
        catalog.getColumnModel().getColumn(0).setPreferredWidth(185);
        catalog.getColumnModel().getColumn(2).setPreferredWidth(147);
        catalog.getColumnModel().getColumn(4).setPreferredWidth(82);
        catalog.getColumnModel().getColumn(5).setPreferredWidth(152);
        catalog.getColumnModel().getColumn(6).setPreferredWidth(152);
        tabs.addTab("活动大厅", catalogPage());
        tabs.addTab("我的报名", historyPage());
        tabs.setBackground(Ui.PAGE);
        tabs.setForeground(Ui.INK);
        tabs.setUI(new StudentTabs());
        add(tabs, BorderLayout.CENTER);
        catalog.getSelectionModel().addListSelectionListener(event -> showSelection());
        history.getSelectionModel().addListSelectionListener(event -> updateCancel());
        signUp.addActionListener(event -> signUp());
        cancel.addActionListener(event -> cancel());
        signUp.setEnabled(false);
        cancel.setEnabled(false);
    }

    private JPanel catalogPage() {
        var page = Ui.page(12);
        var label = new JLabel("搜索活动");
        label.setLabelFor(search);
        search.getAccessibleContext().setAccessibleName("搜索活动");
        Ui.styleField(search);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent event) { filter(); }
            @Override public void removeUpdate(DocumentEvent event) { filter(); }
            @Override public void changedUpdate(DocumentEvent event) { filter(); }
        });
        var refresh = Ui.button("刷新", false);
        refresh.addActionListener(event -> refresh("活动列表已刷新。"));
        page.add(Ui.toolbar("社团活动", Ui.actions(label, search, refresh, signUp)), BorderLayout.NORTH);
        page.add(Ui.scroll(catalog), BorderLayout.CENTER);
        description.setEditable(false);
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        description.setText("选择一项活动查看介绍。");
        description.setForeground(Ui.INK);
        description.setBackground(Ui.PAPER);
        description.setMargin(new java.awt.Insets(12, 15, 12, 15));
        description.getAccessibleContext().setAccessibleName("活动介绍");
        page.add(Ui.scroll(description), BorderLayout.SOUTH);
        return page;
    }

    private JPanel historyPage() {
        var page = Ui.page(12);
        var refresh = Ui.button("刷新", false);
        refresh.addActionListener(event -> refresh("报名记录已刷新。"));
        page.add(Ui.toolbar("报名记录", Ui.actions(refresh, cancel)), BorderLayout.NORTH);
        page.add(Ui.scroll(history), BorderLayout.CENTER);
        page.add(Ui.note("报名截止前可以取消正式报名或候补。点击刷新可查看最新补位结果。"), BorderLayout.SOUTH);
        return page;
    }

    private void filter() {
        var sorter = (TableRowSorter<?>) catalog.getRowSorter();
        String keyword = search.getText().strip().toLowerCase(Locale.ROOT);
        sorter.setRowFilter(new RowFilter<TableModel, Integer>() {
            @Override public boolean include(Entry<? extends TableModel, ? extends Integer> entry) {
                for (int column = 0; column < 3; column++) {
                    if (entry.getStringValue(column).toLowerCase(Locale.ROOT).contains(keyword)) {
                        return true;
                    }
                }
                return false;
            }
        });
    }

    void refresh(String message) {
        window.run("正在读取活动与报名记录…", () -> new Snapshot(activities.browse(student),
                registrations.history(student)), snapshot -> {
            var previousActivity = catalog.selected();
            var previousRegistration = history.selected();
            catalog.replace(snapshot.activities());
            history.replace(snapshot.registrations());
            if (previousActivity != null) {
                catalog.selectMatching(row -> row.id() == previousActivity.id());
            }
            if (previousRegistration != null) {
                history.selectMatching(row -> row.id() == previousRegistration.id());
            }
            showSelection();
            updateCancel();
            window.setMessage(message, false);
        });
    }

    private void showSelection() {
        var selected = catalog.selected();
        signUp.setEnabled(selected != null && now().isBefore(selected.deadline()));
        if (selected == null) {
            description.setText("选择一项活动查看介绍。");
        } else {
            String text = selected.description().isBlank() ? "暂无活动介绍。" : selected.description();
            description.setText(selected.title() + "  ·  " + selected.clubName() + "\n" + text);
            description.setCaretPosition(0);
        }
    }

    private void updateCancel() {
        var selected = history.selected();
        cancel.setEnabled(selected != null && selected.status() != Status.CANCELLED
                && now().isBefore(selected.deadline()));
    }

    private void signUp() {
        var selected = catalog.selected();
        if (selected == null) {
            return;
        }
        window.run("正在提交报名…", () -> registrations.signUp(student, selected.id()), result -> {
            tabs.setSelectedIndex(1);
            refresh(result == Status.CONFIRMED ? "报名成功。" : "活动已满，已加入候补。");
        });
    }

    private void cancel() {
        var selected = history.selected();
        if (selected == null || window.busy()) {
            return;
        }
        int choice = JOptionPane.showConfirmDialog(window, "取消「" + selected.activityTitle() + "」的报名？",
                "取消报名", JOptionPane.YES_NO_OPTION);
        if (choice == JOptionPane.YES_OPTION) {
            window.run("正在取消报名…", () -> registrations.cancel(student, selected.activityId(), selected.id()),
                    result -> refresh("报名已取消。"));
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private static final class StudentTabs extends BasicTabbedPaneUI {
        @Override protected void installDefaults() {
            super.installDefaults();
            tabInsets = new Insets(7, 16, 7, 16);
            selectedTabPadInsets = new Insets(0, 0, 0, 0);
            tabAreaInsets = new Insets(8, 24, 0, 0);
            contentBorderInsets = new Insets(0, 0, 0, 0);
        }

        @Override protected void paintTabBackground(Graphics graphics, int placement, int index,
                int x, int y, int width, int height, boolean selected) {
            graphics.setColor(selected ? Ui.SAGE : Ui.PAGE);
            graphics.fillRoundRect(x, y, width, height, 10, 10);
        }

        @Override protected void paintTabBorder(Graphics graphics, int placement, int index,
                int x, int y, int width, int height, boolean selected) {}

        @Override protected void paintContentBorder(Graphics graphics, int placement, int selectedIndex) {}
    }
}
