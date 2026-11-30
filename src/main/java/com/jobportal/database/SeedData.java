package com.jobportal.database;

import com.jobportal.model.*;
import com.jobportal.security.PasswordUtil;

import java.util.*;

public class SeedData {

    private static String getSeedPasswordHash() {
        String demoSecret = System.getenv("JOBPORTAL_DEMO_PASSWORD");
        String raw = (demoSecret != null && !demoSecret.isBlank()) ? demoSecret : "password123";
        return PasswordUtil.hashPassword(raw);
    }

    public static List<User> getInitialUsers() {
        List<User> list = new ArrayList<>();

        // Admin
        User admin = new User("u-admin-1", "Alex Vance", "admin@jobportal.com", getSeedPasswordHash(), "admin", "active");
        admin.setAvatar("https://images.unsplash.com/photo-1534528741775-53994a69daeb?auto=format&fit=crop&w=250&q=80");
        admin.setTitle("System Administrator");
        admin.setLocation("New York, NY");
        admin.setCreatedAt("2026-01-10T08:00:00.000Z");
        list.add(admin);

        // Employer 1
        User emp1 = new User("u-emp-1", "Sarah Jenkins", "recruiter@techcorp.com", getSeedPasswordHash(), "employer", "active");
        emp1.setCompanyName("TechCorp Solutions");
        emp1.setCompanyWebsite("https://techcorp-example.com");
        emp1.setCompanyLogo("https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?auto=format&fit=crop&w=200&q=80");
        emp1.setIndustry("Information Technology & Cloud");
        emp1.setTitle("Lead Technical Recruiter");
        emp1.setLocation("San Francisco, CA");
        emp1.setCreatedAt("2026-01-15T09:30:00.000Z");
        list.add(emp1);

        // Employer 2
        User emp2 = new User("u-emp-2", "David Chen", "hr@innovate.io", getSeedPasswordHash(), "employer", "active");
        emp2.setCompanyName("Innovate AI Labs");
        emp2.setCompanyWebsite("https://innovateai-example.com");
        emp2.setCompanyLogo("https://images.unsplash.com/photo-1614680376593-902f749f7ffc?auto=format&fit=crop&w=200&q=80");
        emp2.setIndustry("Artificial Intelligence & Robotics");
        emp2.setTitle("Head of Talent");
        emp2.setLocation("New York, NY");
        emp2.setCreatedAt("2026-01-20T11:15:00.000Z");
        list.add(emp2);

        // Job Seeker 1
        User seeker1 = new User("u-seeker-1", "Johnathan Doe", "john.dev@gmail.com", getSeedPasswordHash(), "seeker", "active");
        seeker1.setTitle("Senior Full Stack Engineer");
        seeker1.setPhone("+1 (555) 234-5678");
        seeker1.setLocation("Austin, TX");
        seeker1.setBio("Passionate full-stack developer with 6+ years of experience building scalable web applications with Java, React, Node.js, TypeScript, and AWS.");
        seeker1.setSkills(Arrays.asList("Java", "React", "TypeScript", "PostgreSQL", "Docker", "AWS", "GraphQL"));
        seeker1.setExperienceYears(6);
        seeker1.setPortfolioUrl("https://johndoe-portfolio.dev");
        seeker1.setGithubUrl("https://github.com/johndoe");
        seeker1.setLinkedinUrl("https://linkedin.com/in/johndoe-dev");
        seeker1.setResumeFileName("Johnathan_Doe_FullStack_Resume.pdf");
        seeker1.setResumeUrl("/uploads/sample_resume_john.pdf");
        seeker1.setCreatedAt("2026-02-01T14:20:00.000Z");
        list.add(seeker1);

        // Job Seeker 2
        User seeker2 = new User("u-seeker-2", "Emily Watson", "emily.ux@gmail.com", getSeedPasswordHash(), "seeker", "active");
        seeker2.setTitle("Lead UI/UX & Product Designer");
        seeker2.setPhone("+1 (555) 876-5432");
        seeker2.setLocation("Seattle, WA");
        seeker2.setBio("Design lead crafting intuitive, accessible, and delightful digital user experiences with Figma, Design Systems, and user research.");
        seeker2.setSkills(Arrays.asList("Figma", "Design Systems", "User Research", "Wireframing", "Prototyping", "UI Design"));
        seeker2.setExperienceYears(5);
        seeker2.setPortfolioUrl("https://emilywatson.design");
        seeker2.setGithubUrl("https://github.com/emilywatson");
        seeker2.setLinkedinUrl("https://linkedin.com/in/emily-watson-ux");
        seeker2.setResumeFileName("Emily_Watson_ProductDesign_Resume.pdf");
        seeker2.setResumeUrl("/uploads/sample_resume_emily.pdf");
        seeker2.setCreatedAt("2026-02-10T16:00:00.000Z");
        list.add(seeker2);

        // Job Seeker 3
        User seeker3 = new User("u-seeker-3", "Marcus Reynolds", "marcus.data@gmail.com", getSeedPasswordHash(), "seeker", "active");
        seeker3.setTitle("Data Scientist & ML Engineer");
        seeker3.setPhone("+1 (555) 998-1122");
        seeker3.setLocation("Boston, MA");
        seeker3.setBio("Machine learning researcher and data scientist specializing in LLM applications, deep learning, PyTorch, and predictive analytics.");
        seeker3.setSkills(Arrays.asList("Python", "PyTorch", "TensorFlow", "Scikit-Learn", "SQL", "FastAPI", "NLP"));
        seeker3.setExperienceYears(4);
        seeker3.setPortfolioUrl("https://marcusreynolds-ml.com");
        seeker3.setGithubUrl("https://github.com/marcusreynolds");
        seeker3.setLinkedinUrl("https://linkedin.com/in/marcus-reynolds-data");
        seeker3.setResumeFileName("Marcus_Reynolds_ML_Resume.pdf");
        seeker3.setResumeUrl("/uploads/sample_resume_marcus.pdf");
        seeker3.setCreatedAt("2026-02-15T10:40:00.000Z");
        list.add(seeker3);

        return list;
    }

    public static List<Job> getInitialJobs() {
        List<Job> list = new ArrayList<>();

        Job j1 = new Job();
        j1.setId("job-101");
        j1.setEmployerId("u-emp-1");
        j1.setEmployerName("Sarah Jenkins");
        j1.setCompanyName("TechCorp Solutions");
        j1.setCompanyLogo("https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?auto=format&fit=crop&w=200&q=80");
        j1.setTitle("Senior Full Stack Java / React Engineer");
        j1.setCategory("Software Engineering");
        j1.setJobType("Full-time");
        j1.setWorkplaceType("Remote");
        j1.setLocation("San Francisco, CA (Remote OK)");
        j1.setSalaryMin(130000);
        j1.setSalaryMax(165000);
        j1.setExperienceLevel("Senior (5+ years)");
        j1.setDescription("We are seeking an experienced Senior Full Stack Engineer to lead the development of our high-traffic enterprise cloud platform. You will design scalable architectures, build modern web frontends, and implement reliable Java microservices.");
        j1.setRequirements(Arrays.asList(
            "5+ years building full stack web applications with Java and React",
            "Strong understanding of TypeScript, state management, and modern component architectures",
            "Hands-on experience with SQL databases (PostgreSQL/H2/MySQL) and RESTful APIs",
            "Proficiency with cloud platforms (AWS/GCP), CI/CD pipelines, and containerization (Docker)"
        ));
        j1.setBenefits(Arrays.asList(
            "100% remote flexibility with home office stipend",
            "Comprehensive health, dental, and vision insurance",
            "Unlimited PTO and generous parental leave",
            "Annual $3,000 learning & conference budget"
        ));
        j1.setSkills(Arrays.asList("Java", "React", "TypeScript", "SQL", "AWS", "Docker"));
        j1.setApprovalStatus("approved");
        j1.setStatus("active");
        j1.setViewsCount(342);
        j1.setDeadline("2026-12-30");
        j1.setCreatedAt("2026-02-20T10:00:00.000Z");
        list.add(j1);

        Job j2 = new Job();
        j2.setId("job-102");
        j2.setEmployerId("u-emp-1");
        j2.setEmployerName("Sarah Jenkins");
        j2.setCompanyName("TechCorp Solutions");
        j2.setCompanyLogo("https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?auto=format&fit=crop&w=200&q=80");
        j2.setTitle("Lead UI/UX Product Designer");
        j2.setCategory("UI/UX & Product Design");
        j2.setJobType("Full-time");
        j2.setWorkplaceType("Hybrid");
        j2.setLocation("San Francisco, CA");
        j2.setSalaryMin(120000);
        j2.setSalaryMax(150000);
        j2.setExperienceLevel("Mid-Senior (4+ years)");
        j2.setDescription("Join TechCorp as our Lead Product Designer. You will be responsible for defining user flows, conducting usability testing, and maintaining our centralized design system across web and mobile suites.");
        j2.setRequirements(Arrays.asList(
            "4+ years of UX/UI product design experience in SaaS or B2B environments",
            "Expertise in Figma, design systems, wireframing, and interactive prototypes",
            "Proven track record of conducting user research and data-driven design iterations"
        ));
        j2.setBenefits(Arrays.asList(
            "Hybrid schedule (2 days in-office, 3 days remote)",
            "Health, Dental, and Vision coverage",
            "Competitive equity grants"
        ));
        j2.setSkills(Arrays.asList("Figma", "Design Systems", "Prototyping", "User Research", "Wireframing"));
        j2.setApprovalStatus("approved");
        j2.setStatus("active");
        j2.setViewsCount(218);
        j2.setDeadline("2026-12-25");
        j2.setCreatedAt("2026-02-22T14:30:00.000Z");
        list.add(j2);

        Job j3 = new Job();
        j3.setId("job-103");
        j3.setEmployerId("u-emp-2");
        j3.setEmployerName("David Chen");
        j3.setCompanyName("Innovate AI Labs");
        j3.setCompanyLogo("https://images.unsplash.com/photo-1614680376593-902f749f7ffc?auto=format&fit=crop&w=200&q=80");
        j3.setTitle("Machine Learning & GenAI Research Scientist");
        j3.setCategory("Data Science & AI");
        j3.setJobType("Full-time");
        j3.setWorkplaceType("Remote");
        j3.setLocation("New York, NY (Remote OK)");
        j3.setSalaryMin(150000);
        j3.setSalaryMax(195000);
        j3.setExperienceLevel("Senior (4+ years)");
        j3.setDescription("Innovate AI Labs is hiring a Machine Learning Research Scientist to develop cutting-edge Large Language Model agents, retrieval-augmented generation (RAG) architectures, and real-time multimodal inference pipelines.");
        j3.setRequirements(Arrays.asList(
            "MS or PhD in Computer Science, Machine Learning, or related quantitative field",
            "3+ years building and deploying deep learning / NLP models in production",
            "Mastery of Python, PyTorch, HuggingFace transformers, and vector databases"
        ));
        j3.setBenefits(Arrays.asList(
            "Top-of-market base salary + substantial early-stage equity",
            "Unlimited compute budget (NVIDIA H100 clusters)",
            "Comprehensive health & dental plan"
        ));
        j3.setSkills(Arrays.asList("Python", "PyTorch", "LLMs", "RAG", "NLP", "FastAPI"));
        j3.setApprovalStatus("approved");
        j3.setStatus("active");
        j3.setViewsCount(480);
        j3.setDeadline("2026-12-20");
        j3.setCreatedAt("2026-02-25T09:15:00.000Z");
        list.add(j3);

        Job j4 = new Job();
        j4.setId("job-104");
        j4.setEmployerId("u-emp-2");
        j4.setEmployerName("David Chen");
        j4.setCompanyName("Innovate AI Labs");
        j4.setCompanyLogo("https://images.unsplash.com/photo-1614680376593-902f749f7ffc?auto=format&fit=crop&w=200&q=80");
        j4.setTitle("DevOps & Cloud Infrastructure Architect");
        j4.setCategory("DevOps & Cloud");
        j4.setJobType("Contract");
        j4.setWorkplaceType("Remote");
        j4.setLocation("Remote");
        j4.setSalaryMin(95000);
        j4.setSalaryMax(125000);
        j4.setExperienceLevel("Mid-Level (3+ years)");
        j4.setDescription("We need an experienced Cloud & DevOps Architect to maintain our Kubernetes clusters, setup Terraform automation, and optimize cloud infrastructure costs across AWS and GCP.");
        j4.setRequirements(Arrays.asList(
            "3+ years managing production Kubernetes and cloud environments",
            "Proficiency in Terraform, Helm, and GitHub Actions CI/CD"
        ));
        j4.setBenefits(Arrays.asList("Flexible working hours", "Equipment stipend"));
        j4.setSkills(Arrays.asList("Kubernetes", "Terraform", "AWS", "Docker", "CI/CD"));
        j4.setApprovalStatus("pending");
        j4.setStatus("pending_approval");
        j4.setViewsCount(15);
        j4.setDeadline("2026-12-28");
        j4.setCreatedAt("2026-03-01T11:00:00.000Z");
        list.add(j4);

        Job j5 = new Job();
        j5.setId("job-105");
        j5.setEmployerId("u-emp-1");
        j5.setEmployerName("Sarah Jenkins");
        j5.setCompanyName("TechCorp Solutions");
        j5.setCompanyLogo("https://images.unsplash.com/photo-1618005182384-a83a8bd57fbe?auto=format&fit=crop&w=200&q=80");
        j5.setTitle("Growth Marketing & SEO Specialist");
        j5.setCategory("Marketing & Sales");
        j5.setJobType("Part-time");
        j5.setWorkplaceType("Remote");
        j5.setLocation("Remote");
        j5.setSalaryMin(45000);
        j5.setSalaryMax(65000);
        j5.setExperienceLevel("Junior-Mid (2+ years)");
        j5.setDescription("Help expand TechCorp's organic footprint! We are seeking an energetic Growth Marketer with proven experience in technical SEO, content strategy, and inbound lead generation.");
        j5.setRequirements(Arrays.asList(
            "2+ years experience in B2B SaaS marketing or growth agency",
            "Expertise in Google Analytics 4, Ahrefs, SEMrush, and HubSpot"
        ));
        j5.setBenefits(Arrays.asList("Flexible part-time 20 hrs/week schedule", "Performance bonuses"));
        j5.setSkills(Arrays.asList("SEO", "Content Strategy", "Google Analytics", "HubSpot"));
        j5.setApprovalStatus("pending");
        j5.setStatus("pending_approval");
        j5.setViewsCount(8);
        j5.setDeadline("2026-12-18");
        j5.setCreatedAt("2026-03-02T13:45:00.000Z");
        list.add(j5);

        return list;
    }

    public static List<Application> getInitialApplications() {
        List<Application> list = new ArrayList<>();

        Application a1 = new Application();
        a1.setId("app-201");
        a1.setJobId("job-101");
        a1.setJobTitle("Senior Full Stack Java / React Engineer");
        a1.setCompanyName("TechCorp Solutions");
        a1.setEmployerId("u-emp-1");
        a1.setSeekerId("u-seeker-1");
        a1.setApplicantName("Johnathan Doe");
        a1.setApplicantEmail("john.dev@gmail.com");
        a1.setApplicantPhone("+1 (555) 234-5678");
        a1.setApplicantTitle("Senior Full Stack Engineer");
        a1.setExperienceYears(6);
        a1.setSkills(Arrays.asList("Java", "React", "TypeScript", "PostgreSQL", "AWS"));
        a1.setResumeFileName("Johnathan_Doe_FullStack_Resume.pdf");
        a1.setResumeUrl("/uploads/sample_resume_john.pdf");
        a1.setPortfolioUrl("https://johndoe-portfolio.dev");
        a1.setCoverLetter("Dear Hiring Team at TechCorp, I have spent the last 6 years building high-concurrency cloud applications with Java and React. Your platform matches my architectural philosophy.");
        a1.setStatus("interview_scheduled");
        a1.setRating(5);
        a1.setEmployerNotes("Excellent portfolio. Technical interview scheduled for Thursday at 2 PM EST.");
        a1.setAppliedAt("2026-02-21T11:00:00.000Z");

        List<Map<String, String>> h1 = new ArrayList<>();
        h1.add(historyEntry("submitted", "2026-02-21T11:00:00.000Z", "Application received"));
        h1.add(historyEntry("under_review", "2026-02-22T09:30:00.000Z", "Resume reviewed by Sarah Jenkins"));
        h1.add(historyEntry("shortlisted", "2026-02-23T14:15:00.000Z", "Candidate shortlisted for technical round"));
        h1.add(historyEntry("interview_scheduled", "2026-02-24T16:00:00.000Z", "Sent calendar invite for technical interview"));
        a1.setStatusHistory(h1);
        list.add(a1);

        Application a2 = new Application();
        a2.setId("app-202");
        a2.setJobId("job-102");
        a2.setJobTitle("Lead UI/UX Product Designer");
        a2.setCompanyName("TechCorp Solutions");
        a2.setEmployerId("u-emp-1");
        a2.setSeekerId("u-seeker-2");
        a2.setApplicantName("Emily Watson");
        a2.setApplicantEmail("emily.ux@gmail.com");
        a2.setApplicantPhone("+1 (555) 876-5432");
        a2.setApplicantTitle("Lead UI/UX & Product Designer");
        a2.setExperienceYears(5);
        a2.setSkills(Arrays.asList("Figma", "Design Systems", "User Research", "Prototyping"));
        a2.setResumeFileName("Emily_Watson_ProductDesign_Resume.pdf");
        a2.setResumeUrl("/uploads/sample_resume_emily.pdf");
        a2.setPortfolioUrl("https://emilywatson.design");
        a2.setCoverLetter("Hi Sarah, TechCorp's recent design redesign caught my eye! I have built and scaled multi-brand design systems for over 4 enterprise clients.");
        a2.setStatus("shortlisted");
        a2.setRating(4);
        a2.setEmployerNotes("Great design system case studies. Shortlisted for design challenge review.");
        a2.setAppliedAt("2026-02-23T10:15:00.000Z");

        List<Map<String, String>> h2 = new ArrayList<>();
        h2.add(historyEntry("submitted", "2026-02-23T10:15:00.000Z", "Application submitted"));
        h2.add(historyEntry("under_review", "2026-02-24T11:00:00.000Z", "Screened by recruiter"));
        h2.add(historyEntry("shortlisted", "2026-02-25T15:20:00.000Z", "Shortlisted candidate"));
        a2.setStatusHistory(h2);
        list.add(a2);

        Application a3 = new Application();
        a3.setId("app-203");
        a3.setJobId("job-103");
        a3.setJobTitle("Machine Learning & GenAI Research Scientist");
        a3.setCompanyName("Innovate AI Labs");
        a3.setEmployerId("u-emp-2");
        a3.setSeekerId("u-seeker-3");
        a3.setApplicantName("Marcus Reynolds");
        a3.setApplicantEmail("marcus.data@gmail.com");
        a3.setApplicantPhone("+1 (555) 998-1122");
        a3.setApplicantTitle("Data Scientist & ML Engineer");
        a3.setExperienceYears(4);
        a3.setSkills(Arrays.asList("Python", "PyTorch", "LLMs", "RAG", "FastAPI"));
        a3.setResumeFileName("Marcus_Reynolds_ML_Resume.pdf");
        a3.setResumeUrl("/uploads/sample_resume_marcus.pdf");
        a3.setPortfolioUrl("https://marcusreynolds-ml.com");
        a3.setCoverLetter("Dear David, I have been building production RAG pipelines and fine-tuning models for multi-agent workflows.");
        a3.setStatus("under_review");
        a3.setRating(4);
        a3.setEmployerNotes("Impressive LLM evaluation benchmarks in portfolio.");
        a3.setAppliedAt("2026-02-26T12:00:00.000Z");

        List<Map<String, String>> h3 = new ArrayList<>();
        h3.add(historyEntry("submitted", "2026-02-26T12:00:00.000Z", "Application received"));
        h3.add(historyEntry("under_review", "2026-02-27T09:00:00.000Z", "Evaluating candidate experience"));
        a3.setStatusHistory(h3);
        list.add(a3);

        return list;
    }

    private static Map<String, String> historyEntry(String status, String date, String note) {
        Map<String, String> m = new HashMap<>();
        m.put("status", status);
        m.put("date", date);
        m.put("note", note);
        return m;
    }

    public static List<ProviderApplication> getInitialProviderApplications() {
        List<ProviderApplication> list = new ArrayList<>();

        ProviderApplication pa1 = new ProviderApplication();
        pa1.setId("prov-501");
        pa1.setApplicantUserId(null);
        pa1.setApplicantName("Elena Rostova");
        pa1.setApplicantEmail("talent@skylinecloud.io");
        pa1.setAccountPasswordHash(getSeedPasswordHash());
        pa1.setCompanyName("Skyline Cloud Robotics");
        pa1.setIndustry("Cloud Computing & Robotics");
        pa1.setCompanyWebsite("https://skylinecloud-example.io");
        pa1.setBusinessRegistrationNumber("REG-US-994821");
        pa1.setLocation("Seattle, WA");
        pa1.setJustification("We are expanding our engineering team and need verified employer access to hire 12 cloud and robotics engineers.");
        pa1.setStatus("pending");
        pa1.setCreatedAt("2026-03-01T09:15:00.000Z");
        list.add(pa1);

        return list;
    }

    public static List<Message> getInitialMessages() {
        List<Message> list = new ArrayList<>();

        Message m1 = new Message();
        m1.setId("msg-301");
        m1.setSenderId("u-emp-1");
        m1.setSenderName("Sarah Jenkins (TechCorp)");
        m1.setSenderRole("employer");
        m1.setRecipientId("u-seeker-1");
        m1.setRecipientName("Johnathan Doe");
        m1.setJobId("job-101");
        m1.setJobTitle("Senior Full Stack Java / React Engineer");
        m1.setMessage("Hi Johnathan! We loved reviewing your GitHub projects and full-stack portfolio. Would you be available for a 45-minute technical video call this Thursday at 2:00 PM EST?");
        m1.setCreatedAt("2026-02-24T16:05:00.000Z");
        m1.setRead(true);
        list.add(m1);

        Message m2 = new Message();
        m2.setId("msg-302");
        m2.setSenderId("u-seeker-1");
        m2.setSenderName("Johnathan Doe");
        m2.setSenderRole("seeker");
        m2.setRecipientId("u-emp-1");
        m2.setRecipientName("Sarah Jenkins (TechCorp)");
        m2.setJobId("job-101");
        m2.setJobTitle("Senior Full Stack Java / React Engineer");
        m2.setMessage("Hi Sarah, thank you for reaching out! Thursday at 2:00 PM EST works great for me. Looking forward to discussing the role!");
        m2.setCreatedAt("2026-02-24T16:30:00.000Z");
        m2.setRead(true);
        list.add(m2);

        Message m3 = new Message();
        m3.setId("msg-303");
        m3.setSenderId("u-emp-1");
        m3.setSenderName("Sarah Jenkins (TechCorp)");
        m3.setSenderRole("employer");
        m3.setRecipientId("u-seeker-2");
        m3.setRecipientName("Emily Watson");
        m3.setJobId("job-102");
        m3.setJobTitle("Lead UI/UX Product Designer");
        m3.setMessage("Hi Emily, your design system case studies are brilliant. We've shortlisted your application and our Head of Design will reach out shortly!");
        m3.setCreatedAt("2026-02-25T15:30:00.000Z");
        m3.setRead(false);
        list.add(m3);

        return list;
    }

    public static List<ActivityLog> getInitialLogs() {
        List<ActivityLog> list = new ArrayList<>();
        list.add(new ActivityLog("act-1", "user_registered", "Marcus Reynolds", "seeker", "New job seeker registered (Data Scientist)", "2026-02-15T10:40:00.000Z"));
        list.add(new ActivityLog("act-2", "job_posted", "Sarah Jenkins", "employer", "Posted new job 'Senior Full Stack Java / React Engineer'", "2026-02-20T10:00:00.000Z"));
        list.add(new ActivityLog("act-3", "job_approved", "Alex Vance", "admin", "Approved job listing 'Senior Full Stack Java / React Engineer'", "2026-02-20T10:30:00.000Z"));
        list.add(new ActivityLog("act-4", "application_submitted", "Johnathan Doe", "seeker", "Applied for 'Senior Full Stack Java / React Engineer' at TechCorp Solutions", "2026-02-21T11:00:00.000Z"));
        list.add(new ActivityLog("act-5", "status_changed", "Sarah Jenkins", "employer", "Updated Johnathan Doe's status to 'Interview Scheduled'", "2026-02-24T16:00:00.000Z"));
        list.add(new ActivityLog("act-6", "provider_applied", "Elena Rostova", "guest", "Submitted Job Provider application for 'Skyline Cloud Robotics'", "2026-03-01T09:15:00.000Z"));
        return list;
    }

    public static List<Notification> getInitialNotifications() {
        List<Notification> list = new ArrayList<>();
        list.add(new Notification("notif-1", "u-seeker-1", "application_update", "Interview Scheduled",
            "TechCorp Solutions scheduled your interview for Senior Full Stack Java / React Engineer.", false, "2026-02-24T16:00:00.000Z"));
        list.add(new Notification("notif-2", "u-seeker-2", "application_update", "Application Shortlisted",
            "You have been shortlisted for Lead UI/UX Product Designer at TechCorp Solutions.", false, "2026-02-25T15:20:00.000Z"));
        list.add(new Notification("notif-3", "u-admin-1", "provider_decision", "New Provider Application",
            "Elena Rostova (Skyline Cloud Robotics) applied to become a verified Job Provider.", false, "2026-03-01T09:15:00.000Z"));
        return list;
    }
}
