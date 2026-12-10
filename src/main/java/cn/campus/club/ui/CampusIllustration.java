package cn.campus.club.ui;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.JPanel;

final class CampusIllustration extends JPanel {
    private static final BufferedImage IMAGE = load();

    CampusIllustration() {
        setBackground(Ui.PINE);
        getAccessibleContext().setAccessibleName("学生在校园布置社团活动摊位的插画");
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (IMAGE == null) {
            return;
        }
        double scale = Math.max((double) getWidth() / IMAGE.getWidth(), (double) getHeight() / IMAGE.getHeight());
        int width = (int) Math.ceil(IMAGE.getWidth() * scale);
        int height = (int) Math.ceil(IMAGE.getHeight() * scale);
        var view = (Graphics2D) graphics.create();
        view.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        view.drawImage(IMAGE, (getWidth() - width) / 2, (getHeight() - height) / 2, width, height, this);
        view.dispose();
    }

    private static BufferedImage load() {
        try (var data = CampusIllustration.class.getResourceAsStream("/images/campus-club-fair.png")) {
            if (data != null) {
                return ImageIO.read(data);
            }
            throw new IOException("Campus illustration resource missing");
        } catch (IOException exception) {
            System.getLogger(CampusIllustration.class.getName())
                    .log(System.Logger.Level.WARNING, "Could not load campus illustration", exception);
            return null;
        }
    }
}
