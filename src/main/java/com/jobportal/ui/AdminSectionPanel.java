package com.jobportal.ui;

import com.jobportal.model.*;
import com.jobportal.security.PasswordUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.*;
import java.util.List;

/**
 * Super Administrator Governance Console (User CRUD, Job Approvals,
 * Provider Onboarding Approvals, Analytics, Audit Logs, and System Settings).
 */
public class AdminSectionPanel extends JPanel {
    private final AppController ctrl;

    private final CardLayout tabLayout = new CardLayout();
    private final JPanel tabBody = new JPanel(tabLayout);
    private final JPanel tabBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));

    private final DefaultTableModel usersModel = new DefaultTableModel(
        new Object[]{"ID", "Name", "Email", "Role", "Status"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable usersTable = new JTable(usersModel);

    private final DefaultTableModel jobsModel = new DefaultTableModel(
        new Object[]{"ID", "Title", "Company", "Category", "Approval", "Status"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable jobsTable = new JTable(jobsModel);

    private final DefaultTableModel providerAppsModel = new DefaultTableModel(
        new Object[]{"ID", "Company", "Applicant", "Email", "Industry", "Status"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable providerAppsTable = new JTable(providerAppsModel);

    private final SimpleBarChartPanel categoryChart = new SimpleBarChartPanel("Jobs by Category");
    private final JPanel statsKpiGrid = new JPanel(new GridLayout(1, 4, 12, 12));

    private final DefaultTableModel logsModel = new DefaultTableModel(
        new Object[]{"Timestamp", "User", "Role", "Action", "Details"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable logsTable = new JTable(logsModel);

    private final JPanel settingsContainer = new JPanel(new BorderLayout());

    private String currentTab = "USERS";

    public AdminSectionPanel(AppController ctrl) {
        this.ctrl = ctrl;
        setLayout(new BorderLayout(0, 14));
        setBackground(UiTheme.BG_CANVAS);
        setBorder(new EmptyBorder(16, 20, 20, 20));

        JPanel header = UiTheme.createLightBlueBanner(18);
        header.setLayout(new BorderLayout(0, 12));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel title = new JLabel("Super Administrator Console — Governance & Verification");
        title.setFont(UiTheme.FONT_TITLE);
        title.setForeground(UiTheme.NAVY_BLUE);
        JButton refreshBtn = UiTheme.primaryButton("Refresh Data");
        refreshBtn.addActionListener(e -> refresh());
        top.add(title, BorderLayout.WEST);
        top.add(refreshBtn, BorderLayout.EAST);

        tabBar.setOpaque(false);
        header.add(top, BorderLayout.NORTH);
        header.add(tabBar, BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);

        tabBody.setBackground(UiTheme.BG_WHITE);
        tabBody.setBorder(UiTheme.cardBorder(UiTheme.BORDER_NEUTRAL, 16));
        tabBody.add(buildUsersTab(), "USERS");
        tabBody.add(buildJobsTab(), "JOBS");
        tabBody.add(buildProviderAppsTab(), "PROVIDER_APPS");
        tabBody.add(buildStatsTab(), "STATS");
        tabBody.add(buildLogsTab(), "LOGS");
        tabBody.add(settingsContainer, "SETTINGS");

        add(tabBody, BorderLayout.CENTER);
        refresh();
    }

    private JPanel buildUsersTab() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(UiTheme.BG_WHITE);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setBackground(UiTheme.BG_WHITE);
        JButton addBtn = UiTheme.primaryButton("+ Create User");
        addBtn.addActionListener(e -> openCreateUserDialog());
        JButton toggleBtn = UiTheme.softBlueButton("Toggle Active/Suspended");
        toggleBtn.addActionListener(e -> handleToggleUserStatus());
        JButton delBtn = UiTheme.dangerButton("Delete User");
        delBtn.addActionListener(e -> handleDeleteUser());
        btns.add(addBtn);
        btns.add(toggleBtn);
        btns.add(delBtn);

        UiTheme.styleTable(usersTable);
        p.add(btns, BorderLayout.NORTH);
        p.add(new JScrollPane(usersTable), BorderLayout.CENTER);
        return p;
    }

    private JPanel buildJobsTab() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(UiTheme.BG_WHITE);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setBackground(UiTheme.BG_WHITE);
        JButton approveBtn = UiTheme.primaryButton("Approve Selected Job");
        approveBtn.addActionListener(e -> handleJobDecision("approved"));
        JButton rejectBtn = UiTheme.dangerButton("Reject Selected Job");
        rejectBtn.addActionListener(e -> handleJobDecision("rejected"));
        btns.add(approveBtn);
        btns.add(rejectBtn);

        UiTheme.styleTable(jobsTable);
        p.add(btns, BorderLayout.NORTH);
        p.add(new JScrollPane(jobsTable), BorderLayout.CENTER);
        return p;
    }

    private JPanel buildProviderAppsTab() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(UiTheme.BG_WHITE);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setBackground(UiTheme.BG_WHITE);
        JButton approveBtn = UiTheme.primaryButton("Approve & Grant Provider Access");
        approveBtn.addActionListener(e -> handleProviderDecision("approved"));
        JButton rejectBtn = UiTheme.dangerButton("Reject Provider Request");
        rejectBtn.addActionListener(e -> handleProviderDecision("rejected"));
        btns.add(approveBtn);
        btns.add(rejectBtn);

        UiTheme.styleTable(providerAppsTable);
        p.add(btns, BorderLayout.NORTH);
        p.add(new JScrollPane(providerAppsTable), BorderLayout.CENTER);
        return p;
    }

    private JPanel buildStatsTab() {
        JPanel p = new JPanel(new BorderLayout(0, 14));
        p.setBackground(UiTheme.BG_WHITE);
        statsKpiGrid.setBackground(UiTheme.BG_WHITE);
        p.add(statsKpiGrid, BorderLayout.NORTH);
        p.add(categoryChart, BorderLayout.CENTER);
        return p;
    }

    private JPanel buildLogsTab() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(UiTheme.BG_WHITE);
        UiTheme.styleTable(logsTable);
        p.add(new JScrollPane(logsTable), BorderLayout.CENTER);
        return p;
    }

    public void refresh() {
        User u = ctrl.getCurrentUser();
        if (u == null || !"admin".equalsIgnoreCase(u.getRole())) {
            return;
        }
        rebuildTabs();
        loadCurrentTab();
    }

    private void rebuildTabs() {
        tabBar.removeAll();
        String[][] tabs = {
            {"User Accounts", "USERS"},
            {"Job Approvals Queue", "JOBS"},
            {"Provider Applications", "PROVIDER_APPS"},
            {"Platform Statistics", "STATS"},
            {"Live Audit Feed", "LOGS"},
            {"System Settings", "SETTINGS"}
        };
        for (String[] t : tabs) {
            JButton btn = t[1].equals(currentTab) ? UiTheme.primaryButton(t[0]) : UiTheme.whiteButton(t[0]);
            btn.addActionListener(e -> {
                currentTab = t[1];
                tabLayout.show(tabBody, t[1]);
                rebuildTabs();
                loadCurrentTab();
            });
            tabBar.add(btn);
        }
        tabBar.revalidate();
        tabBar.repaint();
    }

    private void loadCurrentTab() {
        switch (currentTab) {
            case "USERS": loadUsers(); break;
            case "JOBS": loadJobs(); break;
            case "PROVIDER_APPS": loadProviderApps(); break;
            case "STATS": loadStats(); break;
            case "LOGS": loadLogs(); break;
            case "SETTINGS": loadSettings(); break;
            default: loadUsers();
        }
    }

    private void loadUsers() {
        ctrl.runAsync(() -> {
            ctrl.getAuthService().requireRole(ctrl.getCurrentUser(), "admin");
            return ctrl.getDb().getAllUsers();
        }, list -> {
            usersModel.setRowCount(0);
            for (User u : list) {
                usersModel.addRow(new Object[]{u.getId(), u.getName(), u.getEmail(), u.getRole(), u.getStatus()});
            }
        }, null);
    }

    private void openCreateUserDialog() {
        JPanel form = new JPanel(new GridLayout(0, 1, 6, 6));
        form.setBackground(UiTheme.BG_WHITE);
        JTextField nameF = UiTheme.styledField("");
        JTextField emailF = UiTheme.styledField("");
        JPasswordField pwdF = new JPasswordField();
        pwdF.setBorder(nameF.getBorder());
        JComboBox<String> roleBox = new JComboBox<>(new String[]{"seeker", "employer", "admin"});

        form.add(new JLabel("Full Name *")); form.add(nameF);
        form.add(new JLabel("Email *")); form.add(emailF);
        form.add(new JLabel("Password (8+ chars, letters + numbers) *")); form.add(pwdF);
        form.add(new JLabel("Role *")); form.add(roleBox);

        if (JOptionPane.showConfirmDialog(this, form, "Create User", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;

        ctrl.runAsync(() -> {
            ctrl.getAuthService().requireRole(ctrl.getCurrentUser(), "admin");
            String pwd = new String(pwdF.getPassword());
            String err = PasswordUtil.validateStrength(pwd);
            if (err != null) throw new IllegalArgumentException(err);
            User u = new User();
            u.setName(nameF.getText().trim());
            u.setEmail(emailF.getText().trim());
            u.setPassword(PasswordUtil.hashPassword(pwd));
            u.setRole(String.valueOf(roleBox.getSelectedItem()));
            u.setStatus("active");
            return ctrl.getDb().createUser(u);
        }, created -> loadUsers(), err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Error", JOptionPane.ERROR_MESSAGE));
    }

    private void handleToggleUserStatus() {
        int row = usersTable.getSelectedRow();
        if (row < 0) return;
        String id = String.valueOf(usersModel.getValueAt(row, 0));
        String status = String.valueOf(usersModel.getValueAt(row, 4));
        ctrl.runAsync(() -> {
            ctrl.getAuthService().requireRole(ctrl.getCurrentUser(), "admin");
            User upd = new User();
            upd.setStatus("active".equalsIgnoreCase(status) ? "suspended" : "active");
            return ctrl.getDb().updateUser(id, upd);
        }, ok -> loadUsers(), null);
    }

    private void handleDeleteUser() {
        int row = usersTable.getSelectedRow();
        if (row < 0) return;
        String id = String.valueOf(usersModel.getValueAt(row, 0));
        if (id.equals(ctrl.getCurrentUser().getId())) {
            JOptionPane.showMessageDialog(this, "Cannot delete your own active Admin account.");
            return;
        }
        if (JOptionPane.showConfirmDialog(this, "Delete user " + id + "?", "Confirm", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        ctrl.runAsync(() -> {
            ctrl.getAuthService().requireRole(ctrl.getCurrentUser(), "admin");
            return ctrl.getDb().deleteUser(id);
        }, ok -> loadUsers(), null);
    }

    private void loadJobs() {
        ctrl.runAsync(() -> ctrl.getDb().getJobs(null), list -> {
            jobsModel.setRowCount(0);
            for (Job j : list) {
                jobsModel.addRow(new Object[]{j.getId(), j.getTitle(), j.getCompanyName(), j.getCategory(), j.getApprovalStatus(), j.getStatus()});
            }
        }, null);
    }

    private void handleJobDecision(String decision) {
        int row = jobsTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a job row first.");
            return;
        }
        String id = String.valueOf(jobsModel.getValueAt(row, 0));
        String reason = "rejected".equals(decision)
            ? JOptionPane.showInputDialog(this, "Rejection reason:", "Does not meet salary/description guidelines.")
            : "";
        if ("rejected".equals(decision) && reason == null) return;

        ctrl.runAsync(() -> {
            ctrl.getAuthService().requireRole(ctrl.getCurrentUser(), "admin");
            return ctrl.getDb().updateJobApproval(id, decision, reason, ctrl.getCurrentUser());
        }, ok -> {
            JOptionPane.showMessageDialog(this, "Job " + decision + "!");
            loadJobs();
        }, null);
    }

    private void loadProviderApps() {
        ctrl.runAsync(() -> ctrl.getDb().getProviderApplications(null, null), list -> {
            providerAppsModel.setRowCount(0);
            for (ProviderApplication pa : list) {
                providerAppsModel.addRow(new Object[]{
                    pa.getId(), pa.getCompanyName(), pa.getApplicantName(), pa.getApplicantEmail(), pa.getIndustry(), pa.getStatus()
                });
            }
        }, null);
    }

    private void handleProviderDecision(String decision) {
        int row = providerAppsTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Select a provider application row first.");
            return;
        }
        String id = String.valueOf(providerAppsModel.getValueAt(row, 0));
        String notes = "approved".equals(decision)
            ? "Verified company credentials and approved Job Provider role."
            : JOptionPane.showInputDialog(this, "Rejection reason:", "Unable to verify business registration.");
        if ("rejected".equals(decision) && notes == null) return;

        ctrl.runAsync(() -> {
            ctrl.getAuthService().requireRole(ctrl.getCurrentUser(), "admin");
            return ctrl.getDb().reviewProviderApplication(id, decision, notes, ctrl.getCurrentUser());
        }, ok -> {
            JOptionPane.showMessageDialog(this, "Provider application " + decision + "!");
            loadProviderApps();
        }, null);
    }

    @SuppressWarnings("unchecked")
    private void loadStats() {
        ctrl.runAsync(() -> ctrl.getDb().getAdminStats(), stats -> {
            statsKpiGrid.removeAll();
            statsKpiGrid.add(statCard("Total Users", String.valueOf(stats.get("totalUsers"))));
            statsKpiGrid.add(statCard("Total Jobs", String.valueOf(stats.get("totalJobs"))));
            statsKpiGrid.add(statCard("Applications", String.valueOf(stats.get("totalApplications"))));
            statsKpiGrid.add(statCard("Pending Providers", String.valueOf(stats.get("pendingProviderApplications"))));
            statsKpiGrid.revalidate();
            statsKpiGrid.repaint();

            Map<String, Integer> cats = (Map<String, Integer>) stats.get("jobsByCategory");
            categoryChart.setData(cats);
        }, null);
    }

    private JPanel statCard(String label, String val) {
        JPanel p = new JPanel(new GridLayout(2, 1));
        p.setBackground(UiTheme.BG_SOFT_BLUE);
        p.setBorder(UiTheme.cardBorder(UiTheme.BORDER_BLUE, 12));
        JLabel l = new JLabel(label.toUpperCase());
        l.setFont(new Font("Segoe UI", Font.BOLD, 10));
        l.setForeground(UiTheme.DEEP_BLUE);
        JLabel v = new JLabel(val);
        v.setFont(new Font("Segoe UI", Font.BOLD, 24));
        v.setForeground(UiTheme.NAVY_BLUE);
        p.add(l);
        p.add(v);
        return p;
    }

    private void loadLogs() {
        ctrl.runAsync(() -> ctrl.getDb().getActivityLogs(60), logs -> {
            logsModel.setRowCount(0);
            for (ActivityLog l : logs) {
                logsModel.addRow(new Object[]{l.getTimestamp(), l.getUser(), l.getRole(), l.getAction(), l.getDetails()});
            }
        }, null);
    }

    private void loadSettings() {
        ctrl.runAsync(() -> ctrl.getDb().getSettings(), s -> {
            settingsContainer.removeAll();
            JPanel form = new JPanel(new GridLayout(0, 2, 12, 10));
            form.setBackground(UiTheme.BG_WHITE);
            JTextField nameF = UiTheme.styledField(s.getPortalName());
            JTextField emailF = UiTheme.styledField(s.getSupportEmail());
            JCheckBox regChk = new JCheckBox("Allow New User Registrations", s.isAllowNewRegistrations());
            JCheckBox autoChk = new JCheckBox("Auto-Approve Employer Jobs", s.isAutoApproveJobs());
            regChk.setBackground(UiTheme.BG_WHITE);
            autoChk.setBackground(UiTheme.BG_WHITE);

            form.add(new JLabel("Portal Name:")); form.add(nameF);
            form.add(new JLabel("Support Email:")); form.add(emailF);
            form.add(regChk); form.add(autoChk);

            JButton saveBtn = UiTheme.primaryButton("Save System Settings");
            saveBtn.addActionListener(e -> ctrl.runAsync(() -> {
                ctrl.getAuthService().requireRole(ctrl.getCurrentUser(), "admin");
                s.setPortalName(nameF.getText().trim());
                s.setSupportEmail(emailF.getText().trim());
                s.setAllowNewRegistrations(regChk.isSelected());
                s.setAutoApproveJobs(autoChk.isSelected());
                return ctrl.getDb().updateSettings(s, ctrl.getCurrentUser());
            }, ok -> JOptionPane.showMessageDialog(this, "System settings updated!"), null));

            settingsContainer.add(form, BorderLayout.NORTH);
            settingsContainer.add(saveBtn, BorderLayout.SOUTH);
            settingsContainer.revalidate();
            settingsContainer.repaint();
        }, null);
    }
}
