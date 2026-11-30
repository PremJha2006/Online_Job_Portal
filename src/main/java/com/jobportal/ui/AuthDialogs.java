package com.jobportal.ui;

import com.jobportal.model.Notification;
import com.jobportal.model.User;
import com.jobportal.security.PasswordUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/**
 * Solid white & light blue modal dialogs for Sign In, Registration,
 * Change Password, Password Reset, and Notifications Inbox.
 */
public final class AuthDialogs {
    private AuthDialogs() {}

    public static void showLoginDialog(Component parent, AppController ctrl, Runnable onLoggedIn) {
        JPanel form = new JPanel(new GridLayout(0, 1, 6, 6));
        form.setBackground(UiTheme.BG_WHITE);
        JTextField emailField = UiTheme.styledField("");
        JPasswordField passField = new JPasswordField();
        passField.setBorder(emailField.getBorder());

        form.add(new JLabel("Email Address:"));
        form.add(emailField);
        form.add(new JLabel("Password:"));
        form.add(passField);

        int res = JOptionPane.showConfirmDialog(parent, form, "Sign In to CareerPulse",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        String email = emailField.getText().trim();
        String pass = new String(passField.getPassword());

        ctrl.runAsync(
            () -> ctrl.login(email, pass),
            user -> {
                JOptionPane.showMessageDialog(parent, "Welcome back, " + user.getName() + " (" + user.getRole() + ")!");
                if (onLoggedIn != null) onLoggedIn.run();
            },
            err -> JOptionPane.showMessageDialog(parent, err.getMessage(), "Sign In Failed", JOptionPane.ERROR_MESSAGE)
        );
    }

    public static void showRegisterDialog(Component parent, AppController ctrl, Runnable onRegistered) {
        JPanel form = new JPanel(new GridLayout(0, 1, 6, 6));
        form.setBackground(UiTheme.BG_WHITE);
        JTextField nameField = UiTheme.styledField("");
        JTextField emailField = UiTheme.styledField("");
        JPasswordField passField = new JPasswordField();
        passField.setBorder(emailField.getBorder());
        JTextField titleField = UiTheme.styledField("");
        JTextField locField = UiTheme.styledField("");

        form.add(new JLabel("Full Name *"));
        form.add(nameField);
        form.add(new JLabel("Email Address *"));
        form.add(emailField);
        form.add(new JLabel("Password (min 8 chars, letters & numbers) *"));
        form.add(passField);
        form.add(new JLabel("Professional Title"));
        form.add(titleField);
        form.add(new JLabel("Location"));
        form.add(locField);

        int res = JOptionPane.showConfirmDialog(parent, form, "Register Job Seeker Account",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        ctrl.runAsync(
            () -> ctrl.registerSeeker(nameField.getText(), emailField.getText(),
                new String(passField.getPassword()), titleField.getText(), locField.getText()),
            user -> {
                JOptionPane.showMessageDialog(parent, "Account created! Signed in as " + user.getName());
                if (onRegistered != null) onRegistered.run();
            },
            err -> JOptionPane.showMessageDialog(parent, err.getMessage(), "Registration Failed", JOptionPane.ERROR_MESSAGE)
        );
    }

    public static void showChangePasswordDialog(Component parent, AppController ctrl) {
        User current = ctrl.getCurrentUser();
        if (current == null) return;

        JPanel form = new JPanel(new GridLayout(0, 1, 6, 6));
        form.setBackground(UiTheme.BG_WHITE);
        JPasswordField currField = new JPasswordField();
        JPasswordField newField = new JPasswordField();
        currField.setBorder(UiTheme.styledField("").getBorder());
        newField.setBorder(currField.getBorder());

        form.add(new JLabel("Current Password *"));
        form.add(currField);
        form.add(new JLabel("New Password (min 8 chars, letters + numbers) *"));
        form.add(newField);

        int res = JOptionPane.showConfirmDialog(parent, form, "Change Account Password",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        String currPwd = new String(currField.getPassword());
        String newPwd = new String(newField.getPassword());

        ctrl.runAsync(() -> {
            if (!PasswordUtil.verifyPassword(currPwd, current.getPassword())) {
                throw new IllegalArgumentException("Current password is incorrect.");
            }
            String err = PasswordUtil.validateStrength(newPwd);
            if (err != null) throw new IllegalArgumentException(err);
            String newHash = PasswordUtil.hashPassword(newPwd);
            ctrl.getDb().updatePasswordHash(current.getId(), newHash);
            ctrl.getDb().logActivity("password_changed", current.getName(), current.getRole(), "Updated password via Swing GUI");
            ctrl.refreshCurrentUser();
            return true;
        }, ok -> JOptionPane.showMessageDialog(parent, "Password updated securely using PBKDF2-HMAC-SHA256!"),
           err -> JOptionPane.showMessageDialog(parent, err.getMessage(), "Password Update Error", JOptionPane.ERROR_MESSAGE));
    }

    public static void showNotificationsDialog(Component parent, AppController ctrl) {
        User user = ctrl.getCurrentUser();
        if (user == null) return;

        ctrl.runAsync(() -> ctrl.getDb().getNotificationsForUser(user.getId()), list -> {
            JPanel panel = new JPanel(new BorderLayout(8, 8));
            panel.setBackground(UiTheme.BG_WHITE);
            panel.setPreferredSize(new Dimension(440, 300));

            JPanel rows = new JPanel();
            rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
            rows.setBackground(UiTheme.BG_WHITE);

            if (list.isEmpty()) {
                JLabel empty = new JLabel("No notifications yet.");
                empty.setBorder(new EmptyBorder(20, 20, 20, 20));
                rows.add(empty);
            } else {
                for (Notification n : list) {
                    JPanel card = new JPanel(new BorderLayout(4, 4));
                    card.setBackground(n.isRead() ? UiTheme.BG_WHITE : UiTheme.BG_SOFT_BLUE);
                    card.setBorder(UiTheme.cardBorder(UiTheme.BORDER_BLUE, 10));
                    card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
                    JLabel t = new JLabel(n.getTitle());
                    t.setFont(UiTheme.FONT_BOLD);
                    t.setForeground(UiTheme.NAVY_BLUE);
                    JLabel m = new JLabel("<html>" + n.getMessage() + "</html>");
                    m.setFont(UiTheme.FONT_SMALL);
                    card.add(t, BorderLayout.NORTH);
                    card.add(m, BorderLayout.CENTER);
                    rows.add(card);
                    rows.add(Box.createVerticalStrut(6));
                }
            }

            JScrollPane scroll = new JScrollPane(rows);
            scroll.setBorder(null);
            panel.add(scroll, BorderLayout.CENTER);

            JButton markRead = UiTheme.softBlueButton("Mark All Read");
            markRead.addActionListener(e -> ctrl.runAsync(() -> {
                ctrl.getDb().markNotificationsRead(user.getId());
                return true;
            }, ok -> JOptionPane.showMessageDialog(parent, "All notifications marked as read."), null));
            panel.add(markRead, BorderLayout.SOUTH);

            JOptionPane.showMessageDialog(parent, panel, "Notifications Inbox", JOptionPane.PLAIN_MESSAGE);
        }, null);
    }
}
