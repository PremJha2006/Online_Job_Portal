package com.jobportal.ui;

import com.jobportal.model.User;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.net.URI;

/**
 * Primary Solid White & Light Blue Java Swing Desktop Application Frame.
 * Hosts 4 distinct UI sections: Job Seeker Hub, Job Provider Console,
 * Become a Job Provider Onboarding Portal, and Admin Console.
 */
public class MainFrame extends JFrame {
    private final AppController ctrl;
    private final CardLayout sectionLayout = new CardLayout();
    private final JPanel sectionContainer = new JPanel(sectionLayout);

    private final SeekerSectionPanel seekerPanel;
    private final ProviderSectionPanel providerPanel;
    private final BecomeProviderPanel becomeProviderPanel;
    private final AdminSectionPanel adminPanel;

    private final JLabel sessionStatusLabel = new JLabel("Session: Guest Visitor");
    private final JButton navSeekerBtn = UiTheme.primaryButton("Job Seeker Hub");
    private final JButton navProviderBtn = UiTheme.whiteButton("Job Provider Console");
    private final JButton navBecomeBtn = UiTheme.whiteButton("Become a Job Provider");
    private final JButton navAdminBtn = UiTheme.whiteButton("Admin Console");

    private final JPanel authControlsPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
    private String activeSection = "SEEKER";

    public MainFrame(AppController ctrl, int webPort, Runnable onCloseCallback) {
        this.ctrl = ctrl;

        setTitle("CareerPulse — Online Job Portal (Java Swing & Web Suite)");
        setSize(1240, 800);
        setMinimumSize(new Dimension(1020, 680));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (onCloseCallback != null) onCloseCallback.run();
            }
        });

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(UiTheme.BG_CANVAS);

        // Top Header (Light Blue Demo/Session Strip + White Section Nav Bar)
        JPanel topBars = new JPanel();
        topBars.setLayout(new BoxLayout(topBars, BoxLayout.Y_AXIS));
        topBars.add(buildTopDemoStrip(webPort));
        topBars.add(buildMainNavBar());

        seekerPanel = new SeekerSectionPanel(ctrl);
        becomeProviderPanel = new BecomeProviderPanel(ctrl);
        providerPanel = new ProviderSectionPanel(ctrl, () -> showSection("BECOME_PROVIDER"));
        adminPanel = new AdminSectionPanel(ctrl);

        sectionContainer.setBackground(UiTheme.BG_CANVAS);
        sectionContainer.add(seekerPanel, "SEEKER");
        sectionContainer.add(providerPanel, "PROVIDER");
        sectionContainer.add(becomeProviderPanel, "BECOME_PROVIDER");
        sectionContainer.add(adminPanel, "ADMIN");

        root.add(topBars, BorderLayout.NORTH);
        root.add(sectionContainer, BorderLayout.CENTER);
        setContentPane(root);

        ctrl.setOnSessionChanged(this::syncSessionControls);
        syncSessionControls();
        showSection("SEEKER");
    }

    private JPanel buildTopDemoStrip(int webPort) {
        JPanel bar = new JPanel(new BorderLayout(10, 0));
        bar.setBackground(UiTheme.BG_LIGHT_BLUE);
        bar.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.BORDER_BLUE),
            new EmptyBorder(6, 16, 6, 16)
        ));

        sessionStatusLabel.setFont(UiTheme.FONT_BOLD);
        sessionStatusLabel.setForeground(UiTheme.NAVY_BLUE);

        JPanel demoBtns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        demoBtns.setOpaque(false);
        JLabel hint = new JLabel("Quick Demo Login:");
        hint.setFont(UiTheme.FONT_SMALL);
        hint.setForeground(UiTheme.DEEP_BLUE);
        demoBtns.add(hint);

        demoBtns.add(makeDemoBtn("Seeker (John)", "john.dev@gmail.com", "SEEKER"));
        demoBtns.add(makeDemoBtn("Provider (TechCorp)", "recruiter@techcorp.com", "PROVIDER"));
        demoBtns.add(makeDemoBtn("Admin (Alex)", "admin@jobportal.com", "ADMIN"));

        JButton openWebBtn = UiTheme.softBlueButton("Open Web UI (:" + webPort + ")");
        openWebBtn.addActionListener(e -> {
            try {
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().browse(new URI("http://localhost:" + webPort));
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Web Portal URL: http://localhost:" + webPort);
            }
        });
        demoBtns.add(openWebBtn);

        bar.add(sessionStatusLabel, BorderLayout.WEST);
        bar.add(demoBtns, BorderLayout.EAST);
        return bar;
    }

    private JButton makeDemoBtn(String label, String email, String targetSection) {
        JButton b = UiTheme.whiteButton(label);
        b.setBorder(new EmptyBorder(4, 10, 4, 10));
        b.addActionListener(e -> ctrl.runAsync(
            () -> ctrl.login(email, "password123"),
            user -> showSection(targetSection),
            err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Login Failed", JOptionPane.ERROR_MESSAGE)
        ));
        return b;
    }

    private JPanel buildMainNavBar() {
        JPanel nav = new JPanel(new BorderLayout(16, 0));
        nav.setBackground(UiTheme.BG_WHITE);
        nav.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, UiTheme.BORDER_NEUTRAL),
            new EmptyBorder(10, 18, 10, 18)
        ));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);

        JLabel brand = new JLabel("CareerPulse");
        brand.setFont(new Font("Segoe UI", Font.BOLD, 20));
        brand.setForeground(UiTheme.PRIMARY_BLUE);
        brand.setBorder(new EmptyBorder(0, 0, 0, 12));
        left.add(brand);

        navSeekerBtn.addActionListener(e -> showSection("SEEKER"));
        navProviderBtn.addActionListener(e -> showSection("PROVIDER"));
        navBecomeBtn.addActionListener(e -> showSection("BECOME_PROVIDER"));
        navAdminBtn.addActionListener(e -> showSection("ADMIN"));

        left.add(navSeekerBtn);
        left.add(navProviderBtn);
        left.add(navBecomeBtn);
        left.add(navAdminBtn);

        authControlsPanel.setOpaque(false);
        nav.add(left, BorderLayout.WEST);
        nav.add(authControlsPanel, BorderLayout.EAST);
        return nav;
    }

    public void showSection(String section) {
        this.activeSection = section;
        sectionLayout.show(sectionContainer, section);
        updateNavStyles();

        if ("SEEKER".equals(section)) seekerPanel.refresh();
        else if ("PROVIDER".equals(section)) providerPanel.refresh();
        else if ("BECOME_PROVIDER".equals(section)) becomeProviderPanel.refresh();
        else if ("ADMIN".equals(section)) adminPanel.refresh();
    }

    private void updateNavStyles() {
        styleNavBtn(navSeekerBtn, "SEEKER".equals(activeSection));
        styleNavBtn(navProviderBtn, "PROVIDER".equals(activeSection));
        styleNavBtn(navBecomeBtn, "BECOME_PROVIDER".equals(activeSection));
        styleNavBtn(navAdminBtn, "ADMIN".equals(activeSection));
    }

    private void styleNavBtn(JButton btn, boolean active) {
        if (active) {
            btn.setBackground(UiTheme.BG_LIGHT_BLUE);
            btn.setForeground(UiTheme.PRIMARY_BLUE);
            btn.setBorder(UiTheme.cardBorder(UiTheme.BORDER_BLUE, 7));
        } else {
            btn.setBackground(UiTheme.BG_WHITE);
            btn.setForeground(UiTheme.TEXT_DARK);
            btn.setBorder(UiTheme.cardBorder(UiTheme.BORDER_NEUTRAL, 7));
        }
    }

    private void syncSessionControls() {
        User u = ctrl.getCurrentUser();
        authControlsPanel.removeAll();

        if (u == null) {
            sessionStatusLabel.setText("Active Session: Guest Visitor (Browse & Apply as Job Provider)");
            navAdminBtn.setVisible(false);
            JButton loginBtn = UiTheme.softBlueButton("Sign In");
            loginBtn.addActionListener(e -> AuthDialogs.showLoginDialog(this, ctrl, () -> {
                User logged = ctrl.getCurrentUser();
                if (logged != null) {
                    if ("admin".equalsIgnoreCase(logged.getRole())) showSection("ADMIN");
                    else if ("employer".equalsIgnoreCase(logged.getRole())) showSection("PROVIDER");
                    else showSection("SEEKER");
                }
            }));
            JButton regBtn = UiTheme.primaryButton("Register");
            regBtn.addActionListener(e -> AuthDialogs.showRegisterDialog(this, ctrl, () -> showSection("SEEKER")));
            authControlsPanel.add(loginBtn);
            authControlsPanel.add(regBtn);
        } else {
            sessionStatusLabel.setText("Active Session: " + u.getName() + "  |  Role: " + u.getRole().toUpperCase());
            navAdminBtn.setVisible("admin".equalsIgnoreCase(u.getRole()));

            JButton notifBtn = UiTheme.softBlueButton("Notifications");
            notifBtn.addActionListener(e -> AuthDialogs.showNotificationsDialog(this, ctrl));
            JButton pwdBtn = UiTheme.whiteButton("Password");
            pwdBtn.addActionListener(e -> AuthDialogs.showChangePasswordDialog(this, ctrl));
            JButton outBtn = UiTheme.dangerButton("Sign Out");
            outBtn.addActionListener(e -> {
                ctrl.logout();
                showSection("SEEKER");
            });

            authControlsPanel.add(notifBtn);
            authControlsPanel.add(pwdBtn);
            authControlsPanel.add(outBtn);
        }

        authControlsPanel.revalidate();
        authControlsPanel.repaint();
    }
}
