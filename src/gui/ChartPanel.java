package gui;

import model.ItemCount;

import javax.swing.*;
import java.awt.*;
import java.util.List;

public class ChartPanel extends JPanel {
    private List<ItemCount> data = List.of();

    public ChartPanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(520, 380));
    }

    public void setData(List<ItemCount> data) {
        this.data = data;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setFont(getFont().deriveFont(13f));
        if (data.isEmpty()) {
            g2.drawString("The window is empty. Press Play or Step.", 20, 30);
        } else {
            int row = Math.min(56, (getHeight() - 40) / data.size());
            int max = data.get(0).count;
            int labelW = 120;
            int barMax = Math.max(10, getWidth() - labelW - 70);
            for (int i = 0; i < data.size(); i++) {
                ItemCount ic = data.get(i);
                int y = 28 + i * row;
                int h = Math.max(4, row - 8);
                int w = Math.max(2, barMax * ic.count / max);
                int textY = y + h / 2 + 5;
                g2.setColor(Color.DARK_GRAY);
                g2.drawString((i + 1) + ". " + ic.itemId, 10, textY);
                g2.setColor(i == 0 ? new Color(230, 126, 34) : new Color(52, 120, 190));
                g2.fillRect(labelW, y, w, h);
                g2.setColor(Color.DARK_GRAY);
                g2.drawString(String.valueOf(ic.count), labelW + w + 6, textY);
            }
        }
        g2.dispose();
    }
}