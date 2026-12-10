package cn.campus.club.ui;

import cn.campus.club.model.Models.Activity;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

final class Ui {
    static final Color INK = new Color(20, 47, 43);
    static final Color MUTED = new Color(73, 94, 85);
    static final Color PAGE = new Color(246, 245, 237);
    static final Color LINE = new Color(219, 226, 214);
    static final Color PINE = new Color(34, 90, 70);
    static final Color SAGE = new Color(229, 238, 228);
    static final Color PAPER = new Color(255, 254, 250);
    static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm");

    private Ui() {}

    static String date(LocalDateTime value) {
        return value == null ? "—" : DATE.format(value);
    }

    static JPanel page(int gap) {
        var panel = new JPanel(new BorderLayout(gap, gap));
        panel.setBackground(PAGE);
        panel.setBorder(BorderFactory.createEmptyBorder(16, 24, 14, 24));
        return panel;
    }

    static JPanel actions(JComponent... items) {
        var panel = new JPanel(new FlowLayout(FlowLayout.LEADING, 10, 3));
        panel.setOpaque(false);
        for (var item : items) {
            panel.add(item);
        }
        return panel;
    }

    static JScrollPane scroll(JComponent component) {
        var scroll = new JScrollPane(component);
        scroll.setBorder(BorderFactory.createLineBorder(LINE));
        scroll.getViewport().setBackground(Color.WHITE);
        return scroll;
    }

    static JLabel note(String text) {
        var label = new JLabel(text);
        label.setForeground(MUTED);
        return label;
    }

    static JLabel heading(String text) {
        var label = new JLabel(text);
        label.setForeground(INK);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 22f));
        return label;
    }

    static JPanel toolbar(String title, JPanel controls) {
        var panel = new JPanel(new BorderLayout(12, 0));
        panel.setOpaque(false);
        panel.add(heading(title), BorderLayout.WEST);
        panel.add(controls, BorderLayout.EAST);
        return panel;
    }

    static void styleField(JComponent field) {
        field.setBackground(PAPER);
        field.setForeground(INK);
        field.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE),
                BorderFactory.createEmptyBorder(8, 11, 8, 11)));
    }

    static JButton button(String text, boolean primary) {
        return new ThemedButton(text, primary);
    }

    private static final class ThemedButton extends JButton {
        private final boolean primary;

        private ThemedButton(String text, boolean primary) {
            super(text);
            this.primary = primary;
            setContentAreaFilled(false);
            setOpaque(false);
            setFocusPainted(false);
            setBorder(BorderFactory.createEmptyBorder(9, 15, 9, 15));
            setForeground(primary ? Color.WHITE : INK);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override public Dimension getPreferredSize() {
            var size = super.getPreferredSize();
            return new Dimension(size.width, Math.max(36, size.height));
        }

        @Override protected void paintComponent(Graphics graphics) {
            var surface = (Graphics2D) graphics.create();
            surface.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color fill = primary ? PINE : PAPER;
            if (!isEnabled()) {
                fill = new Color(235, 238, 231);
            } else if (getModel().isPressed() || getModel().isRollover()) {
                fill = primary ? INK : SAGE;
            }
            surface.setColor(fill);
            surface.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            if (!primary || hasFocus()) {
                surface.setColor(hasFocus() ? new Color(158, 137, 92) : LINE);
                surface.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            }
            surface.dispose();
            super.paintComponent(graphics);
        }
    }

    static String phase(Activity activity, LocalDateTime now) {
        if (!now.isBefore(activity.start())) {
            return "已开始";
        }
        if (!now.isBefore(activity.deadline())) {
            return "报名截止";
        }
        return activity.remaining() > 0 ? "报名中" : "可候补";
    }
}
