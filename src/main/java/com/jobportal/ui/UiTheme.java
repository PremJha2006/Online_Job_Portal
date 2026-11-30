package com.jobportal.ui;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;

/**
 * Centralized solid white and light blue UI theme constants and Swing component builders.
 */
public final class UiTheme {
    public static final Color BG_CANVAS = new Color(0xF4, 0xF9, 0xFD);      // #f4f9fd
    public static final Color BG_WHITE = Color.WHITE;                        // #ffffff
    public static final Color BG_LIGHT_BLUE = new Color(0xE0, 0xF2, 0xFE);  // #e0f2fe
    public static final Color BG_SOFT_BLUE = new Color(0xF0, 0xF7, 0xFF);   // #f0f7ff
    public static final Color BORDER_BLUE = new Color(0xBA, 0xE6, 0xFD);    // #bae6fd
    public static final Color BORDER_NEUTRAL = new Color(0xE2, 0xE8, 0xF0); // #e2e8f0
    public static final Color PRIMARY_BLUE = new Color(0x02, 0x84, 0xC7);   // #0284c7
    public static final Color DEEP_BLUE = new Color(0x03, 0x69, 0xA1);      // #0369a1
    public static final Color NAVY_BLUE = new Color(0x0C, 0x4A, 0x6E);      // #0c4a6e
    public static final Color TEXT_DARK = new Color(0x0F, 0x17, 0x2A);      // #0f172a
    public static final Color TEXT_MUTED = new Color(0x64, 0x74, 0x8B);     // #64748b
    public static final Color SUCCESS_BG = new Color(0xEC, 0xFD, 0xF5);
    public static final Color SUCCESS_FG = new Color(0x04, 0x78, 0x57);
    public static final Color DANGER_BG = new Color(0xFE, 0xF2, 0xF2);
    public static final Color DANGER_FG = new Color(0xB9, 0x1C, 0x1C);
    public static final Color WARN_BG = new Color(0xFF, 0xFB, 0xEB);
    public static final Color WARN_FG = new Color(0xB4, 0x53, 0x09);

    public static final Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 22);
    public static final Font FONT_HEADING = new Font("Segoe UI", Font.BOLD, 15);
    public static final Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BOLD = new Font("Segoe UI", Font.BOLD, 12);
    public static final Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 11);

    private UiTheme() {}

    public static Border cardBorder(Color lineColor, int pad) {
        return new CompoundBorder(new LineBorder(lineColor, 1, true), new EmptyBorder(pad, pad, pad, pad));
    }

    public static JPanel createWhiteCard(int pad) {
        JPanel p = new JPanel();
        p.setBackground(BG_WHITE);
        p.setBorder(cardBorder(BORDER_NEUTRAL, pad));
        return p;
    }

    public static JPanel createLightBlueBanner(int pad) {
        JPanel p = new JPanel();
        p.setBackground(BG_LIGHT_BLUE);
        p.setBorder(cardBorder(BORDER_BLUE, pad));
        return p;
    }

    public static JButton primaryButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(PRIMARY_BLUE);
        btn.setForeground(Color.WHITE);
        btn.setFont(FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setBorderPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(8, 16, 8, 16));
        return btn;
    }

    public static JButton softBlueButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(BG_SOFT_BLUE);
        btn.setForeground(DEEP_BLUE);
        btn.setFont(FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE, 1, true), new EmptyBorder(7, 14, 7, 14)));
        return btn;
    }

    public static JButton whiteButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(BG_WHITE);
        btn.setForeground(TEXT_DARK);
        btn.setFont(FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new CompoundBorder(new LineBorder(BORDER_NEUTRAL, 1, true), new EmptyBorder(7, 14, 7, 14)));
        return btn;
    }

    public static JButton dangerButton(String text) {
        JButton btn = new JButton(text);
        btn.setBackground(DANGER_BG);
        btn.setForeground(DANGER_FG);
        btn.setFont(FONT_BOLD);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new CompoundBorder(new LineBorder(new Color(0xFC, 0xA5, 0xA5), 1, true), new EmptyBorder(7, 14, 7, 14)));
        return btn;
    }

    public static JLabel statusBadge(String text, Color bg, Color fg) {
        JLabel lbl = new JLabel(text.toUpperCase());
        lbl.setOpaque(true);
        lbl.setBackground(bg);
        lbl.setForeground(fg);
        lbl.setFont(new Font("Segoe UI", Font.BOLD, 10));
        lbl.setBorder(new EmptyBorder(3, 8, 3, 8));
        return lbl;
    }

    public static void styleTable(JTable table) {
        table.setBackground(BG_WHITE);
        table.setForeground(TEXT_DARK);
        table.setFont(FONT_BODY);
        table.setRowHeight(30);
        table.setGridColor(BORDER_NEUTRAL);
        table.setSelectionBackground(BG_LIGHT_BLUE);
        table.setSelectionForeground(NAVY_BLUE);
        table.getTableHeader().setBackground(BG_SOFT_BLUE);
        table.getTableHeader().setForeground(DEEP_BLUE);
        table.getTableHeader().setFont(FONT_BOLD);
    }

    public static JTextField styledField(String initialText) {
        JTextField tf = new JTextField(initialText != null ? initialText : "");
        tf.setFont(FONT_BODY);
        tf.setBackground(BG_WHITE);
        tf.setForeground(TEXT_DARK);
        tf.setBorder(new CompoundBorder(new LineBorder(new Color(0xCB, 0xD5, 0xE1), 1, true), new EmptyBorder(6, 10, 6, 10)));
        return tf;
    }
}
