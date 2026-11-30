package com.jobportal.ui;

import javax.swing.*;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure Java2D solid white & light blue bar chart component for dashboard analytics.
 */
public class SimpleBarChartPanel extends JPanel {
    private final String title;
    private Map<String, Integer> data = new LinkedHashMap<>();

    public SimpleBarChartPanel(String title) {
        this.title = title;
        setBackground(UiTheme.BG_WHITE);
        setBorder(UiTheme.cardBorder(UiTheme.BORDER_NEUTRAL, 14));
        setPreferredSize(new Dimension(420, 220));
    }

    public void setData(Map<String, Integer> data) {
        this.data = data != null ? new LinkedHashMap<>(data) : new LinkedHashMap<>();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g2.setColor(UiTheme.NAVY_BLUE);
        g2.setFont(UiTheme.FONT_BOLD);
        g2.drawString(title, 14, 24);

        if (data.isEmpty()) {
            g2.setColor(UiTheme.TEXT_MUTED);
            g2.setFont(UiTheme.FONT_SMALL);
            g2.drawString("No analytics data available yet.", 14, 60);
            g2.dispose();
            return;
        }

        int width = getWidth();
        int height = getHeight();
        int chartTop = 42;
        int chartBottom = height - 38;
        int chartHeight = Math.max(40, chartBottom - chartTop);
        int leftPad = 24;
        int rightPad = 20;
        int usableWidth = Math.max(60, width - leftPad - rightPad);

        int maxVal = 1;
        for (Integer v : data.values()) {
            if (v != null && v > maxVal) maxVal = v;
        }

        // Baseline
        g2.setColor(UiTheme.BORDER_BLUE);
        g2.drawLine(leftPad, chartBottom, width - rightPad, chartBottom);

        int count = data.size();
        int slotWidth = usableWidth / count;
        int barWidth = Math.max(18, Math.min(48, slotWidth - 16));

        int idx = 0;
        for (Map.Entry<String, Integer> entry : data.entrySet()) {
            int val = entry.getValue() != null ? entry.getValue() : 0;
            int barHeight = (int) Math.round(((double) val / maxVal) * (chartHeight - 16));
            int x = leftPad + idx * slotWidth + (slotWidth - barWidth) / 2;
            int y = chartBottom - barHeight;

            // Solid Cerulean Blue bar (with light blue highlight for alternating items)
            g2.setColor(idx % 2 == 0 ? UiTheme.PRIMARY_BLUE : new Color(0x38, 0xBD, 0xF8));
            g2.fillRoundRect(x, y, barWidth, barHeight, 6, 6);

            // Value above bar
            g2.setColor(UiTheme.NAVY_BLUE);
            g2.setFont(UiTheme.FONT_BOLD);
            String valStr = String.valueOf(val);
            int valW = g2.getFontMetrics().stringWidth(valStr);
            g2.drawString(valStr, x + (barWidth - valW) / 2, Math.max(chartTop, y - 4));

            // Label below baseline
            g2.setColor(UiTheme.TEXT_MUTED);
            g2.setFont(UiTheme.FONT_SMALL);
            String lbl = entry.getKey();
            if (lbl.length() > 11) lbl = lbl.substring(0, 10) + "..";
            int lblW = g2.getFontMetrics().stringWidth(lbl);
            g2.drawString(lbl, x + (barWidth - lblW) / 2, chartBottom + 16);

            idx++;
        }

        g2.dispose();
    }
}
