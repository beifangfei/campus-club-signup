package cn.campus.club.ui;

import cn.campus.club.model.Models.Activity;
import cn.campus.club.model.Models.Registration;
import cn.campus.club.model.Models.Status;
import cn.campus.club.model.Models.User;
import cn.campus.club.service.ActivityService;
import cn.campus.club.service.RegistrationService;
import java.awt.BorderLayout;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;

final class OrganizerPanel extends JPanel {
    private record Snapshot(List<Activity> activities, Activity selected, List<Registration> roster) {}

    private final MainWindow window;
    private final User organizer;
    private final ActivityService activities;
    private final RegistrationService registrations;
    private final Clock clock;
    private final JButton showRoster = Ui.button("查看名单", false);
    private final JButton checkIn = Ui.button("为所选学生签到", true);
    private final JLabel totals = Ui.note("请选择一项活动并查看名单。");
    private final RecordTable<Activity> catalog;
    private final RecordTable<Registration> roster = new RecordTable<>(List.of(
            new RecordTable.Column<>("学生", Registration::studentName),
            new RecordTable.Column<>("账号", Registration::studentUsername),
            new RecordTable.Column<>("报名状态", row -> row.status().label()),
            new RecordTable.Column<>("报名时间", row -> Ui.date(row.submittedAt())),
            new RecordTable.Column<>("签到时间", row -> Ui.date(row.checkedInAt()))));
    private Activity shownActivity;

    OrganizerPanel(MainWindow window, User organizer, ActivityService activities,
                   RegistrationService registrations, Clock clock) {
        super(new BorderLayout());
        this.window = window;
        this.organizer = organizer;
        this.activities = activities;
        this.registrations = registrations;
        this.clock = clock;
        catalog = new RecordTable<>(List.of(
                new RecordTable.Column<>("活动", Activity::title),
                new RecordTable.Column<>("社团", Activity::clubName),
                new RecordTable.Column<>("开始时间", activity -> Ui.date(activity.start())),
                new RecordTable.Column<>("活动状态", activity -> Ui.phase(activity, now())),
                new RecordTable.Column<>("名额", Integer.class, Activity::capacity),
                new RecordTable.Column<>("正式报名", Integer.class, Activity::confirmed),
                new RecordTable.Column<>("候补", Integer.class, Activity::waiting),
                new RecordTable.Column<>("实到", Integer.class, Activity::checkedIn)));
        catalog.getColumnModel().getColumn(0).setPreferredWidth(205);
        catalog.getColumnModel().getColumn(2).setPreferredWidth(160);
        for (int column = 4; column < 8; column++) {
            catalog.getColumnModel().getColumn(column).setPreferredWidth(75);
        }
        var publish = Ui.button("发布活动", true);
        publish.addActionListener(event -> publish());
        var refresh = Ui.button("刷新", false);
        refresh.addActionListener(event -> refresh(selectedActivityId(), "活动和名单已刷新。"));
        showRoster.addActionListener(event -> refresh(selectedActivityId(), "已读取活动名单。"));
        checkIn.addActionListener(event -> checkIn());
        showRoster.setEnabled(false);
        checkIn.setEnabled(false);
        catalog.getSelectionModel().addListSelectionListener(event -> verifySelection());
        roster.getSelectionModel().addListSelectionListener(event -> updateCheckIn());

        var top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(Ui.toolbar("活动管理", Ui.actions(refresh, showRoster, publish)), BorderLayout.NORTH);
        top.add(Ui.scroll(catalog), BorderLayout.CENTER);
        var bottom = new JPanel(new BorderLayout(0, 8));
        bottom.setOpaque(false);
        bottom.add(Ui.toolbar("活动名单", Ui.actions(totals, checkIn)), BorderLayout.NORTH);
        bottom.add(Ui.scroll(roster), BorderLayout.CENTER);
        var split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, top, bottom);
        split.setBackground(Ui.PAGE);
        split.setDividerSize(12);
        split.setResizeWeight(0.52);
        split.setDividerLocation(277);
        split.setBorder(null);
        var page = Ui.page(10);
        page.add(split);
        add(page);
    }

    void refresh(long activityId, String message) {
        window.run("正在读取活动与名单…", () -> {
            var list = activities.managed(organizer);
            var activity = list.stream().filter(row -> row.id() == activityId).findFirst().orElse(null);
            var people = activity == null ? List.<Registration>of() : registrations.roster(organizer, activityId);
            return new Snapshot(list, activity, people);
        }, snapshot -> {
            catalog.replace(snapshot.activities());
            if (snapshot.selected() != null) {
                catalog.selectMatching(row -> row.id() == activityId);
            }
            shownActivity = snapshot.selected();
            roster.replace(snapshot.roster());
            if (shownActivity != null) {
                long confirmed = snapshot.roster().stream().filter(row -> row.status() == Status.CONFIRMED).count();
                long waiting = snapshot.roster().size() - confirmed;
                long checkedIn = snapshot.roster().stream().filter(row -> row.checkedInAt() != null).count();
                totals.setText(shownActivity.title() + "   ·   正式 " + confirmed
                        + "   候补 " + waiting + "   实到 " + checkedIn);
            }
            updateCheckIn();
            window.setMessage(message, false);
        });
    }

    private void verifySelection() {
        long selection = selectedActivityId();
        showRoster.setEnabled(selection != 0);
        if (shownActivity != null && shownActivity.id() != selection) {
            shownActivity = null;
            roster.replace(List.of());
        }
        if (shownActivity == null) {
            totals.setText("请选择一项活动并查看名单。");
        }
        updateCheckIn();
    }

    private void updateCheckIn() {
        var student = roster.selected();
        boolean available = shownActivity != null && student != null && student.status() == Status.CONFIRMED
                && student.checkedInAt() == null && !now().isBefore(shownActivity.start());
        checkIn.setEnabled(available);
    }

    private long selectedActivityId() {
        var selected = catalog.selected();
        return selected == null ? 0 : selected.id();
    }

    private void publish() {
        window.run("正在读取可管理的社团…", () -> activities.clubs(organizer), clubs -> {
            if (clubs.isEmpty()) {
                window.setMessage("当前账号还未分配社团。", true);
                return;
            }
            window.setMessage("请填写活动发布信息。", false);
            var form = new PublishDialog(window, clubs, now()).collect();
            if (form == null) {
                window.setMessage("已关闭发布窗口。", false);
                return;
            }
            window.run("正在发布活动…", () -> activities.publish(organizer, form),
                    id -> refresh(id, "活动已发布，学生可以在活动大厅查看。"));
        });
    }

    private void checkIn() {
        var student = roster.selected();
        if (shownActivity == null || student == null) {
            return;
        }
        long activityId = shownActivity.id();
        window.run("正在签到…", () -> {
            registrations.checkIn(organizer, activityId, student.id());
            return student.studentName();
        }, name -> refresh(activityId, name + "已签到。"));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
