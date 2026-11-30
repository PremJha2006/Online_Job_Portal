package com.jobportal.ui;

import com.jobportal.model.ProviderApplication;
import com.jobportal.model.User;
import com.jobportal.security.PasswordUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/**
 * Dedicated "Become a Job Provider" section where ANY user or visitor
 * can apply to become a verified Job Provider and track application status.
 */
public class BecomeProviderPanel extends JPanel {
    private final AppController ctrl;

    private final JTextField nameField = UiTheme.styledField("");
    private final JTextField emailField = UiTheme.styledField("");
    private final JPasswordField passwordField = new JPasswordField();
    private final JLabel passwordLabel = new JLabel("Account Password (for new provider account, 8+ chars letters & digits) *");
    private final JTextField companyField = UiTheme.styledField("");
    private final JTextField industryField = UiTheme.styledField("");
    private final JTextField websiteField = UiTheme.styledField("");
    private final JTextField regNoField = UiTheme.styledField("");
    private final JTextField locationField = UiTheme.styledField("");
    private final JTextArea justificationArea = new JTextArea(4, 30);

    private final JTextField lookupEmailField = UiTheme.styledField("");
    private final JTextField lookupIdField = UiTheme.styledField("");
    private final JTextArea statusResultArea = new JTextArea(5, 25);

    public BecomeProviderPanel(AppController ctrl) {
        this.ctrl = ctrl;
        setLayout(new BorderLayout(18, 0));
        setBackground(UiTheme.BG_CANVAS);
        setBorder(new EmptyBorder(18, 22, 22, 22));

        // Left Onboarding Info & Status Lookup Column (Solid Light Blue)
        JPanel leftCol = new JPanel();
        leftCol.setLayout(new BoxLayout(leftCol, BoxLayout.Y_AXIS));
        leftCol.setBackground(UiTheme.BG_CANVAS);
        leftCol.setPreferredSize(new Dimension(360, 560));

        JPanel infoCard = UiTheme.createLightBlueBanner(20);
        infoCard.setLayout(new BoxLayout(infoCard, BoxLayout.Y_AXIS));
        infoCard.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel badge = UiTheme.statusBadge("PROVIDER ONBOARDING", UiTheme.BG_WHITE, UiTheme.PRIMARY_BLUE);
        badge.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel h1 = new JLabel("<html>Apply to Become a<br>Verified Job Provider</html>");
        h1.setFont(UiTheme.FONT_TITLE);
        h1.setForeground(UiTheme.NAVY_BLUE);
        h1.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel desc = new JLabel("<html><body style='width:290px'>Any organization, hiring manager, or existing Job Seeker can apply here. Once verified by an Administrator, you gain full access to the Job Provider Command Center.</body></html>");
        desc.setFont(UiTheme.FONT_BODY);
        desc.setForeground(UiTheme.DEEP_BLUE);
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);

        infoCard.add(badge);
        infoCard.add(Box.createVerticalStrut(10));
        infoCard.add(h1);
        infoCard.add(Box.createVerticalStrut(8));
        infoCard.add(desc);
        infoCard.add(Box.createVerticalStrut(14));
        infoCard.add(makeStepBox("1. Submit Company Verification", "Enter organization and business registration details."));
        infoCard.add(Box.createVerticalStrut(8));
        infoCard.add(makeStepBox("2. Administrator Approval", "Admins review legitimacy before granting employer rights."));
        infoCard.add(Box.createVerticalStrut(8));
        infoCard.add(makeStepBox("3. Hire Talent", "Publish vacancies and manage applicant pipelines."));

        // Status Lookup Card (Solid White)
        JPanel lookupCard = UiTheme.createWhiteCard(16);
        lookupCard.setLayout(new BoxLayout(lookupCard, BoxLayout.Y_AXIS));
        lookupCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel lTitle = new JLabel("Track Provider Application Status");
        lTitle.setFont(UiTheme.FONT_HEADING);
        lTitle.setForeground(UiTheme.NAVY_BLUE);
        lTitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        lookupCard.add(lTitle);
        lookupCard.add(Box.createVerticalStrut(8));
        lookupCard.add(labeled("Email Address:", lookupEmailField));
        lookupCard.add(Box.createVerticalStrut(6));
        lookupCard.add(labeled("Tracking ID (e.g. prov-501):", lookupIdField));
        lookupCard.add(Box.createVerticalStrut(8));

        JButton checkBtn = UiTheme.softBlueButton("Check Application Status");
        checkBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        checkBtn.addActionListener(e -> checkApplicationStatus());
        lookupCard.add(checkBtn);
        lookupCard.add(Box.createVerticalStrut(8));

        statusResultArea.setEditable(false);
        statusResultArea.setLineWrap(true);
        statusResultArea.setWrapStyleWord(true);
        statusResultArea.setBackground(UiTheme.BG_SOFT_BLUE);
        statusResultArea.setBorder(UiTheme.cardBorder(UiTheme.BORDER_BLUE, 8));
        statusResultArea.setFont(UiTheme.FONT_SMALL);
        JScrollPane spStatus = new JScrollPane(statusResultArea);
        spStatus.setAlignmentX(Component.LEFT_ALIGNMENT);
        lookupCard.add(spStatus);

        leftCol.add(infoCard);
        leftCol.add(Box.createVerticalStrut(14));
        leftCol.add(lookupCard);

        // Right Application Form Column (Solid White)
        JPanel formCard = UiTheme.createWhiteCard(22);
        formCard.setLayout(new BorderLayout(10, 14));

        JLabel formHeading = new JLabel("Job Provider Application Form");
        formHeading.setFont(UiTheme.FONT_TITLE);
        formHeading.setForeground(UiTheme.TEXT_DARK);
        formCard.add(formHeading, BorderLayout.NORTH);

        JPanel fields = new JPanel(new GridLayout(0, 2, 12, 10));
        fields.setBackground(UiTheme.BG_WHITE);
        passwordField.setBorder(nameField.getBorder());

        fields.add(labeled("Applicant Full Name *", nameField));
        fields.add(labeled("Work / Contact Email *", emailField));
        fields.add(labeled("Company / Organization Name *", companyField));
        fields.add(labeled("Industry *", industryField));
        fields.add(labeled("Company Website", websiteField));
        fields.add(labeled("Business Reg / Tax ID", regNoField));
        fields.add(labeled("Headquarters Location *", locationField));
        fields.add(labeledComp(passwordLabel, passwordField));

        justificationArea.setLineWrap(true);
        justificationArea.setWrapStyleWord(true);
        justificationArea.setBorder(nameField.getBorder());

        JPanel centerForm = new JPanel(new BorderLayout(0, 12));
        centerForm.setBackground(UiTheme.BG_WHITE);
        centerForm.add(fields, BorderLayout.NORTH);

        JPanel justWrap = new JPanel(new BorderLayout(4, 4));
        justWrap.setBackground(UiTheme.BG_WHITE);
        JLabel jLbl = new JLabel("Hiring Justification & Role Overview *");
        jLbl.setFont(UiTheme.FONT_BOLD);
        justWrap.add(jLbl, BorderLayout.NORTH);
        justWrap.add(new JScrollPane(justificationArea), BorderLayout.CENTER);
        centerForm.add(justWrap, BorderLayout.CENTER);

        JButton submitBtn = UiTheme.primaryButton("Submit Job Provider Application");
        submitBtn.addActionListener(e -> submitApplication());
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        btnPanel.setBackground(UiTheme.BG_WHITE);
        btnPanel.add(submitBtn);

        formCard.add(centerForm, BorderLayout.CENTER);
        formCard.add(btnPanel, BorderLayout.SOUTH);

        add(leftCol, BorderLayout.WEST);
        add(formCard, BorderLayout.CENTER);
        refresh();
    }

    private JPanel makeStepBox(String title, String body) {
        JPanel p = new JPanel(new GridLayout(2, 1));
        p.setBackground(UiTheme.BG_WHITE);
        p.setBorder(UiTheme.cardBorder(UiTheme.BORDER_BLUE, 8));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(320, 56));
        JLabel t = new JLabel(title);
        t.setFont(UiTheme.FONT_BOLD);
        t.setForeground(UiTheme.NAVY_BLUE);
        JLabel b = new JLabel(body);
        b.setFont(UiTheme.FONT_SMALL);
        b.setForeground(UiTheme.TEXT_MUTED);
        p.add(t);
        p.add(b);
        return p;
    }

    private JPanel labeled(String title, JComponent field) {
        JLabel lbl = new JLabel(title);
        lbl.setFont(UiTheme.FONT_BOLD);
        return labeledComp(lbl, field);
    }

    private JPanel labeledComp(JLabel lbl, JComponent field) {
        JPanel p = new JPanel(new BorderLayout(2, 4));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        lbl.setFont(UiTheme.FONT_BOLD);
        p.add(lbl, BorderLayout.NORTH);
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    public void refresh() {
        User u = ctrl.getCurrentUser();
        if (u != null) {
            nameField.setText(u.getName());
            emailField.setText(u.getEmail());
            lookupEmailField.setText(u.getEmail());
            passwordField.setVisible(false);
            passwordLabel.setText("Linked to active account (" + u.getEmail() + ")");

            ctrl.runAsync(() -> ctrl.getDb().getProviderApplications(null, u.getEmail()), apps -> {
                if (!apps.isEmpty()) {
                    displayApplications(apps);
                } else {
                    statusResultArea.setText("No provider application submitted yet for " + u.getEmail() + ".");
                }
            }, null);
        } else {
            passwordField.setVisible(true);
            passwordLabel.setText("Account Password (8+ chars, letters + numbers) *");
        }
    }

    private void submitApplication() {
        User u = ctrl.getCurrentUser();
        if (u != null && "employer".equalsIgnoreCase(u.getRole())) {
            JOptionPane.showMessageDialog(this, "Your account is already an active Job Provider!");
            return;
        }

        String name = nameField.getText().trim();
        String email = emailField.getText().trim();
        String company = companyField.getText().trim();
        String industry = industryField.getText().trim();
        String location = locationField.getText().trim();
        String justification = justificationArea.getText().trim();
        String pwd = new String(passwordField.getPassword());

        if (name.isEmpty() || email.isEmpty() || !email.contains("@") || company.isEmpty() || justification.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Full name, valid email, company name, and justification are required.",
                "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        ctrl.runAsync(() -> {
            ProviderApplication pa = new ProviderApplication();
            pa.setApplicantUserId(u != null ? u.getId() : null);
            pa.setApplicantName(name);
            pa.setApplicantEmail(email);
            pa.setCompanyName(company);
            pa.setIndustry(industry);
            pa.setCompanyWebsite(websiteField.getText().trim());
            pa.setBusinessRegistrationNumber(regNoField.getText().trim());
            pa.setLocation(location);
            pa.setJustification(justification);

            if (u == null && ctrl.getDb().getUserByEmail(email) == null) {
                String pwdErr = PasswordUtil.validateStrength(pwd);
                if (pwdErr != null) throw new IllegalArgumentException(pwdErr);
                pa.setAccountPasswordHash(PasswordUtil.hashPassword(pwd));
            }
            return ctrl.getDb().submitProviderApplication(pa);
        }, created -> {
            lookupEmailField.setText(created.getApplicantEmail());
            lookupIdField.setText(created.getId());
            displayApplications(List.of(created));
            JOptionPane.showMessageDialog(this,
                "Application submitted!\nTracking ID: " + created.getId() + "\nAn Administrator will review your request shortly.",
                "Application Submitted", JOptionPane.INFORMATION_MESSAGE);
        }, err -> JOptionPane.showMessageDialog(this, err.getMessage(), "Submission Error", JOptionPane.ERROR_MESSAGE));
    }

    private void checkApplicationStatus() {
        String email = lookupEmailField.getText().trim();
        String appId = lookupIdField.getText().trim();
        if (email.isEmpty() || appId.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter both Email and Tracking ID to check status.");
            return;
        }
        ctrl.runAsync(() -> {
            List<ProviderApplication> list = ctrl.getDb().getProviderApplications(null, email);
            list.removeIf(p -> !appId.equalsIgnoreCase(p.getId()));
            return list;
        }, this::displayApplications, null);
    }

    private void displayApplications(List<ProviderApplication> list) {
        if (list.isEmpty()) {
            statusResultArea.setText("No matching application found for that Email + Tracking ID.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (ProviderApplication pa : list) {
            sb.append("Company: ").append(pa.getCompanyName())
              .append("\nTracking ID: ").append(pa.getId())
              .append("\nStatus: ").append(pa.getStatus().toUpperCase());
            if (pa.getAdminNotes() != null && !pa.getAdminNotes().isEmpty()) {
                sb.append("\nAdmin Note: ").append(pa.getAdminNotes());
            }
            sb.append("\n---\n");
        }
        statusResultArea.setText(sb.toString());
    }
}
