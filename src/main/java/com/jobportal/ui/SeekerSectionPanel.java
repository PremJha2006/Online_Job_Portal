package com.jobportal.ui;

import com.jobportal.model.*;
import com.jobportal.service.ResumeService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.List;

/**
 * Specialized Job Seeker UI (Consumer Marketplace Layout:
 * Top Search & Sub-Tab Strip + Left Smart Filter Panel + Job Card Feed + 5-Stage Application Stepper).
 */
public class SeekerSectionPanel extends JPanel {
    private final AppController ctrl;
    private final CardLayout tabLayout = new CardLayout();
    private final JPanel tabBody = new JPanel(tabLayout);

    private final JTextField searchField = UiTheme.styledField("");
    private final JTextField locationField = UiTheme.styledField("");
    private final JComboBox<String> categoryBox = new JComboBox<>(new String[]{
        "All", "Software Engineering", "UI/UX & Product Design", "Data Science & AI",
        "DevOps & Cloud", "Product Management", "Marketing & Sales"
    });
    private final JComboBox<String> workplaceBox = new JComboBox<>(new String[]{"All", "Remote", "Hybrid", "Onsite"});
    private final JSlider salarySlider = new JSlider(0, 180000, 0);
    private final JLabel salaryLabel = new JLabel("Min Salary: Any");

    private final JPanel jobsGridPanel = new JPanel();
    private final JPanel appsListPanel = new JPanel();
    private final JPanel savedListPanel = new JPanel();
    private final JPanel inboxPanel = new JPanel(new BorderLayout(10, 10));
    private final JPanel profileContainer = new JPanel(new BorderLayout());
    private final JPanel subTabBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));

    private String currentTab = "EXPLORE";

    public SeekerSectionPanel(AppController ctrl) {
        this.ctrl = ctrl;
        setLayout(new BorderLayout(0, 14));
        setBackground(UiTheme.BG_CANVAS);
        setBorder(new EmptyBorder(16, 20, 20, 20));

        // Top Sky-Blue Marketplace Header
        JPanel header = UiTheme.createLightBlueBanner(18);
        header.setLayout(new BorderLayout(12, 12));

        JPanel titleRow = new JPanel(new BorderLayout());
        titleRow.setOpaque(false);
        JLabel title = new JLabel("Job Seeker Career Hub — Explore Verified Opportunities");
        title.setFont(UiTheme.FONT_TITLE);
        title.setForeground(UiTheme.NAVY_BLUE);
        JLabel sub = new JLabel("Browse open positions, upload resumes safely, bookmark jobs, and track interview progress.");
        sub.setFont(UiTheme.FONT_BODY);
        sub.setForeground(UiTheme.DEEP_BLUE);
        JPanel textCol = new JPanel(new GridLayout(2, 1, 2, 2));
        textCol.setOpaque(false);
        textCol.add(title);
        textCol.add(sub);
        titleRow.add(textCol, BorderLayout.WEST);

        subTabBar.setOpaque(false);
        header.add(titleRow, BorderLayout.NORTH);
        header.add(subTabBar, BorderLayout.SOUTH);

        add(header, BorderLayout.NORTH);

        tabBody.setBackground(UiTheme.BG_CANVAS);
        tabBody.add(buildExploreTab(), "EXPLORE");
        tabBody.add(wrapScroll(appsListPanel), "APPLICATIONS");
        tabBody.add(wrapScroll(savedListPanel), "SAVED");
        tabBody.add(inboxPanel, "INBOX");
        tabBody.add(wrapScroll(profileContainer), "PROFILE");
        add(tabBody, BorderLayout.CENTER);

        refresh();
    }

    private JScrollPane wrapScroll(JPanel inner) {
        inner.setBackground(UiTheme.BG_CANVAS);
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        JScrollPane sp = new JScrollPane(inner);
        sp.setBorder(null);
        sp.getViewport().setBackground(UiTheme.BG_CANVAS);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }

    private JPanel buildExploreTab() {
        JPanel root = new JPanel(new BorderLayout(16, 0));
        root.setBackground(UiTheme.BG_CANVAS);

        // Left Filter Panel (Solid White)
        JPanel filterCard = UiTheme.createWhiteCard(16);
        filterCard.setPreferredSize(new Dimension(250, 420));
        filterCard.setLayout(new BoxLayout(filterCard, BoxLayout.Y_AXIS));

        JLabel fTitle = new JLabel("SMART FILTERS");
        fTitle.setFont(UiTheme.FONT_BOLD);
        fTitle.setForeground(UiTheme.DEEP_BLUE);
        fTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        filterCard.add(fTitle);
        filterCard.add(Box.createVerticalStrut(12));

        addFilterControl(filterCard, "Keyword / Skill", searchField);
        addFilterControl(filterCard, "Location", locationField);
        addFilterControl(filterCard, "Category", categoryBox);
        addFilterControl(filterCard, "Workplace Policy", workplaceBox);

        salaryLabel.setFont(UiTheme.FONT_BOLD);
        salaryLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        salarySlider.setBackground(UiTheme.BG_WHITE);
        salarySlider.setMajorTickSpacing(60000);
        salarySlider.setAlignmentX(Component.LEFT_ALIGNMENT);
        salarySlider.addChangeListener(e -> {
            int val = salarySlider.getValue();
            salaryLabel.setText(val == 0 ? "Min Salary: Any" : "Min Salary: $" + (val / 1000) + "k+");
        });
        filterCard.add(salaryLabel);
        filterCard.add(salarySlider);
        filterCard.add(Box.createVerticalStrut(14));

        JButton applyBtn = UiTheme.primaryButton("Apply Filters");
        applyBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        applyBtn.addActionListener(e -> loadExploreJobs());
        JButton resetBtn = UiTheme.softBlueButton("Reset");
        resetBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        resetBtn.addActionListener(e -> {
            searchField.setText("");
            locationField.setText("");
            categoryBox.setSelectedIndex(0);
            workplaceBox.setSelectedIndex(0);
            salarySlider.setValue(0);
            loadExploreJobs();
        });

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        btnRow.setOpaque(false);
        btnRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnRow.add(applyBtn);
        btnRow.add(resetBtn);
        filterCard.add(btnRow);

        JPanel leftWrap = new JPanel(new BorderLayout());
        leftWrap.setBackground(UiTheme.BG_CANVAS);
        leftWrap.add(filterCard, BorderLayout.NORTH);
        root.add(leftWrap, BorderLayout.WEST);

        // Right Job Cards Feed
        jobsGridPanel.setBackground(UiTheme.BG_CANVAS);
        jobsGridPanel.setLayout(new GridLayout(0, 2, 14, 14));
        JPanel feedWrap = new JPanel(new BorderLayout());
        feedWrap.setBackground(UiTheme.BG_CANVAS);
        feedWrap.add(jobsGridPanel, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(feedWrap);
        sp.setBorder(null);
        sp.getViewport().setBackground(UiTheme.BG_CANVAS);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        root.add(sp, BorderLayout.CENTER);

        return root;
    }

    private void addFilterControl(JPanel container, String label, JComponent comp) {
        JLabel lbl = new JLabel(label);
        lbl.setFont(UiTheme.FONT_BOLD);
        lbl.setForeground(UiTheme.TEXT_DARK);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        comp.setMaximumSize(new Dimension(220, 32));
        comp.setAlignmentX(Component.LEFT_ALIGNMENT);
        container.add(lbl);
        container.add(Box.createVerticalStrut(4));
        container.add(comp);
        container.add(Box.createVerticalStrut(10));
    }

    public void refresh() {
        rebuildSubTabBar();
        if ("EXPLORE".equals(currentTab)) loadExploreJobs();
        else if ("APPLICATIONS".equals(currentTab)) loadApplications();
        else if ("SAVED".equals(currentTab)) loadSavedJobs();
        else if ("INBOX".equals(currentTab)) loadInbox();
        else if ("PROFILE".equals(currentTab)) loadProfile();
    }

    public void openTab(String tabName) {
        this.currentTab = tabName;
        tabLayout.show(tabBody, tabName);
        refresh();
    }

    private void rebuildSubTabBar() {
        subTabBar.removeAll();
        User u = ctrl.getCurrentUser();
        boolean isSeeker = u != null && "seeker".equalsIgnoreCase(u.getRole());

        subTabBar.add(makeTabBtn("Explore Jobs", "EXPLORE"));
        if (isSeeker) {
            subTabBar.add(makeTabBtn("Application Tracker", "APPLICATIONS"));
            subTabBar.add(makeTabBtn("Saved Jobs", "SAVED"));
            subTabBar.add(makeTabBtn("Recruiter Inbox", "INBOX"));
            subTabBar.add(makeTabBtn("Profile & Resume Vault", "PROFILE"));
        } else {
            JButton signInHint = UiTheme.whiteButton("Sign In as Job Seeker to Apply & Track");
            signInHint.addActionListener(e -> AuthDialogs.showLoginDialog(this, ctrl, this::refresh));
            subTabBar.add(signInHint);
        }
        subTabBar.revalidate();
        subTabBar.repaint();
    }

    private JButton makeTabBtn(String text, String tabId) {
        JButton b = tabId.equals(currentTab) ? UiTheme.primaryButton(text) : UiTheme.whiteButton(text);
        b.addActionListener(e -> openTab(tabId));
        return b;
    }

    private void loadExploreJobs() {
        Map<String, String> filters = new HashMap<>();
        filters.put("approvalStatus", "approved");
        filters.put("status", "active");
        filters.put("search", searchField.getText().trim());
        filters.put("category", String.valueOf(categoryBox.getSelectedItem()));
        filters.put("workplaceType", String.valueOf(workplaceBox.getSelectedItem()));
        String locFilter = locationField.getText().trim().toLowerCase();
        int minSal = salarySlider.getValue();

        ctrl.runAsync(() -> {
            List<Job> jobs = ctrl.getDb().getJobs(filters);
            jobs.removeIf(j -> !locFilter.isEmpty() && (j.getLocation() == null || !j.getLocation().toLowerCase().contains(locFilter)));
            jobs.removeIf(j -> minSal > 0 && Math.max(j.getSalaryMin(), j.getSalaryMax()) < minSal);
            return jobs;
        }, jobs -> {
            jobsGridPanel.removeAll();
            if (jobs.isEmpty()) {
                JPanel empty = UiTheme.createWhiteCard(24);
                empty.add(new JLabel("No matching verified job vacancies found."));
                jobsGridPanel.add(empty);
            } else {
                for (Job j : jobs) {
                    jobsGridPanel.add(buildJobCard(j));
                }
            }
            jobsGridPanel.revalidate();
            jobsGridPanel.repaint();
        }, err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Error", JOptionPane.ERROR_MESSAGE));
    }

    private JPanel buildJobCard(Job j) {
        JPanel card = UiTheme.createWhiteCard(16);
        card.setLayout(new BorderLayout(8, 10));

        JPanel top = new JPanel(new BorderLayout(4, 2));
        top.setOpaque(false);
        JLabel comp = new JLabel(j.getCompanyName() + "  •  " + j.getWorkplaceType());
        comp.setFont(UiTheme.FONT_SMALL);
        comp.setForeground(UiTheme.DEEP_BLUE);
        JLabel title = new JLabel("<html><b>" + j.getTitle() + "</b></html>");
        title.setFont(UiTheme.FONT_HEADING);
        title.setForeground(UiTheme.TEXT_DARK);
        top.add(comp, BorderLayout.NORTH);
        top.add(title, BorderLayout.CENTER);
        top.add(UiTheme.statusBadge(j.getJobType(), UiTheme.BG_LIGHT_BLUE, UiTheme.DEEP_BLUE), BorderLayout.EAST);

        String descText = j.getDescription() != null && j.getDescription().length() > 130
            ? j.getDescription().substring(0, 127) + "..."
            : (j.getDescription() != null ? j.getDescription() : "");
        JLabel desc = new JLabel("<html><body style='width:260px'>" + descText + "</body></html>");
        desc.setFont(UiTheme.FONT_SMALL);
        desc.setForeground(UiTheme.TEXT_MUTED);

        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.setOpaque(false);
        JLabel sal = new JLabel("$" + (j.getSalaryMin() / 1000) + "k - $" + (j.getSalaryMax() / 1000) + "k / yr  •  " + j.getLocation());
        sal.setFont(UiTheme.FONT_BOLD);
        sal.setForeground(UiTheme.NAVY_BLUE);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        JButton saveBtn = UiTheme.softBlueButton("Save");
        saveBtn.addActionListener(e -> handleSaveJob(j.getId()));
        JButton viewBtn = UiTheme.primaryButton("View & Apply");
        viewBtn.addActionListener(e -> openJobDetailsDialog(j.getId()));
        actions.add(saveBtn);
        actions.add(viewBtn);

        bottom.add(sal, BorderLayout.WEST);
        bottom.add(actions, BorderLayout.EAST);

        card.add(top, BorderLayout.NORTH);
        card.add(desc, BorderLayout.CENTER);
        card.add(bottom, BorderLayout.SOUTH);
        return card;
    }

    private void handleSaveJob(String jobId) {
        User u = ctrl.getCurrentUser();
        if (u == null || !"seeker".equalsIgnoreCase(u.getRole())) {
            JOptionPane.showMessageDialog(this, "Sign in as a Job Seeker to save jobs.");
            return;
        }
        ctrl.runAsync(() -> ctrl.getDb().toggleSaveJob(u.getId(), jobId),
            saved -> {
                JOptionPane.showMessageDialog(this, saved ? "Job bookmarked!" : "Removed from saved jobs.");
                if ("SAVED".equals(currentTab)) loadSavedJobs();
            }, null);
    }

    private void openJobDetailsDialog(String jobId) {
        ctrl.runAsync(() -> ctrl.getDb().getJobById(jobId, true), job -> {
            if (job == null) return;
            JPanel panel = new JPanel(new BorderLayout(10, 10));
            panel.setBackground(UiTheme.BG_WHITE);
            panel.setPreferredSize(new Dimension(560, 440));

            JPanel banner = UiTheme.createLightBlueBanner(12);
            banner.setLayout(new GridLayout(3, 1, 2, 2));
            JLabel t = new JLabel(job.getTitle());
            t.setFont(UiTheme.FONT_HEADING);
            t.setForeground(UiTheme.NAVY_BLUE);
            JLabel meta = new JLabel(job.getCompanyName() + " | " + job.getLocation() + " | " + job.getWorkplaceType() + " | " + job.getJobType());
            meta.setFont(UiTheme.FONT_BOLD);
            JLabel sal = new JLabel("Compensation: $" + job.getSalaryMin() + " - $" + job.getSalaryMax() + " USD/yr  |  Views: " + job.getViewsCount());
            sal.setFont(UiTheme.FONT_SMALL);
            banner.add(t);
            banner.add(meta);
            banner.add(sal);

            JTextArea details = new JTextArea();
            details.setEditable(false);
            details.setLineWrap(true);
            details.setWrapStyleWord(true);
            details.setFont(UiTheme.FONT_BODY);
            StringBuilder sb = new StringBuilder();
            sb.append(job.getDescription()).append("\n\nRequirements:\n");
            for (String r : job.getRequirements()) sb.append(" • ").append(r).append("\n");
            sb.append("\nBenefits:\n");
            for (String b : job.getBenefits()) sb.append(" • ").append(b).append("\n");
            sb.append("\nSkills: ").append(String.join(", ", job.getSkills()));
            details.setText(sb.toString());

            JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            footer.setBackground(UiTheme.BG_WHITE);
            JButton applyBtn = UiTheme.primaryButton("Apply for Position");
            applyBtn.addActionListener(e -> openApplyDialog(job));
            footer.add(applyBtn);

            panel.add(banner, BorderLayout.NORTH);
            panel.add(new JScrollPane(details), BorderLayout.CENTER);
            panel.add(footer, BorderLayout.SOUTH);

            JOptionPane.showMessageDialog(this, panel, "Vacancy Details", JOptionPane.PLAIN_MESSAGE);
        }, null);
    }

    private void openApplyDialog(Job job) {
        User u = ctrl.getCurrentUser();
        if (u == null || !"seeker".equalsIgnoreCase(u.getRole())) {
            JOptionPane.showMessageDialog(this, "Please sign in as a Job Seeker to apply.");
            return;
        }

        JPanel form = new JPanel(new BorderLayout(8, 8));
        form.setBackground(UiTheme.BG_WHITE);
        form.setPreferredSize(new Dimension(460, 320));

        JPanel fields = new JPanel(new GridLayout(0, 1, 6, 6));
        fields.setBackground(UiTheme.BG_WHITE);
        JTextField nameF = UiTheme.styledField(u.getName());
        JTextField emailF = UiTheme.styledField(u.getEmail());
        JLabel resumeLbl = new JLabel("Active Resume: " + (u.getResumeFileName() != null ? u.getResumeFileName() : "None"));
        resumeLbl.setFont(UiTheme.FONT_BOLD);
        resumeLbl.setForeground(UiTheme.DEEP_BLUE);

        JButton uploadBtn = UiTheme.softBlueButton("Choose & Upload Resume (PDF/DOCX)");
        uploadBtn.addActionListener(ev -> chooseAndUploadResume(u, resumeLbl));

        JTextArea coverArea = new JTextArea(4, 30);
        coverArea.setLineWrap(true);
        coverArea.setWrapStyleWord(true);
        coverArea.setBorder(nameF.getBorder());

        fields.add(new JLabel("Full Name *"));
        fields.add(nameF);
        fields.add(new JLabel("Email *"));
        fields.add(emailF);
        fields.add(resumeLbl);
        fields.add(uploadBtn);
        fields.add(new JLabel("Cover Note *"));
        form.add(fields, BorderLayout.NORTH);
        form.add(new JScrollPane(coverArea), BorderLayout.CENTER);

        int res = JOptionPane.showConfirmDialog(this, form, "Apply: " + job.getTitle(),
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        ctrl.runAsync(() -> {
            Application app = new Application();
            app.setJobId(job.getId());
            app.setApplicantName(nameF.getText().trim());
            app.setApplicantEmail(emailF.getText().trim());
            app.setCoverLetter(coverArea.getText().trim());
            return ctrl.getDb().createApplication(app, ctrl.getCurrentUser());
        }, created -> {
            JOptionPane.showMessageDialog(this, "Application submitted! Tracking ID: " + created.getId());
            openTab("APPLICATIONS");
        }, err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Application Failed", JOptionPane.ERROR_MESSAGE));
    }

    private void chooseAndUploadResume(User u, JLabel statusLabel) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select Resume (PDF, DOCX, or DOC)");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            ctrl.runAsync(() -> {
                byte[] bytes = Files.readAllBytes(file.toPath());
                ResumeService.ResumeUploadResult res = ctrl.getResumeService().storeResume(
                    u.getId(), file.getName(), bytes, ctrl.getDb().getSettings());
                User upd = new User();
                upd.setResumeFileName(res.getOriginalFileName());
                upd.setResumeUrl(res.getFileUrl());
                ctrl.getDb().updateUser(u.getId(), upd);
                ctrl.refreshCurrentUser();
                return res;
            }, res -> {
                statusLabel.setText("Active Resume: " + res.getOriginalFileName());
                JOptionPane.showMessageDialog(this, "Resume validated and saved safely!");
            }, err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Resume Validation Error", JOptionPane.ERROR_MESSAGE));
        }
    }

    private void loadApplications() {
        User u = ctrl.getCurrentUser();
        if (u == null) return;
        Map<String, String> f = new HashMap<>();
        f.put("seekerId", u.getId());

        ctrl.runAsync(() -> ctrl.getDb().getApplications(f), apps -> {
            appsListPanel.removeAll();
            if (apps.isEmpty()) {
                JPanel empty = UiTheme.createWhiteCard(24);
                empty.add(new JLabel("You have not submitted any job applications yet."));
                appsListPanel.add(empty);
            } else {
                List<String> stages = Arrays.asList("submitted", "under_review", "shortlisted", "interview_scheduled", "offered");
                String[] stageTitles = {"1. Applied", "2. Review", "3. Shortlisted", "4. Interview", "5. Decision"};

                for (Application a : apps) {
                    JPanel card = UiTheme.createWhiteCard(16);
                    card.setLayout(new BorderLayout(8, 10));
                    card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 175));

                    JPanel head = new JPanel(new BorderLayout());
                    head.setOpaque(false);
                    JLabel t = new JLabel(a.getJobTitle() + "  —  " + a.getCompanyName());
                    t.setFont(UiTheme.FONT_HEADING);
                    head.add(t, BorderLayout.WEST);
                    head.add(UiTheme.statusBadge(a.getStatus().replace('_', ' '), UiTheme.BG_LIGHT_BLUE, UiTheme.DEEP_BLUE), BorderLayout.EAST);

                    // 5-Stage Visual Stepper
                    JPanel stepper = new JPanel(new GridLayout(1, 5, 8, 0));
                    stepper.setBackground(UiTheme.BG_SOFT_BLUE);
                    stepper.setBorder(UiTheme.cardBorder(UiTheme.BORDER_BLUE, 8));
                    int idx = Math.max(0, stages.indexOf(a.getStatus()));
                    boolean rejected = "rejected".equalsIgnoreCase(a.getStatus());
                    if ("hired".equalsIgnoreCase(a.getStatus()) || rejected) idx = 4;

                    for (int i = 0; i < 5; i++) {
                        JLabel step = new JLabel(rejected && i == 4 ? "5. Not Selected" : stageTitles[i], SwingConstants.CENTER);
                        step.setOpaque(true);
                        step.setFont(UiTheme.FONT_BOLD);
                        step.setBorder(new EmptyBorder(6, 4, 6, 4));
                        if (rejected && i == 4) {
                            step.setBackground(UiTheme.DANGER_BG);
                            step.setForeground(UiTheme.DANGER_FG);
                        } else if (i <= idx) {
                            step.setBackground(UiTheme.PRIMARY_BLUE);
                            step.setForeground(Color.WHITE);
                        } else {
                            step.setBackground(UiTheme.BG_WHITE);
                            step.setForeground(UiTheme.TEXT_MUTED);
                        }
                        stepper.add(step);
                    }

                    JLabel meta = new JLabel("Resume: " + a.getResumeFileName() + "  |  Applied: " + a.getAppliedAt());
                    meta.setFont(UiTheme.FONT_SMALL);
                    meta.setForeground(UiTheme.TEXT_MUTED);

                    card.add(head, BorderLayout.NORTH);
                    card.add(stepper, BorderLayout.CENTER);
                    card.add(meta, BorderLayout.SOUTH);
                    appsListPanel.add(card);
                    appsListPanel.add(Box.createVerticalStrut(10));
                }
            }
            appsListPanel.revalidate();
            appsListPanel.repaint();
        }, null);
    }

    private void loadSavedJobs() {
        User u = ctrl.getCurrentUser();
        if (u == null) return;
        ctrl.runAsync(() -> ctrl.getDb().getSavedJobs(u.getId()), jobs -> {
            savedListPanel.removeAll();
            if (jobs.isEmpty()) {
                JPanel empty = UiTheme.createWhiteCard(24);
                empty.add(new JLabel("No bookmarked jobs yet."));
                savedListPanel.add(empty);
            } else {
                for (Job j : jobs) {
                    JPanel c = buildJobCard(j);
                    c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
                    savedListPanel.add(c);
                    savedListPanel.add(Box.createVerticalStrut(10));
                }
            }
            savedListPanel.revalidate();
            savedListPanel.repaint();
        }, null);
    }

    private void loadInbox() {
        User u = ctrl.getCurrentUser();
        if (u == null) return;
        ctrl.runAsync(() -> ctrl.getDb().getMessages(u.getId(), null), msgs -> {
            inboxPanel.removeAll();
            JPanel card = UiTheme.createWhiteCard(16);
            card.setLayout(new BorderLayout(10, 10));

            JTextArea transcript = new JTextArea();
            transcript.setEditable(false);
            transcript.setFont(UiTheme.FONT_BODY);
            StringBuilder sb = new StringBuilder();
            Set<String> empIds = new LinkedHashSet<>();
            String lastEmpName = "";
            String lastJobId = "";
            String lastJobTitle = "";

            for (Message m : msgs) {
                sb.append("[").append(m.getSenderName()).append(" -> ").append(m.getRecipientName())
                  .append("] (").append(m.getJobTitle()).append(")\n  ").append(m.getMessage()).append("\n\n");
                if (!u.getId().equals(m.getSenderId())) {
                    empIds.add(m.getSenderId());
                    lastEmpName = m.getSenderName();
                    lastJobId = m.getJobId();
                    lastJobTitle = m.getJobTitle();
                }
            }
            transcript.setText(sb.length() > 0 ? sb.toString() : "No messages from recruiters yet.");
            card.add(new JScrollPane(transcript), BorderLayout.CENTER);

            if (!empIds.isEmpty()) {
                String replyRecipient = empIds.iterator().next();
                String rName = lastEmpName;
                String jId = lastJobId;
                String jTitle = lastJobTitle;
                JPanel replyBar = new JPanel(new BorderLayout(8, 0));
                replyBar.setOpaque(false);
                JTextField input = UiTheme.styledField("");
                JButton sendBtn = UiTheme.primaryButton("Reply to " + rName);
                sendBtn.addActionListener(e -> {
                    String txt = input.getText().trim();
                    if (txt.isEmpty()) return;
                    ctrl.runAsync(() -> {
                        Message msg = new Message();
                        msg.setRecipientId(replyRecipient);
                        msg.setRecipientName(rName);
                        msg.setJobId(jId);
                        msg.setJobTitle(jTitle);
                        msg.setMessage(txt);
                        return ctrl.getDb().sendMessage(msg, ctrl.getCurrentUser());
                    }, m -> loadInbox(), null);
                });
                replyBar.add(input, BorderLayout.CENTER);
                replyBar.add(sendBtn, BorderLayout.EAST);
                card.add(replyBar, BorderLayout.SOUTH);
            }

            inboxPanel.add(card, BorderLayout.CENTER);
            inboxPanel.revalidate();
            inboxPanel.repaint();
        }, null);
    }

    private void loadProfile() {
        User u = ctrl.getCurrentUser();
        if (u == null) return;
        profileContainer.removeAll();

        JPanel form = UiTheme.createWhiteCard(20);
        form.setLayout(new GridLayout(0, 2, 12, 10));
        form.setMaximumSize(new Dimension(800, 400));

        JTextField nameF = UiTheme.styledField(u.getName());
        JTextField titleF = UiTheme.styledField(u.getTitle());
        JTextField locF = UiTheme.styledField(u.getLocation());
        JTextField expF = UiTheme.styledField(String.valueOf(u.getExperienceYears()));
        JTextField skillsF = UiTheme.styledField(String.join(", ", u.getSkills()));
        JLabel resumeLbl = new JLabel(u.getResumeFileName() != null ? u.getResumeFileName() : "None");
        resumeLbl.setFont(UiTheme.FONT_BOLD);
        resumeLbl.setForeground(UiTheme.PRIMARY_BLUE);

        form.add(new JLabel("Full Name:")); form.add(nameF);
        form.add(new JLabel("Professional Title:")); form.add(titleF);
        form.add(new JLabel("Location:")); form.add(locF);
        form.add(new JLabel("Years of Experience:")); form.add(expF);
        form.add(new JLabel("Skills (comma separated):")); form.add(skillsF);
        form.add(new JLabel("Active Resume:")); form.add(resumeLbl);

        JButton uploadBtn = UiTheme.softBlueButton("Upload New Resume (PDF/DOCX)");
        uploadBtn.addActionListener(e -> chooseAndUploadResume(u, resumeLbl));
        JButton saveBtn = UiTheme.primaryButton("Save Profile");
        saveBtn.addActionListener(e -> ctrl.runAsync(() -> {
            User upd = new User();
            upd.setName(nameF.getText().trim());
            upd.setTitle(titleF.getText().trim());
            upd.setLocation(locF.getText().trim());
            try { upd.setExperienceYears(Integer.parseInt(expF.getText().trim())); } catch (NumberFormatException ignored) {}
            List<String> skills = new ArrayList<>();
            for (String s : skillsF.getText().split(",")) {
                if (!s.isBlank()) skills.add(s.trim());
            }
            upd.setSkills(skills);
            ctrl.getDb().updateUser(u.getId(), upd);
            ctrl.refreshCurrentUser();
            return true;
        }, ok -> JOptionPane.showMessageDialog(this, "Profile updated successfully!"),
           err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Error", JOptionPane.ERROR_MESSAGE)));

        form.add(uploadBtn);
        form.add(saveBtn);
        profileContainer.add(form, BorderLayout.NORTH);
        profileContainer.revalidate();
        profileContainer.repaint();
    }
}
