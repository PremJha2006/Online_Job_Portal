package com.jobportal.ui;

import com.jobportal.model.Application;
import com.jobportal.model.Job;
import com.jobportal.model.Message;
import com.jobportal.model.User;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.*;
import java.util.List;

/**
 * Specialized Job Provider UI (B2B Left Vertical Command Rail + Operational Split-Pane Console).
 * Intentionally structured differently from the Job Seeker Marketplace Hub.
 */
public class ProviderSectionPanel extends JPanel {
    private final AppController ctrl;
    private final Runnable onApplyToBeProvider;

    private final CardLayout outerLayout = new CardLayout();
    private final CardLayout workspaceLayout = new CardLayout();
    private final JPanel workspacePanel = new JPanel(workspaceLayout);

    private final JPanel railButtonsPanel = new JPanel();
    private final JLabel railCompanyLabel = new JLabel("Provider Console");
    private final JLabel railUserLabel = new JLabel("");

    private final JPanel overviewKpiGrid = new JPanel(new GridLayout(1, 4, 12, 12));
    private final SimpleBarChartPanel funnelChart = new SimpleBarChartPanel("Candidate Hiring Funnel");

    private final DefaultTableModel jobsTableModel = new DefaultTableModel(
        new Object[]{"ID", "Title", "Category", "Salary", "Approval", "State", "Views"}, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };
    private final JTable jobsTable = new JTable(jobsTableModel);

    private final DefaultListModel<Application> applicantListModel = new DefaultListModel<>();
    private final JList<Application> applicantList = new JList<>(applicantListModel);
    private final JPanel dossierPanel = new JPanel(new BorderLayout(8, 8));

    private final JPanel messengerPanel = new JPanel(new BorderLayout(10, 10));
    private final JPanel postJobContainer = new JPanel(new BorderLayout());

    private String currentTab = "OVERVIEW";
    private Job editingJob = null;

    public ProviderSectionPanel(AppController ctrl, Runnable onApplyToBeProvider) {
        this.ctrl = ctrl;
        this.onApplyToBeProvider = onApplyToBeProvider;
        setLayout(outerLayout);
        setBackground(UiTheme.BG_CANVAS);

        add(buildAccessGatePanel(), "GATE");
        add(buildCommandCenterPanel(), "CONSOLE");
        refresh();
    }

    private JPanel buildAccessGatePanel() {
        JPanel wrap = new JPanel(new GridBagLayout());
        wrap.setBackground(UiTheme.BG_CANVAS);
        JPanel card = UiTheme.createWhiteCard(30);
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setPreferredSize(new Dimension(520, 260));

        JLabel title = new JLabel("Job Provider Command Center");
        title.setFont(UiTheme.FONT_TITLE);
        title.setForeground(UiTheme.NAVY_BLUE);
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel desc = new JLabel("<html><center>This specialized B2B hiring workspace is restricted to verified Job Providers.<br>Sign in as an Employer or apply to become a Job Provider.</center></html>");
        desc.setFont(UiTheme.FONT_BODY);
        desc.setForeground(UiTheme.TEXT_MUTED);
        desc.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        btnRow.setOpaque(false);
        JButton signInBtn = UiTheme.softBlueButton("Sign In as Employer");
        signInBtn.addActionListener(e -> AuthDialogs.showLoginDialog(this, ctrl, this::refresh));
        JButton applyBtn = UiTheme.primaryButton("Apply to Become a Job Provider");
        applyBtn.addActionListener(e -> onApplyToBeProvider.run());
        btnRow.add(signInBtn);
        btnRow.add(applyBtn);

        card.add(Box.createVerticalGlue());
        card.add(title);
        card.add(Box.createVerticalStrut(10));
        card.add(desc);
        card.add(Box.createVerticalStrut(20));
        card.add(btnRow);
        card.add(Box.createVerticalGlue());

        wrap.add(card);
        return wrap;
    }

    private JPanel buildCommandCenterPanel() {
        JPanel root = new JPanel(new BorderLayout(0, 0));
        root.setBackground(UiTheme.BG_CANVAS);
        root.setBorder(new EmptyBorder(14, 18, 18, 18));

        JPanel frame = new JPanel(new BorderLayout());
        frame.setBackground(UiTheme.BG_WHITE);
        frame.setBorder(UiTheme.cardBorder(UiTheme.BORDER_BLUE, 0));

        // Left Vertical Command Rail (Solid Light Blue #f0f7ff)
        JPanel rail = new JPanel(new BorderLayout(0, 14));
        rail.setBackground(UiTheme.BG_SOFT_BLUE);
        rail.setPreferredSize(new Dimension(235, 560));
        rail.setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, UiTheme.BORDER_BLUE));

        JPanel railTop = new JPanel(new GridLayout(3, 1, 2, 2));
        railTop.setBackground(UiTheme.BG_LIGHT_BLUE);
        railTop.setBorder(new EmptyBorder(14, 14, 14, 14));
        JLabel kTag = new JLabel("PROVIDER CONSOLE");
        kTag.setFont(new Font("Segoe UI", Font.BOLD, 10));
        kTag.setForeground(UiTheme.DEEP_BLUE);
        railCompanyLabel.setFont(UiTheme.FONT_HEADING);
        railCompanyLabel.setForeground(UiTheme.NAVY_BLUE);
        railUserLabel.setFont(UiTheme.FONT_SMALL);
        railUserLabel.setForeground(UiTheme.TEXT_MUTED);
        railTop.add(kTag);
        railTop.add(railCompanyLabel);
        railTop.add(railUserLabel);

        railButtonsPanel.setBackground(UiTheme.BG_SOFT_BLUE);
        railButtonsPanel.setLayout(new BoxLayout(railButtonsPanel, BoxLayout.Y_AXIS));
        railButtonsPanel.setBorder(new EmptyBorder(12, 12, 12, 12));

        rail.add(railTop, BorderLayout.NORTH);
        rail.add(railButtonsPanel, BorderLayout.CENTER);

        // Right Workspace
        workspacePanel.setBackground(UiTheme.BG_WHITE);
        workspacePanel.setBorder(new EmptyBorder(18, 20, 18, 20));
        workspacePanel.add(buildOverviewView(), "OVERVIEW");
        workspacePanel.add(buildJobsTableView(), "JOBS");
        workspacePanel.add(buildApplicantWorkbenchView(), "APPLICANTS");
        workspacePanel.add(messengerPanel, "MESSENGER");
        workspacePanel.add(postJobContainer, "POST_JOB");

        frame.add(rail, BorderLayout.WEST);
        frame.add(workspacePanel, BorderLayout.CENTER);
        root.add(frame, BorderLayout.CENTER);
        return root;
    }

    private JPanel buildOverviewView() {
        JPanel p = new JPanel(new BorderLayout(0, 16));
        p.setBackground(UiTheme.BG_WHITE);

        JPanel head = new JPanel(new BorderLayout());
        head.setBackground(UiTheme.BG_WHITE);
        JLabel h = new JLabel("Hiring Command Overview");
        h.setFont(UiTheme.FONT_TITLE);
        JButton postBtn = UiTheme.primaryButton("+ Publish New Vacancy");
        postBtn.addActionListener(e -> { editingJob = null; switchTab("POST_JOB"); });
        head.add(h, BorderLayout.WEST);
        head.add(postBtn, BorderLayout.EAST);

        overviewKpiGrid.setBackground(UiTheme.BG_WHITE);

        p.add(head, BorderLayout.NORTH);
        JPanel center = new JPanel(new BorderLayout(0, 16));
        center.setBackground(UiTheme.BG_WHITE);
        center.add(overviewKpiGrid, BorderLayout.NORTH);
        center.add(funnelChart, BorderLayout.CENTER);
        p.add(center, BorderLayout.CENTER);
        return p;
    }

    private JPanel buildJobsTableView() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setBackground(UiTheme.BG_WHITE);

        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(UiTheme.BG_WHITE);
        JLabel h = new JLabel("Vacancy Operations Table");
        h.setFont(UiTheme.FONT_TITLE);
        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setBackground(UiTheme.BG_WHITE);

        JButton editBtn = UiTheme.softBlueButton("Edit Selected");
        editBtn.addActionListener(e -> handleEditSelectedJob());
        JButton toggleBtn = UiTheme.softBlueButton("Toggle Active/Closed");
        toggleBtn.addActionListener(e -> handleToggleSelectedJobState());
        JButton delBtn = UiTheme.dangerButton("Delete");
        delBtn.addActionListener(e -> handleDeleteSelectedJob());
        JButton newBtn = UiTheme.primaryButton("+ New Vacancy");
        newBtn.addActionListener(e -> { editingJob = null; switchTab("POST_JOB"); });

        btns.add(editBtn);
        btns.add(toggleBtn);
        btns.add(delBtn);
        btns.add(newBtn);
        top.add(h, BorderLayout.WEST);
        top.add(btns, BorderLayout.EAST);

        UiTheme.styleTable(jobsTable);
        p.add(top, BorderLayout.NORTH);
        p.add(new JScrollPane(jobsTable), BorderLayout.CENTER);
        return p;
    }

    private JPanel buildApplicantWorkbenchView() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setBackground(UiTheme.BG_WHITE);
        JLabel h = new JLabel("Candidate Review Workbench (Split Dossier View)");
        h.setFont(UiTheme.FONT_TITLE);
        p.add(h, BorderLayout.NORTH);

        applicantList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        applicantList.setBackground(UiTheme.BG_SOFT_BLUE);
        applicantList.setCellRenderer((list, app, idx, isSelected, cellHasFocus) -> {
            JPanel row = new JPanel(new GridLayout(2, 1));
            row.setBorder(new EmptyBorder(8, 10, 8, 10));
            row.setBackground(isSelected ? UiTheme.BG_LIGHT_BLUE : UiTheme.BG_WHITE);
            JLabel n = new JLabel(app.getApplicantName() + " [" + app.getStatus().replace('_', ' ').toUpperCase() + "]");
            n.setFont(UiTheme.FONT_BOLD);
            n.setForeground(UiTheme.NAVY_BLUE);
            JLabel jt = new JLabel(app.getJobTitle());
            jt.setFont(UiTheme.FONT_SMALL);
            jt.setForeground(UiTheme.TEXT_MUTED);
            row.add(n);
            row.add(jt);
            return row;
        });
        applicantList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                renderSelectedApplicantDossier(applicantList.getSelectedValue());
            }
        });

        dossierPanel.setBackground(UiTheme.BG_WHITE);
        dossierPanel.setBorder(UiTheme.cardBorder(UiTheme.BORDER_NEUTRAL, 14));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new JScrollPane(applicantList), dossierPanel);
        split.setDividerLocation(270);
        split.setBorder(null);
        p.add(split, BorderLayout.CENTER);
        return p;
    }

    public void refresh() {
        User u = ctrl.getCurrentUser();
        boolean allowed = u != null && ("employer".equalsIgnoreCase(u.getRole()) || "admin".equalsIgnoreCase(u.getRole()));
        if (!allowed) {
            outerLayout.show(this, "GATE");
            return;
        }
        outerLayout.show(this, "CONSOLE");
        railCompanyLabel.setText(u.getCompanyName() != null && !u.getCompanyName().isBlank() ? u.getCompanyName() : u.getName());
        railUserLabel.setText("Account: " + u.getName());
        rebuildRailButtons();
        loadActiveTab();
    }

    public void switchTab(String tab) {
        this.currentTab = tab;
        workspaceLayout.show(workspacePanel, tab);
        rebuildRailButtons();
        loadActiveTab();
    }

    private void rebuildRailButtons() {
        railButtonsPanel.removeAll();
        String[][] tabs = {
            {"Command Overview", "OVERVIEW"},
            {"Vacancy Operations", "JOBS"},
            {"Candidate Workbench", "APPLICANTS"},
            {"Candidate Messenger", "MESSENGER"},
            {"Post Vacancy Studio", "POST_JOB"}
        };
        for (String[] t : tabs) {
            JButton btn = t[1].equals(currentTab) ? UiTheme.primaryButton(t[0]) : UiTheme.whiteButton(t[0]);
            btn.setMaximumSize(new Dimension(210, 38));
            btn.setHorizontalAlignment(SwingConstants.LEFT);
            btn.setAlignmentX(Component.LEFT_ALIGNMENT);
            btn.addActionListener(e -> {
                if ("POST_JOB".equals(t[1])) editingJob = null;
                switchTab(t[1]);
            });
            railButtonsPanel.add(btn);
            railButtonsPanel.add(Box.createVerticalStrut(8));
        }
        railButtonsPanel.revalidate();
        railButtonsPanel.repaint();
    }

    private void loadActiveTab() {
        switch (currentTab) {
            case "OVERVIEW": loadOverviewStats(); break;
            case "JOBS": loadJobsTable(); break;
            case "APPLICANTS": loadApplicants(); break;
            case "MESSENGER": loadMessenger(); break;
            case "POST_JOB": renderPostJobForm(); break;
            default: loadOverviewStats();
        }
    }

    @SuppressWarnings("unchecked")
    private void loadOverviewStats() {
        User u = ctrl.getCurrentUser();
        if (u == null) return;
        ctrl.runAsync(() -> ctrl.getDb().getEmployerStats(u.getId()), stats -> {
            overviewKpiGrid.removeAll();
            overviewKpiGrid.add(makeKpiCard("Total Postings", String.valueOf(stats.get("totalJobs")), stats.get("activeJobs") + " Active"));
            overviewKpiGrid.add(makeKpiCard("Applications", String.valueOf(stats.get("totalApplications")), stats.get("shortlistedCount") + " Shortlisted"));
            overviewKpiGrid.add(makeKpiCard("Total Views", String.valueOf(stats.get("totalViews")), "Impressions"));
            overviewKpiGrid.add(makeKpiCard("Conversion", stats.get("conversionRate") + "%", "View to Apply"));
            overviewKpiGrid.revalidate();
            overviewKpiGrid.repaint();

            Map<String, Integer> funnel = (Map<String, Integer>) stats.get("statusFunnel");
            Map<String, Integer> chartData = new LinkedHashMap<>();
            if (funnel != null) {
                chartData.put("Submitted", funnel.getOrDefault("submitted", 0));
                chartData.put("Review", funnel.getOrDefault("under_review", 0));
                chartData.put("Shortlist", funnel.getOrDefault("shortlisted", 0));
                chartData.put("Interview", funnel.getOrDefault("interview_scheduled", 0));
                chartData.put("Offered", funnel.getOrDefault("offered", 0));
                chartData.put("Hired", funnel.getOrDefault("hired", 0));
                chartData.put("Rejected", funnel.getOrDefault("rejected", 0));
            }
            funnelChart.setData(chartData);
        }, null);
    }

    private JPanel makeKpiCard(String title, String bigValue, String sub) {
        JPanel p = new JPanel(new GridLayout(3, 1, 2, 2));
        p.setBackground(UiTheme.BG_SOFT_BLUE);
        p.setBorder(UiTheme.cardBorder(UiTheme.BORDER_BLUE, 12));
        JLabel t = new JLabel(title.toUpperCase());
        t.setFont(new Font("Segoe UI", Font.BOLD, 10));
        t.setForeground(UiTheme.DEEP_BLUE);
        JLabel v = new JLabel(bigValue);
        v.setFont(new Font("Segoe UI", Font.BOLD, 24));
        v.setForeground(UiTheme.NAVY_BLUE);
        JLabel s = new JLabel(sub);
        s.setFont(UiTheme.FONT_SMALL);
        s.setForeground(UiTheme.TEXT_MUTED);
        p.add(t);
        p.add(v);
        p.add(s);
        return p;
    }

    private void loadJobsTable() {
        User u = ctrl.getCurrentUser();
        if (u == null) return;
        Map<String, String> f = new HashMap<>();
        f.put("employerId", u.getId());
        ctrl.runAsync(() -> ctrl.getDb().getJobs(f), list -> {
            jobsTableModel.setRowCount(0);
            for (Job j : list) {
                jobsTableModel.addRow(new Object[]{
                    j.getId(), j.getTitle(), j.getCategory(),
                    "$" + (j.getSalaryMin() / 1000) + "k-$" + (j.getSalaryMax() / 1000) + "k",
                    j.getApprovalStatus(), j.getStatus(), j.getViewsCount()
                });
            }
        }, null);
    }

    private String getSelectedJobId() {
        int row = jobsTable.getSelectedRow();
        if (row < 0) {
            JOptionPane.showMessageDialog(this, "Please select a job row from the table first.");
            return null;
        }
        return String.valueOf(jobsTableModel.getValueAt(row, 0));
    }

    private void handleEditSelectedJob() {
        String id = getSelectedJobId();
        if (id == null) return;
        ctrl.runAsync(() -> ctrl.getDb().getJobById(id, false), job -> {
            ctrl.getAuthService().requireCanManageJob(ctrl.getCurrentUser(), job);
            editingJob = job;
            switchTab("POST_JOB");
        }, err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Error", JOptionPane.ERROR_MESSAGE));
    }

    private void handleToggleSelectedJobState() {
        String id = getSelectedJobId();
        if (id == null) return;
        ctrl.runAsync(() -> {
            Job job = ctrl.getDb().getJobById(id, false);
            ctrl.getAuthService().requireCanManageJob(ctrl.getCurrentUser(), job);
            Job upd = new Job();
            upd.setStatus("active".equalsIgnoreCase(job.getStatus()) ? "closed" : "active");
            return ctrl.getDb().updateJob(id, upd, ctrl.getCurrentUser());
        }, upd -> loadJobsTable(), err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Error", JOptionPane.ERROR_MESSAGE));
    }

    private void handleDeleteSelectedJob() {
        String id = getSelectedJobId();
        if (id == null) return;
        if (JOptionPane.showConfirmDialog(this, "Delete this job listing?", "Confirm", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        ctrl.runAsync(() -> {
            Job job = ctrl.getDb().getJobById(id, false);
            ctrl.getAuthService().requireCanManageJob(ctrl.getCurrentUser(), job);
            return ctrl.getDb().deleteJob(id, ctrl.getCurrentUser());
        }, ok -> loadJobsTable(), err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Error", JOptionPane.ERROR_MESSAGE));
    }

    private void loadApplicants() {
        User u = ctrl.getCurrentUser();
        if (u == null) return;
        Map<String, String> f = new HashMap<>();
        f.put("employerId", u.getId());
        ctrl.runAsync(() -> ctrl.getDb().getApplications(f), apps -> {
            applicantListModel.clear();
            for (Application a : apps) applicantListModel.addElement(a);
            if (!apps.isEmpty()) {
                applicantList.setSelectedIndex(0);
                renderSelectedApplicantDossier(apps.get(0));
            } else {
                dossierPanel.removeAll();
                dossierPanel.add(new JLabel("No applications received yet."), BorderLayout.CENTER);
                dossierPanel.revalidate();
                dossierPanel.repaint();
            }
        }, null);
    }

    private void renderSelectedApplicantDossier(Application app) {
        dossierPanel.removeAll();
        if (app == null) return;

        JPanel head = UiTheme.createLightBlueBanner(12);
        head.setLayout(new BorderLayout());
        JLabel name = new JLabel(app.getApplicantName() + " — " + app.getJobTitle());
        name.setFont(UiTheme.FONT_HEADING);
        name.setForeground(UiTheme.NAVY_BLUE);
        JButton openResBtn = UiTheme.primaryButton("Inspect Resume");
        openResBtn.addActionListener(e -> openAuthorizedResumePreview(app.getResumeUrl()));
        head.add(name, BorderLayout.WEST);
        head.add(openResBtn, BorderLayout.EAST);

        JPanel body = new JPanel(new BorderLayout(8, 10));
        body.setBackground(UiTheme.BG_WHITE);
        JTextArea cover = new JTextArea("Email: " + app.getApplicantEmail() + " | Exp: " + app.getExperienceYears() + " yrs\n\nCover Note:\n" + (app.getCoverLetter() != null ? app.getCoverLetter() : ""));
        cover.setEditable(false);
        cover.setLineWrap(true);
        cover.setWrapStyleWord(true);
        cover.setFont(UiTheme.FONT_BODY);

        JPanel controls = new JPanel(new GridLayout(0, 2, 8, 8));
        controls.setBackground(UiTheme.BG_WHITE);

        JComboBox<String> stageBox = new JComboBox<>(new String[]{
            "submitted", "under_review", "shortlisted", "interview_scheduled", "offered", "hired", "rejected"
        });
        stageBox.setSelectedItem(app.getStatus());

        JComboBox<Integer> ratingBox = new JComboBox<>(new Integer[]{0, 1, 2, 3, 4, 5});
        ratingBox.setSelectedItem(app.getRating());

        JTextField notesField = UiTheme.styledField(app.getEmployerNotes());

        controls.add(new JLabel("Hiring Stage:")); controls.add(stageBox);
        controls.add(new JLabel("Star Rating (0-5):")); controls.add(ratingBox);
        controls.add(new JLabel("Internal Notes:")); controls.add(notesField);

        JButton saveBtn = UiTheme.primaryButton("Save Stage & Evaluation");
        saveBtn.addActionListener(e -> ctrl.runAsync(() -> {
            ctrl.getAuthService().requireCanModifyApplicationStatus(ctrl.getCurrentUser(), app);
            String newStage = String.valueOf(stageBox.getSelectedItem());
            if (!newStage.equals(app.getStatus())) {
                ctrl.getDb().updateApplicationStatus(app.getId(), newStage, "", ctrl.getCurrentUser());
            }
            ctrl.getDb().updateApplicationNotes(app.getId(), notesField.getText(), (Integer) ratingBox.getSelectedItem());
            return true;
        }, ok -> {
            JOptionPane.showMessageDialog(this, "Candidate evaluation updated!");
            loadApplicants();
        }, err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Authorization Error", JOptionPane.ERROR_MESSAGE)));

        body.add(new JScrollPane(cover), BorderLayout.CENTER);
        body.add(controls, BorderLayout.SOUTH);

        dossierPanel.add(head, BorderLayout.NORTH);
        dossierPanel.add(body, BorderLayout.CENTER);
        dossierPanel.add(saveBtn, BorderLayout.SOUTH);
        dossierPanel.revalidate();
        dossierPanel.repaint();
    }

    private void openAuthorizedResumePreview(String resumeUrl) {
        if (resumeUrl == null || !resumeUrl.startsWith("/uploads/")) {
            JOptionPane.showMessageDialog(this, "No resume file attached.");
            return;
        }
        ctrl.runAsync(() -> {
            User actor = ctrl.getCurrentUser();
            ctrl.getAuthService().requireCanAccessResume(actor, resumeUrl, ctrl.getDb().getAllUsers(), ctrl.getDb().getApplications(null));
            String fileName = resumeUrl.substring("/uploads/".length());
            return ctrl.getResumeService().readResumeBytes(fileName);
        }, bytes -> {
            if (bytes == null) {
                JOptionPane.showMessageDialog(this, "Resume file missing on disk.", "File Missing", JOptionPane.WARNING_MESSAGE);
                return;
            }
            JTextArea preview = new JTextArea(new String(bytes), 16, 48);
            preview.setEditable(false);
            preview.setLineWrap(true);
            JOptionPane.showMessageDialog(this, new JScrollPane(preview), "Authorized Resume Preview (" + bytes.length + " bytes)", JOptionPane.PLAIN_MESSAGE);
        }, err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Access Denied", JOptionPane.ERROR_MESSAGE));
    }

    private void loadMessenger() {
        User u = ctrl.getCurrentUser();
        if (u == null) return;
        Map<String, String> f = new HashMap<>();
        f.put("employerId", u.getId());

        ctrl.runAsync(() -> {
            List<Application> apps = ctrl.getDb().getApplications(f);
            List<Message> msgs = ctrl.getDb().getMessages(u.getId(), null);
            return new Object[]{apps, msgs};
        }, res -> {
            @SuppressWarnings("unchecked") List<Application> apps = (List<Application>) res[0];
            @SuppressWarnings("unchecked") List<Message> msgs = (List<Message>) res[1];
            messengerPanel.removeAll();

            if (apps.isEmpty()) {
                messengerPanel.add(new JLabel("No applicants to message yet."), BorderLayout.CENTER);
                messengerPanel.revalidate();
                messengerPanel.repaint();
                return;
            }

            Application targetApp = apps.get(0);
            JComboBox<String> candSelect = new JComboBox<>();
            for (Application a : apps) candSelect.addItem(a.getApplicantName() + " (" + a.getJobTitle() + ")");

            JTextArea chatLog = new JTextArea();
            chatLog.setEditable(false);
            chatLog.setFont(UiTheme.FONT_BODY);

            Runnable refreshThread = () -> {
                int idx = Math.max(0, candSelect.getSelectedIndex());
                Application sel = apps.get(idx);
                StringBuilder sb = new StringBuilder();
                for (Message m : msgs) {
                    if ((u.getId().equals(m.getSenderId()) && sel.getSeekerId().equals(m.getRecipientId())) ||
                        (u.getId().equals(m.getRecipientId()) && sel.getSeekerId().equals(m.getSenderId()))) {
                        sb.append("[").append(m.getSenderName()).append("]: ").append(m.getMessage()).append("\n\n");
                    }
                }
                chatLog.setText(sb.length() > 0 ? sb.toString() : "No messages yet with " + sel.getApplicantName());
            };
            candSelect.addActionListener(e -> refreshThread.run());
            refreshThread.run();

            JTextField msgInput = UiTheme.styledField("");
            JButton sendBtn = UiTheme.primaryButton("Send Message");
            sendBtn.addActionListener(e -> {
                String txt = msgInput.getText().trim();
                if (txt.isEmpty()) return;
                Application sel = apps.get(Math.max(0, candSelect.getSelectedIndex()));
                ctrl.runAsync(() -> {
                    Message m = new Message();
                    m.setRecipientId(sel.getSeekerId());
                    m.setRecipientName(sel.getApplicantName());
                    m.setJobId(sel.getJobId());
                    m.setJobTitle(sel.getJobTitle());
                    m.setMessage(txt);
                    return ctrl.getDb().sendMessage(m, ctrl.getCurrentUser());
                }, sent -> loadMessenger(), null);
            });

            JPanel bottom = new JPanel(new BorderLayout(8, 0));
            bottom.setBackground(UiTheme.BG_WHITE);
            bottom.add(msgInput, BorderLayout.CENTER);
            bottom.add(sendBtn, BorderLayout.EAST);

            messengerPanel.add(candSelect, BorderLayout.NORTH);
            messengerPanel.add(new JScrollPane(chatLog), BorderLayout.CENTER);
            messengerPanel.add(bottom, BorderLayout.SOUTH);
            messengerPanel.revalidate();
            messengerPanel.repaint();
        }, null);
    }

    private void renderPostJobForm() {
        postJobContainer.removeAll();
        Job j = editingJob != null ? editingJob : new Job();

        JPanel form = new JPanel(new BorderLayout(0, 12));
        form.setBackground(UiTheme.BG_WHITE);
        JLabel h = new JLabel(editingJob != null ? "Edit Vacancy: " + editingJob.getTitle() : "Post Vacancy Studio");
        h.setFont(UiTheme.FONT_TITLE);

        JPanel grid = new JPanel(new GridLayout(0, 2, 10, 8));
        grid.setBackground(UiTheme.BG_WHITE);
        JTextField titleF = UiTheme.styledField(j.getTitle());
        JComboBox<String> catBox = new JComboBox<>(new String[]{
            "Software Engineering", "UI/UX & Product Design", "Data Science & AI", "DevOps & Cloud", "Product Management", "Marketing & Sales"
        });
        if (j.getCategory() != null) catBox.setSelectedItem(j.getCategory());
        JComboBox<String> wpBox = new JComboBox<>(new String[]{"Remote", "Hybrid", "Onsite"});
        if (j.getWorkplaceType() != null) wpBox.setSelectedItem(j.getWorkplaceType());
        JComboBox<String> typeBox = new JComboBox<>(new String[]{"Full-time", "Part-time", "Contract", "Internship"});
        if (j.getJobType() != null) typeBox.setSelectedItem(j.getJobType());
        JTextField locF = UiTheme.styledField(j.getLocation() != null ? j.getLocation() : "Remote");
        JTextField minSalF = UiTheme.styledField(String.valueOf(j.getSalaryMin() > 0 ? j.getSalaryMin() : 110000));
        JTextField maxSalF = UiTheme.styledField(String.valueOf(j.getSalaryMax() > 0 ? j.getSalaryMax() : 150000));
        JTextField skillsF = UiTheme.styledField(String.join(", ", j.getSkills()));

        grid.add(new JLabel("Job Title *")); grid.add(titleF);
        grid.add(new JLabel("Category")); grid.add(catBox);
        grid.add(new JLabel("Workplace Policy")); grid.add(wpBox);
        grid.add(new JLabel("Employment Type")); grid.add(typeBox);
        grid.add(new JLabel("Location")); grid.add(locF);
        grid.add(new JLabel("Min Salary (USD)")); grid.add(minSalF);
        grid.add(new JLabel("Max Salary (USD)")); grid.add(maxSalF);
        grid.add(new JLabel("Skills (comma separated)")); grid.add(skillsF);

        JTextArea descArea = new JTextArea(j.getDescription() != null ? j.getDescription() : "", 5, 40);
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        descArea.setBorder(titleF.getBorder());

        JButton submitBtn = UiTheme.primaryButton(editingJob != null ? "Save Vacancy Changes" : "Publish Vacancy");
        submitBtn.addActionListener(e -> {
            String title = titleF.getText().trim();
            String desc = descArea.getText().trim();
            if (title.isEmpty() || desc.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Title and description are required.");
                return;
            }
            ctrl.runAsync(() -> {
                Job payload = new Job();
                payload.setTitle(title);
                payload.setCategory(String.valueOf(catBox.getSelectedItem()));
                payload.setWorkplaceType(String.valueOf(wpBox.getSelectedItem()));
                payload.setJobType(String.valueOf(typeBox.getSelectedItem()));
                payload.setLocation(locF.getText().trim());
                payload.setSalaryMin(Integer.parseInt(minSalF.getText().trim()));
                payload.setSalaryMax(Integer.parseInt(maxSalF.getText().trim()));
                payload.setDescription(desc);
                List<String> sk = new ArrayList<>();
                for (String s : skillsF.getText().split(",")) {
                    if (!s.isBlank()) sk.add(s.trim());
                }
                payload.setSkills(sk);

                if (editingJob != null) {
                    ctrl.getAuthService().requireCanManageJob(ctrl.getCurrentUser(), editingJob);
                    return ctrl.getDb().updateJob(editingJob.getId(), payload, ctrl.getCurrentUser());
                } else {
                    ctrl.getAuthService().requireRole(ctrl.getCurrentUser(), "admin", "employer");
                    return ctrl.getDb().createJob(payload, ctrl.getCurrentUser());
                }
            }, saved -> {
                JOptionPane.showMessageDialog(this, editingJob != null ? "Job updated!" : "Job posted and submitted for Admin approval!");
                editingJob = null;
                switchTab("JOBS");
            }, err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Error", JOptionPane.ERROR_MESSAGE));
        });

        JPanel mid = new JPanel(new BorderLayout(0, 8));
        mid.setBackground(UiTheme.BG_WHITE);
        mid.add(grid, BorderLayout.NORTH);
        mid.add(new JScrollPane(descArea), BorderLayout.CENTER);

        form.add(h, BorderLayout.NORTH);
        form.add(mid, BorderLayout.CENTER);
        form.add(submitBtn, BorderLayout.SOUTH);

        postJobContainer.add(form, BorderLayout.CENTER);
        postJobContainer.revalidate();
        postJobContainer.repaint();
    }
}
