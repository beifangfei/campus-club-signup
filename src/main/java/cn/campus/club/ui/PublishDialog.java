package cn.campus.club.ui;

import cn.campus.club.model.Models.Club;
import cn.campus.club.model.Models.NewActivity;
import java.awt.BorderLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

final class PublishDialog extends JDialog {
    private final JComboBox<Club> club;
    private final JTextField title = new JTextField(25);
    private final JTextField location = new JTextField(25);
    private final JSpinner capacity = new JSpinner(new SpinnerNumberModel(30, 1, 999, 1));
    private final JTextField deadline = new JTextField(21);
    private final JTextField start = new JTextField(21);
    private final JTextArea description = new JTextArea(4, 25);
    private final JLabel error = Ui.note("时间格式为 年-月-日 时:分（北京时间）。");
    private NewActivity result;

    PublishDialog(MainWindow owner, List<Club> clubs, LocalDateTime now) {
        super(owner, "发布社团活动", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        club = new JComboBox<>(clubs.toArray(Club[]::new));
        deadline.setText(Ui.date(now.plusDays(1)));
        start.setText(Ui.date(now.plusDays(2)));
        description.setLineWrap(true);
        description.setWrapStyleWord(true);
        var page = Ui.page(8);
        var fields = new JPanel(new GridBagLayout());
        fields.setOpaque(false);
        addField(fields, "社团", club, 0);
        addField(fields, "活动名称", title, 1);
        addField(fields, "地点", location, 2);
        addField(fields, "报名名额", capacity, 3);
        addField(fields, "报名截止", deadline, 4);
        addField(fields, "活动开始", start, 5);
        addField(fields, "活动介绍", Ui.scroll(description), 6);
        page.add(error, BorderLayout.NORTH);
        page.add(fields, BorderLayout.CENTER);
        var publish = Ui.button("确认发布", true);
        var cancel = Ui.button("返回", false);
        publish.addActionListener(event -> accept());
        cancel.addActionListener(event -> dispose());
        page.add(Ui.actions(publish, cancel), BorderLayout.SOUTH);
        setContentPane(page);
        getRootPane().setDefaultButton(publish);
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(owner);
    }

    NewActivity collect() {
        setVisible(true);
        return result;
    }

    private void accept() {
        if (title.getText().isBlank() || location.getText().isBlank()) {
            error.setText("请填写活动名称和地点。");
            return;
        }
        try {
            capacity.commitEdit();
            var format = Ui.DATE.withResolverStyle(ResolverStyle.STRICT);
            var signupTime = LocalDateTime.parse(deadline.getText().strip(), format);
            var startTime = LocalDateTime.parse(start.getText().strip(), format);
            result = new NewActivity(((Club) club.getSelectedItem()).id(), title.getText(), location.getText(),
                    description.getText(), (Integer) capacity.getValue(), signupTime, startTime);
            dispose();
        } catch (java.text.ParseException exception) {
            error.setText("请输入 1 至 999 的整数名额。");
        } catch (DateTimeParseException exception) {
            error.setText("请输入有效的时间，例如 2030-06-01 18:30。");
        }
    }

    private static void addField(JPanel fields, String name, JComponent component, int row) {
        var label = new JLabel(name);
        label.setLabelFor(component);
        component.getAccessibleContext().setAccessibleName(name);
        if (component instanceof JTextField) {
            Ui.styleField(component);
        }
        var constraints = new GridBagConstraints();
        constraints.gridy = row;
        constraints.gridx = 0;
        constraints.anchor = GridBagConstraints.LINE_START;
        constraints.insets = new Insets(5, 5, 5, 11);
        fields.add(label, constraints);
        constraints.gridx = 1;
        constraints.weightx = 1;
        constraints.fill = GridBagConstraints.HORIZONTAL;
        fields.add(component, constraints);
    }
}
