// CareerPulse Java Edition - Specialized Role UIs (Solid White & Light Blue)

const API_BASE = '/api';

const DEMO_CREDENTIALS = {
    seeker1: { email: 'john.dev@gmail.com', password: 'password123', label: 'Job Seeker (John)' },
    seeker2: { email: 'emily.ux@gmail.com', password: 'password123', label: 'Job Seeker (Emily)' },
    employer1: { email: 'recruiter@techcorp.com', password: 'password123', label: 'Job Provider (TechCorp)' },
    admin: { email: 'admin@jobportal.com', password: 'password123', label: 'Admin (Alex)' }
};

let currentUser = null;
let sessionToken = null;

let currentSection = 'seeker_section'; // seeker_section | job_details | provider_section | become_provider | admin_section
let seekerTab = 'explore'; // explore | applications | saved | messages | profile
let providerTab = 'overview'; // overview | jobs | applicants | messenger | post_job
let adminTab = 'users'; // users | jobs | provider_apps | stats | activity | settings

let allJobsCache = [];
let savedJobIds = new Set();
let selectedJobId = 'job-101';
let selectedApplicantId = null;
let editingJobData = null;
let activeCharts = {};

// ================= INITIALIZATION =================

document.addEventListener('DOMContentLoaded', async () => {
    const savedToken = sessionStorage.getItem('cp_token');
    if (savedToken) {
        sessionToken = savedToken;
        try {
            const me = await apiCall('/auth/me', 'GET', null, true);
            currentUser = me.user;
        } catch (e) {
            sessionToken = null;
            currentUser = null;
            sessionStorage.removeItem('cp_token');
        }
    }
    updateSessionUI();
    navigateTo('seeker_section');
});

// ================= HELPERS & API =================

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

function authResumeUrl(url) {
    if (!url) return '#';
    if (!sessionToken) return url;
    const sep = url.includes('?') ? '&' : '?';
    return `${url}${sep}token=${encodeURIComponent(sessionToken)}`;
}

async function apiCall(endpoint, method = 'GET', body = null, silent = false) {
    const headers = { 'Content-Type': 'application/json' };
    if (sessionToken) {
        headers['Authorization'] = `Bearer ${sessionToken}`;
    }

    const config = { method, headers };
    if (body !== null) {
        config.body = JSON.stringify(body);
    }

    try {
        const response = await fetch(`${API_BASE}${endpoint}`, config);
        const data = await response.json();
        if (!response.ok) {
            throw new Error(data.error || 'Request failed');
        }
        return data;
    } catch (err) {
        if (!silent) {
            showToast(err.message, 'error');
        }
        throw err;
    }
}

function showToast(message, type = 'info') {
    const container = document.getElementById('toast-container');
    const toast = document.createElement('div');
    toast.className = `pointer-events-auto flex items-start gap-3 p-4 rounded-xl shadow-lg border text-xs font-bold animate-fade-in ${
        type === 'success' ? 'bg-[#f0fdf4] border-[#bbf7d0] text-[#166534]' :
        type === 'error' ? 'bg-[#fef2f2] border-[#fecaca] text-[#991b1b]' :
        'bg-[#f0f7ff] border-[#bae6fd] text-[#0369a1]'
    }`;

    const icon = type === 'success' ? '<i class="fa-solid fa-circle-check text-emerald-600 mt-0.5"></i>' :
                 type === 'error' ? '<i class="fa-solid fa-circle-exclamation text-rose-600 mt-0.5"></i>' :
                 '<i class="fa-solid fa-circle-info text-[#0284c7] mt-0.5"></i>';

    toast.innerHTML = `
        ${icon}
        <div class="flex-1">${escapeHtml(message)}</div>
        <button onclick="this.parentElement.remove()" class="text-slate-400 hover:text-slate-600"><i class="fa-solid fa-xmark"></i></button>
    `;

    container.appendChild(toast);
    setTimeout(() => {
        if (toast.parentElement) toast.remove();
    }, 4200);
}

function openModal(title, contentHtml) {
    document.getElementById('modal-title').innerText = title;
    document.getElementById('modal-body').innerHTML = contentHtml;
    const modal = document.getElementById('modal-container');
    modal.classList.remove('hidden');
    modal.classList.add('flex');
}

function closeModal() {
    const modal = document.getElementById('modal-container');
    modal.classList.add('hidden');
    modal.classList.remove('flex');
}

// ================= AUTHENTICATION & SESSION UI =================

async function loginDemoUser(key) {
    const creds = DEMO_CREDENTIALS[key];
    if (!creds) return;
    try {
        const res = await apiCall('/auth/login', 'POST', { email: creds.email, password: creds.password });
        setSession(res.token, res.user);
        showToast(`Signed in as ${res.user.name} (${res.user.role.toUpperCase()})`, 'success');
        if (res.user.role === 'admin') navigateTo('admin_section');
        else if (res.user.role === 'employer') navigateTo('provider_section');
        else navigateTo('seeker_section');
    } catch (e) {}
}

function setSession(token, user) {
    sessionToken = token;
    currentUser = user;
    if (token) {
        sessionStorage.setItem('cp_token', token);
    } else {
        sessionStorage.removeItem('cp_token');
    }
    updateSessionUI();
    if (currentUser) {
        loadNotifications();
    }
}

async function logoutUser() {
    try {
        if (sessionToken) {
            await apiCall('/auth/logout', 'POST', {}, true);
        }
    } catch (ignored) {}
    setSession(null, null);
    savedJobIds.clear();
    showToast('Signed out successfully', 'info');
    navigateTo('seeker_section');
}

function updateSessionUI() {
    const nameEl = document.getElementById('active-user-name');
    const roleEl = document.getElementById('active-user-role');
    const guestActions = document.getElementById('auth-guest-actions');
    const userPill = document.getElementById('auth-user-pill');
    const notifWrapper = document.getElementById('notif-wrapper');
    const adminNav = document.getElementById('nav-btn-admin');
    const mobileAdminNav = document.getElementById('mobile-nav-admin');

    if (currentUser) {
        nameEl.innerText = currentUser.name;
        roleEl.innerText = currentUser.role.toUpperCase();
        guestActions.classList.add('hidden');
        userPill.classList.remove('hidden');
        userPill.classList.add('flex');
        notifWrapper.classList.remove('hidden');

        document.getElementById('user-avatar-text').innerText = currentUser.name.charAt(0).toUpperCase();
        document.getElementById('user-display-name').innerText = currentUser.name;
        document.getElementById('user-role-badge').innerText = currentUser.role.toUpperCase();

        if (currentUser.role === 'admin') {
            adminNav.classList.remove('hidden');
            adminNav.classList.add('flex');
            mobileAdminNav.classList.remove('hidden');
        } else {
            adminNav.classList.add('hidden');
            adminNav.classList.remove('flex');
            mobileAdminNav.classList.add('hidden');
        }
    } else {
        nameEl.innerText = 'Guest Visitor';
        roleEl.innerText = 'GUEST';
        guestActions.classList.remove('hidden');
        userPill.classList.add('hidden');
        userPill.classList.remove('flex');
        notifWrapper.classList.add('hidden');
        adminNav.classList.add('hidden');
        mobileAdminNav.classList.add('hidden');
    }

    // Highlight active section nav button
    const navButtons = {
        seeker_section: document.getElementById('nav-btn-seeker'),
        job_details: document.getElementById('nav-btn-seeker'),
        provider_section: document.getElementById('nav-btn-provider'),
        become_provider: document.getElementById('nav-btn-become'),
        admin_section: document.getElementById('nav-btn-admin')
    };

    Object.entries(navButtons).forEach(([key, btn]) => {
        if (!btn) return;
        const isActive = (currentSection === key) || (currentSection === 'job_details' && key === 'seeker_section');
        if (isActive) {
            btn.className = btn.className.replace(/bg-white text-\[#475569\] border-transparent/g, '') + ' bg-[#e0f2fe] text-[#0284c7] border-[#bae6fd]';
            btn.classList.remove('bg-white', 'text-[#475569]', 'border-transparent');
            btn.classList.add('bg-[#e0f2fe]', 'text-[#0284c7]', 'border-[#bae6fd]');
        } else {
            btn.classList.remove('bg-[#e0f2fe]', 'text-[#0284c7]', 'border-[#bae6fd]');
            btn.classList.add('bg-white', 'text-[#475569]', 'border-transparent');
        }
    });
}

// ================= NOTIFICATIONS =================

async function loadNotifications() {
    if (!currentUser) return;
    try {
        const list = await apiCall('/notifications', 'GET', null, true);
        const unread = list.filter(n => !n.read).length;
        const badge = document.getElementById('notif-badge');
        if (unread > 0) {
            badge.innerText = unread;
            badge.classList.remove('hidden');
        } else {
            badge.classList.add('hidden');
        }

        const listEl = document.getElementById('notif-list');
        if (list.length === 0) {
            listEl.innerHTML = `<div class="p-4 text-center text-xs text-[#64748b]">No notifications yet.</div>`;
        } else {
            listEl.innerHTML = list.map(n => `
                <div class="p-3 text-xs ${n.read ? 'bg-white' : 'bg-[#f0f7ff]'}">
                    <div class="font-bold text-[#0f172a] flex justify-between gap-2">
                        <span>${escapeHtml(n.title)}</span>
                        ${!n.read ? '<span class="w-2 h-2 rounded-full bg-[#0284c7] shrink-0 mt-1"></span>' : ''}
                    </div>
                    <p class="text-[#475569] mt-0.5 leading-snug">${escapeHtml(n.message)}</p>
                    <span class="text-[10px] text-[#64748b] block mt-1">${new Date(n.createdAt).toLocaleString()}</span>
                </div>
            `).join('');
        }
    } catch (ignored) {}
}

function toggleNotificationDropdown() {
    const dd = document.getElementById('notif-dropdown');
    dd.classList.toggle('hidden');
    if (!dd.classList.contains('hidden')) {
        loadNotifications();
    }
}

async function markAllNotificationsRead() {
    await apiCall('/notifications/read', 'PATCH', {});
    loadNotifications();
}

// ================= AUTH MODALS (LOGIN, REGISTER, PASSWORD) =================

function openAuthModal(mode = 'login') {
    if (mode === 'login') {
        openModal('Sign In to CareerPulse', `
            <form onsubmit="submitLoginForm(event)" class="space-y-4 text-xs">
                <div class="p-3 bg-[#f0f7ff] border border-[#bae6fd] rounded-xl text-[#0369a1]">
                    Enter your registered email & password, or use the top Demo Sign-In bar.
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Email Address *</label>
                    <input id="login-email" type="email" required placeholder="you@example.com" class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] font-semibold">
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Password *</label>
                    <input id="login-password" type="password" required placeholder="••••••••" class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] font-semibold">
                </div>
                <div class="flex items-center justify-between pt-2">
                    <button type="button" onclick="openAuthModal('register')" class="text-[#0284c7] font-bold hover:underline">Need an account? Register</button>
                    <button type="submit" class="px-6 py-2.5 rounded-xl bg-[#0284c7] hover:bg-[#0369a1] text-white font-bold">Sign In</button>
                </div>
            </form>
        `);
    } else {
        openModal('Create Job Seeker Account', `
            <form onsubmit="submitRegisterForm(event)" class="space-y-4 text-xs">
                <div class="p-3 bg-[#f0f7ff] border border-[#bae6fd] rounded-xl text-[#0369a1]">
                    Want to hire talent instead? Use the <strong>Become a Job Provider</strong> section to apply for verified employer access.
                </div>
                <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Full Name *</label>
                        <input id="reg-name" type="text" required placeholder="Alex Morgan" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                    </div>
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Email Address *</label>
                        <input id="reg-email" type="email" required placeholder="alex@example.com" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                    </div>
                </div>
                <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Password (min 8 chars, letters + numbers) *</label>
                        <input id="reg-password" type="password" required minlength="8" placeholder="SecurePass123" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                    </div>
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Professional Title</label>
                        <input id="reg-title" type="text" placeholder="Java Backend Developer" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                    </div>
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Location</label>
                    <input id="reg-location" type="text" placeholder="Austin, TX or Remote" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                </div>
                <div class="flex items-center justify-between pt-2">
                    <button type="button" onclick="openAuthModal('login')" class="text-[#0284c7] font-bold hover:underline">Already registered? Sign In</button>
                    <button type="submit" class="px-6 py-2.5 rounded-xl bg-[#0284c7] hover:bg-[#0369a1] text-white font-bold">Create Account</button>
                </div>
            </form>
        `);
    }
}

async function submitLoginForm(e) {
    e.preventDefault();
    try {
        const res = await apiCall('/auth/login', 'POST', {
            email: document.getElementById('login-email').value,
            password: document.getElementById('login-password').value
        });
        setSession(res.token, res.user);
        closeModal();
        showToast(`Welcome back, ${res.user.name}!`, 'success');
        if (res.user.role === 'admin') navigateTo('admin_section');
        else if (res.user.role === 'employer') navigateTo('provider_section');
        else navigateTo('seeker_section');
    } catch (err) {}
}

async function submitRegisterForm(e) {
    e.preventDefault();
    try {
        const res = await apiCall('/auth/register', 'POST', {
            name: document.getElementById('reg-name').value,
            email: document.getElementById('reg-email').value,
            password: document.getElementById('reg-password').value,
            title: document.getElementById('reg-title').value,
            location: document.getElementById('reg-location').value,
            role: 'seeker'
        });
        setSession(res.token, res.user);
        closeModal();
        showToast('Job Seeker account registered securely!', 'success');
        navigateTo('seeker_section');
    } catch (err) {}
}

function openChangePasswordModal() {
    if (!currentUser) return;
    openModal('Update Account Password', `
        <form onsubmit="submitChangePasswordForm(event)" class="space-y-4 text-xs">
            <div>
                <label class="font-bold text-[#334155] block mb-1">Current Password *</label>
                <input id="chg-current" type="password" required class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
            </div>
            <div>
                <label class="font-bold text-[#334155] block mb-1">New Password (8+ chars, letters & digits) *</label>
                <input id="chg-new" type="password" required minlength="8" class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
            </div>
            <div class="flex justify-end gap-2 pt-2">
                <button type="button" onclick="closeModal()" class="px-4 py-2 text-[#64748b] font-bold">Cancel</button>
                <button type="submit" class="px-5 py-2.5 rounded-xl bg-[#0284c7] hover:bg-[#0369a1] text-white font-bold">Update Password</button>
            </div>
        </form>
    `);
}

async function submitChangePasswordForm(e) {
    e.preventDefault();
    try {
        const res = await apiCall('/auth/change-password', 'POST', {
            currentPassword: document.getElementById('chg-current').value,
            newPassword: document.getElementById('chg-new').value
        });
        if (res.token) {
            setSession(res.token, currentUser);
        }
        closeModal();
        showToast('Password updated with PBKDF2-HMAC-SHA256!', 'success');
    } catch (err) {}
}

// ================= ROUTER =================

function navigateTo(section, param = null) {
    currentSection = section;
    if (param) selectedJobId = param;

    Object.keys(activeCharts).forEach(k => {
        if (activeCharts[k]) activeCharts[k].destroy();
    });
    activeCharts = {};
    updateSessionUI();

    switch (section) {
        case 'seeker_section': renderSeekerSection(); break;
        case 'job_details': renderJobDetailsView(selectedJobId); break;
        case 'provider_section': renderProviderSection(); break;
        case 'become_provider': renderBecomeProviderSection(); break;
        case 'admin_section': renderAdminSection(); break;
        default: renderSeekerSection(); break;
    }
}

function openSeekerSection(tab = 'explore') {
    seekerTab = tab;
    navigateTo('seeker_section');
}

function openProviderSection(tab = 'overview') {
    providerTab = tab;
    navigateTo('provider_section');
}

function openAdminSection(tab = 'users') {
    adminTab = tab;
    navigateTo('admin_section');
}

// =========================================================================
// SECTION 1: JOB SEEKER HUB (Consumer Marketplace + Card Feed + Stepper)
// =========================================================================

async function renderSeekerSection() {
    const container = document.getElementById('app-container');
    const isSeeker = currentUser && currentUser.role === 'seeker';

    container.innerHTML = `
        <div class="pb-16">
            <!-- Specialized Job Seeker Hero & Search Strip (Solid White & Light Blue) -->
            <section class="bg-white border-b border-[#e2e8f0] py-8">
                <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
                    <div class="flex flex-col lg:flex-row lg:items-center justify-between gap-6">
                        <div>
                            <span class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-[#e0f2fe] text-[#0369a1] text-[11px] font-extrabold uppercase tracking-wider border border-[#bae6fd] mb-2">
                                <i class="fa-solid fa-user-tie text-[#0284c7]"></i> Job Seeker Career Hub
                            </span>
                            <h1 class="text-2xl sm:text-3xl font-black text-[#0f172a] tracking-tight">
                                Find Your Next Career Opportunity
                            </h1>
                            <p class="text-xs sm:text-sm text-[#475569] mt-1 font-medium">
                                Search verified vacancies, bookmark favorites, upload resumes, and track interview stages in real time.
                            </p>
                        </div>

                        <!-- Quick Metrics -->
                        <div class="flex items-center gap-3 shrink-0">
                            <div class="px-4 py-2.5 rounded-2xl bg-[#f0f7ff] border border-[#bae6fd] text-center">
                                <span id="seeker-active-count" class="text-lg font-black text-[#0284c7] block leading-none">--</span>
                                <span class="text-[10px] font-bold text-[#0369a1] uppercase">Open Roles</span>
                            </div>
                            <div class="px-4 py-2.5 rounded-2xl bg-[#f0f7ff] border border-[#bae6fd] text-center">
                                <span id="seeker-companies-count" class="text-lg font-black text-[#0284c7] block leading-none">--</span>
                                <span class="text-[10px] font-bold text-[#0369a1] uppercase">Verified Companies</span>
                            </div>
                        </div>
                    </div>

                    <!-- Seeker Horizontal Sub-Navigation Pills -->
                    <div class="flex flex-wrap items-center gap-2 mt-6 pt-5 border-t border-[#f1f5f9]">
                        <button onclick="switchSeekerTab('explore')" class="px-4 py-2 rounded-xl text-xs font-bold transition flex items-center gap-2 ${seekerTab==='explore'?'bg-[#0284c7] text-white':'bg-[#f0f7ff] text-[#0369a1] border border-[#bae6fd] hover:bg-[#e0f2fe]'}">
                            <i class="fa-solid fa-compass"></i> Explore Jobs
                        </button>
                        ${isSeeker ? `
                            <button onclick="switchSeekerTab('applications')" class="px-4 py-2 rounded-xl text-xs font-bold transition flex items-center gap-2 ${seekerTab==='applications'?'bg-[#0284c7] text-white':'bg-[#f0f7ff] text-[#0369a1] border border-[#bae6fd] hover:bg-[#e0f2fe]'}">
                                <i class="fa-solid fa-route"></i> Application Tracker
                            </button>
                            <button onclick="switchSeekerTab('saved')" class="px-4 py-2 rounded-xl text-xs font-bold transition flex items-center gap-2 ${seekerTab==='saved'?'bg-[#0284c7] text-white':'bg-[#f0f7ff] text-[#0369a1] border border-[#bae6fd] hover:bg-[#e0f2fe]'}">
                                <i class="fa-solid fa-bookmark"></i> Saved Jobs
                            </button>
                            <button onclick="switchSeekerTab('messages')" class="px-4 py-2 rounded-xl text-xs font-bold transition flex items-center gap-2 ${seekerTab==='messages'?'bg-[#0284c7] text-white':'bg-[#f0f7ff] text-[#0369a1] border border-[#bae6fd] hover:bg-[#e0f2fe]'}">
                                <i class="fa-solid fa-envelope-open-text"></i> Recruiter Inbox
                            </button>
                            <button onclick="switchSeekerTab('profile')" class="px-4 py-2 rounded-xl text-xs font-bold transition flex items-center gap-2 ${seekerTab==='profile'?'bg-[#0284c7] text-white':'bg-[#f0f7ff] text-[#0369a1] border border-[#bae6fd] hover:bg-[#e0f2fe]'}">
                                <i class="fa-solid fa-id-card"></i> Profile & Resume Vault
                            </button>
                        ` : `
                            <button onclick="openAuthModal('login')" class="px-4 py-2 rounded-xl text-xs font-bold bg-white text-[#0284c7] border border-[#bae6fd] hover:bg-[#f0f7ff]">
                                <i class="fa-solid fa-right-to-bracket mr-1"></i> Sign in as Seeker to Track Applications & Resume
                            </button>
                        `}
                    </div>
                </div>
            </section>

            <!-- Seeker Tab Body -->
            <section class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 mt-8" id="seeker-section-body"></section>
        </div>
    `;

    try {
        const pubStats = await apiCall('/stats/public', 'GET', null, true);
        const countEl = document.getElementById('seeker-active-count');
        const compEl = document.getElementById('seeker-companies-count');
        if (countEl) countEl.innerText = pubStats.activeJobs;
        if (compEl) compEl.innerText = pubStats.companiesCount;
    } catch (ignored) {}

    if (seekerTab === 'explore') renderSeekerExplore();
    else if (seekerTab === 'applications') renderSeekerApplications();
    else if (seekerTab === 'saved') renderSeekerSavedJobs();
    else if (seekerTab === 'messages') renderSeekerInbox();
    else if (seekerTab === 'profile') renderSeekerProfile();
}

function switchSeekerTab(tab) {
    seekerTab = tab;
    renderSeekerSection();
}

async function renderSeekerExplore() {
    const body = document.getElementById('seeker-section-body');
    body.innerHTML = `
        <div class="grid grid-cols-1 lg:grid-cols-4 gap-6">
            <!-- Left Filter Panel (Solid White) -->
            <div class="lg:col-span-1 bg-white p-5 rounded-2xl border border-[#e2e8f0] h-fit space-y-4">
                <div class="flex items-center justify-between pb-3 border-b border-[#f1f5f9]">
                    <span class="font-extrabold text-xs uppercase tracking-wider text-[#0f172a]">
                        <i class="fa-solid fa-sliders text-[#0284c7] mr-1.5"></i> Smart Filters
                    </span>
                    <button onclick="resetSeekerFilters()" class="text-xs font-bold text-[#0284c7] hover:underline">Reset</button>
                </div>

                <div class="space-y-3 text-xs">
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Keyword / Skill</label>
                        <input id="f-search" oninput="filterAndRenderJobs()" type="text" placeholder="Java, React, Figma..." class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] font-medium focus:outline-none focus:border-[#0284c7]">
                    </div>
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Location</label>
                        <input id="f-location" oninput="filterAndRenderJobs()" type="text" placeholder="City or Remote" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] font-medium focus:outline-none focus:border-[#0284c7]">
                    </div>
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Category</label>
                        <select id="f-category" onchange="filterAndRenderJobs()" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] font-bold">
                            <option value="All">All Categories</option>
                            <option value="Software Engineering">Software Engineering</option>
                            <option value="UI/UX & Product Design">UI/UX & Product Design</option>
                            <option value="Data Science & AI">Data Science & AI</option>
                            <option value="DevOps & Cloud">DevOps & Cloud</option>
                            <option value="Product Management">Product Management</option>
                            <option value="Marketing & Sales">Marketing & Sales</option>
                        </select>
                    </div>
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Workplace Policy</label>
                        <select id="f-workplace" onchange="filterAndRenderJobs()" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] font-bold">
                            <option value="All">All Policies</option>
                            <option value="Remote">Remote</option>
                            <option value="Hybrid">Hybrid</option>
                            <option value="Onsite">Onsite</option>
                        </select>
                    </div>
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Minimum Salary: <span id="f-sal-label" class="text-[#0284c7]">Any</span></label>
                        <input id="f-salary" oninput="filterAndRenderJobs()" type="range" min="0" max="180000" step="10000" value="0" class="w-full accent-[#0284c7]">
                    </div>
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Sort By</label>
                        <select id="f-sort" onchange="filterAndRenderJobs()" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] font-bold">
                            <option value="newest">Most Recent</option>
                            <option value="salary">Highest Salary</option>
                            <option value="views">Most Popular</option>
                        </select>
                    </div>
                </div>
            </div>

            <!-- Right 2-Column Card Feed -->
            <div class="lg:col-span-3">
                <div id="seeker-jobs-grid" class="grid grid-cols-1 md:grid-cols-2 gap-5">
                    <div class="col-span-2 p-12 text-center text-xs text-[#64748b]">Loading verified jobs...</div>
                </div>
            </div>
        </div>
    `;

    try {
        allJobsCache = await apiCall('/jobs');
        if (currentUser && currentUser.role === 'seeker') {
            const saved = await apiCall('/saved-jobs', 'GET', null, true);
            savedJobIds = new Set(saved.map(j => j.id));
        }
        filterAndRenderJobs();
    } catch (ignored) {}
}

function resetSeekerFilters() {
    document.getElementById('f-search').value = '';
    document.getElementById('f-location').value = '';
    document.getElementById('f-category').value = 'All';
    document.getElementById('f-workplace').value = 'All';
    document.getElementById('f-salary').value = 0;
    document.getElementById('f-sort').value = 'newest';
    filterAndRenderJobs();
}

function filterAndRenderJobs() {
    const q = (document.getElementById('f-search')?.value || '').toLowerCase();
    const loc = (document.getElementById('f-location')?.value || '').toLowerCase();
    const cat = document.getElementById('f-category')?.value || 'All';
    const wp = document.getElementById('f-workplace')?.value || 'All';
    const minSal = Number(document.getElementById('f-salary')?.value || 0);
    const sortBy = document.getElementById('f-sort')?.value || 'newest';

    const salLabel = document.getElementById('f-sal-label');
    if (salLabel) salLabel.innerText = minSal === 0 ? 'Any' : `$${minSal / 1000}k+`;

    let list = allJobsCache.filter(j => {
        if (q && !(
            (j.title || '').toLowerCase().includes(q) ||
            (j.companyName || '').toLowerCase().includes(q) ||
            (j.description || '').toLowerCase().includes(q) ||
            (j.skills || []).some(s => s.toLowerCase().includes(q))
        )) return false;
        if (loc && !(j.location || '').toLowerCase().includes(loc)) return false;
        if (cat !== 'All' && j.category !== cat) return false;
        if (wp !== 'All' && j.workplaceType !== wp) return false;
        if (minSal > 0 && Math.max(j.salaryMin || 0, j.salaryMax || 0) < minSal) return false;
        return true;
    });

    if (sortBy === 'salary') list.sort((a, b) => (b.salaryMax || 0) - (a.salaryMax || 0));
    else if (sortBy === 'views') list.sort((a, b) => (b.viewsCount || 0) - (a.viewsCount || 0));
    else list.sort((a, b) => String(b.createdAt || '').localeCompare(String(a.createdAt || '')));

    const grid = document.getElementById('seeker-jobs-grid');
    if (!grid) return;

    if (list.length === 0) {
        grid.innerHTML = `
            <div class="col-span-2 bg-white rounded-2xl border border-[#e2e8f0] p-12 text-center">
                <i class="fa-solid fa-magnifying-glass text-3xl text-[#94a3b8] mb-3"></i>
                <h3 class="font-extrabold text-sm text-[#0f172a]">No matching positions found</h3>
                <p class="text-xs text-[#64748b] mt-1">Adjust your filters or search keyword to explore more roles.</p>
            </div>
        `;
        return;
    }

    grid.innerHTML = list.map(j => `
        <div onclick="navigateTo('job_details', '${escapeHtml(j.id)}')" class="bg-white rounded-2xl border border-[#e2e8f0] hover:border-[#38bdf8] p-5 flex flex-col justify-between cursor-pointer transition group">
            <div>
                <div class="flex items-start justify-between gap-3 mb-3">
                    <div class="flex items-center gap-3">
                        <img src="${escapeHtml(j.companyLogo || 'https://images.unsplash.com/photo-1542744094-3a31f272c490?auto=format&fit=crop&w=100&q=80')}" class="w-11 h-11 rounded-xl object-cover border border-[#e2e8f0]">
                        <div>
                            <span class="text-[11px] font-bold text-[#64748b]">${escapeHtml(j.companyName)}</span>
                            <h3 class="text-sm font-extrabold text-[#0f172a] group-hover:text-[#0284c7] line-clamp-1">${escapeHtml(j.title)}</h3>
                        </div>
                    </div>
                    <button onclick="toggleSaveJob('${escapeHtml(j.id)}', event)" class="p-2 rounded-xl border border-[#e2e8f0] bg-[#f8fafc] text-[#64748b] hover:text-[#0284c7]" title="Bookmark job">
                        <i class="fa-${savedJobIds.has(j.id) ? 'solid text-[#0284c7]' : 'regular'} fa-bookmark"></i>
                    </button>
                </div>

                <p class="text-xs text-[#475569] line-clamp-2 mb-3 leading-relaxed">${escapeHtml(j.description)}</p>

                <div class="flex flex-wrap gap-1.5 mb-4">
                    <span class="px-2 py-0.5 rounded-lg bg-[#e0f2fe] text-[#0369a1] text-[11px] font-bold border border-[#bae6fd]">${escapeHtml(j.workplaceType)}</span>
                    <span class="px-2 py-0.5 rounded-lg bg-[#f0f7ff] text-[#0284c7] text-[11px] font-bold border border-[#bae6fd]">${escapeHtml(j.jobType)}</span>
                    ${(j.skills || []).slice(0, 3).map(s => `<span class="px-2 py-0.5 rounded-lg bg-[#f8fafc] text-[#475569] text-[11px] font-semibold border border-[#e2e8f0]">${escapeHtml(s)}</span>`).join('')}
                </div>
            </div>

            <div class="pt-3 border-t border-[#f1f5f9] flex items-center justify-between text-xs">
                <div>
                    <span class="font-extrabold text-[#0f172a] block">$${Math.round((j.salaryMin || 0) / 1000)}k - $${Math.round((j.salaryMax || 0) / 1000)}k / yr</span>
                    <span class="text-[11px] text-[#64748b]">${escapeHtml(j.location)}</span>
                </div>
                <span class="px-3.5 py-2 rounded-xl bg-[#0284c7] group-hover:bg-[#0369a1] text-white font-bold text-xs">View & Apply</span>
            </div>
        </div>
    `).join('');
}

async function toggleSaveJob(jobId, e) {
    if (e) e.stopPropagation();
    if (!currentUser || currentUser.role !== 'seeker') {
        showToast('Please sign in as a Job Seeker to bookmark positions.', 'info');
        return;
    }
    try {
        const res = await apiCall('/saved-jobs/toggle', 'POST', { jobId });
        if (res.saved) {
            savedJobIds.add(jobId);
            showToast('Saved to your bookmarks', 'success');
        } else {
            savedJobIds.delete(jobId);
            showToast('Removed from bookmarks', 'info');
        }
        if (seekerTab === 'saved') renderSeekerSavedJobs();
        else filterAndRenderJobs();
    } catch (ignored) {}
}

async function renderJobDetailsView(id) {
    const container = document.getElementById('app-container');
    container.innerHTML = `<div class="max-w-4xl mx-auto px-4 py-16 text-center text-xs text-[#64748b]">Loading vacancy details...</div>`;
    try {
        const job = await apiCall(`/jobs/${id}`);
        let existingApp = null;
        if (currentUser && currentUser.role === 'seeker') {
            const apps = await apiCall(`/applications?jobId=${encodeURIComponent(job.id)}`, 'GET', null, true);
            if (apps.length > 0) existingApp = apps[0];
        }

        container.innerHTML = `
            <div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
                <button onclick="navigateTo('seeker_section')" class="text-xs font-bold text-[#0284c7] hover:underline flex items-center gap-1.5">
                    <i class="fa-solid fa-arrow-left"></i> Back to Job Seeker Hub
                </button>

                <div class="bg-white rounded-3xl border border-[#bae6fd] p-6 sm:p-8 flex flex-col md:flex-row md:items-center justify-between gap-6">
                    <div class="flex items-start gap-4">
                        <img src="${escapeHtml(job.companyLogo || 'https://images.unsplash.com/photo-1542744094-3a31f272c490?auto=format&fit=crop&w=120&q=80')}" class="w-16 h-16 rounded-2xl object-cover border border-[#e2e8f0]">
                        <div>
                            <span class="text-xs font-extrabold text-[#0369a1] uppercase">${escapeHtml(job.companyName)}</span>
                            <h1 class="text-2xl sm:text-3xl font-black text-[#0f172a]">${escapeHtml(job.title)}</h1>
                            <div class="flex flex-wrap items-center gap-3 mt-2 text-xs text-[#475569] font-bold">
                                <span><i class="fa-solid fa-location-dot text-[#0284c7] mr-1"></i> ${escapeHtml(job.location)}</span>
                                <span>•</span>
                                <span><i class="fa-solid fa-briefcase text-[#0284c7] mr-1"></i> ${escapeHtml(job.jobType)} (${escapeHtml(job.workplaceType)})</span>
                                <span>•</span>
                                <span class="text-[#0284c7] font-extrabold">$${Math.round(job.salaryMin/1000)}k - $${Math.round(job.salaryMax/1000)}k / yr</span>
                            </div>
                        </div>
                    </div>

                    <div class="flex items-center gap-3 shrink-0">
                        ${existingApp ? `
                            <div class="px-5 py-3 rounded-2xl bg-[#f0fdf4] text-[#166534] border border-[#bbf7d0] text-xs font-extrabold flex items-center gap-2">
                                <i class="fa-solid fa-circle-check"></i> Applied (${escapeHtml(existingApp.status.replace('_', ' '))})
                            </div>
                        ` : `
                            <button onclick="openApplyModal('${escapeHtml(job.id)}', '${escapeHtml(job.title)}', '${escapeHtml(job.companyName)}')" class="px-6 py-3 rounded-2xl bg-[#0284c7] hover:bg-[#0369a1] text-white text-xs font-extrabold flex items-center gap-2">
                                <i class="fa-solid fa-paper-plane"></i> Apply Now
                            </button>
                        `}
                    </div>
                </div>

                <div class="grid grid-cols-1 lg:grid-cols-3 gap-6">
                    <div class="lg:col-span-2 space-y-6">
                        <div class="bg-white rounded-2xl border border-[#e2e8f0] p-6 space-y-3">
                            <h2 class="text-sm font-extrabold text-[#0f172a] border-b border-[#f1f5f9] pb-2">Position Description</h2>
                            <p class="text-xs text-[#475569] leading-relaxed whitespace-pre-line">${escapeHtml(job.description)}</p>
                        </div>

                        ${(job.requirements && job.requirements.length) ? `
                            <div class="bg-white rounded-2xl border border-[#e2e8f0] p-6 space-y-3">
                                <h2 class="text-sm font-extrabold text-[#0f172a] border-b border-[#f1f5f9] pb-2">Requirements & Qualifications</h2>
                                <ul class="space-y-2 text-xs text-[#475569]">
                                    ${job.requirements.map(r => `<li class="flex items-start gap-2"><i class="fa-solid fa-check text-[#0284c7] mt-0.5"></i> <span>${escapeHtml(r)}</span></li>`).join('')}
                                </ul>
                            </div>
                        ` : ''}

                        ${(job.benefits && job.benefits.length) ? `
                            <div class="bg-white rounded-2xl border border-[#e2e8f0] p-6 space-y-3">
                                <h2 class="text-sm font-extrabold text-[#0f172a] border-b border-[#f1f5f9] pb-2">Benefits & Perks</h2>
                                <ul class="space-y-2 text-xs text-[#475569]">
                                    ${job.benefits.map(b => `<li class="flex items-start gap-2"><i class="fa-solid fa-gift text-[#0284c7] mt-0.5"></i> <span>${escapeHtml(b)}</span></li>`).join('')}
                                </ul>
                            </div>
                        ` : ''}
                    </div>

                    <div class="space-y-4">
                        <div class="bg-white rounded-2xl border border-[#e2e8f0] p-6 space-y-3 text-xs">
                            <h3 class="font-extrabold text-[#0f172a] border-b border-[#f1f5f9] pb-2">Role Metadata</h3>
                            <div class="flex justify-between py-1"><span class="text-[#64748b]">Category</span><span class="font-bold">${escapeHtml(job.category)}</span></div>
                            <div class="flex justify-between py-1"><span class="text-[#64748b]">Experience</span><span class="font-bold">${escapeHtml(job.experienceLevel)}</span></div>
                            <div class="flex justify-between py-1"><span class="text-[#64748b]">Deadline</span><span class="font-bold">${escapeHtml(job.deadline || 'Open')}</span></div>
                            <div class="flex justify-between py-1"><span class="text-[#64748b]">Views</span><span class="font-bold text-[#0284c7]">${job.viewsCount || 0}</span></div>
                        </div>

                        <div class="bg-[#f0f7ff] rounded-2xl border border-[#bae6fd] p-6 space-y-2 text-xs">
                            <h4 class="font-extrabold text-[#0369a1]">Required Skills</h4>
                            <div class="flex flex-wrap gap-1.5">
                                ${(job.skills || []).map(s => `<span class="px-2.5 py-1 rounded-lg bg-white text-[#0284c7] font-bold border border-[#bae6fd]">${escapeHtml(s)}</span>`).join('')}
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        `;
    } catch (ignored) {}
}

function openApplyModal(jobId, jobTitle, companyName) {
    if (!currentUser || currentUser.role !== 'seeker') {
        showToast('Please sign in as a Job Seeker to apply for jobs.', 'error');
        openAuthModal('login');
        return;
    }

    openModal(`Apply: ${jobTitle}`, `
        <form onsubmit="submitSeekerApplication(event, '${escapeHtml(jobId)}')" class="space-y-4 text-xs">
            <div class="p-3 bg-[#e0f2fe] rounded-xl text-[#0369a1] font-bold border border-[#bae6fd]">
                ${escapeHtml(jobTitle)} — ${escapeHtml(companyName)}
            </div>
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Full Name *</label>
                    <input id="apply-name" type="text" required value="${escapeHtml(currentUser.name)}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Email *</label>
                    <input id="apply-email" type="email" required value="${escapeHtml(currentUser.email)}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                </div>
            </div>
            <div>
                <label class="font-bold text-[#334155] block mb-1">Resume / CV (Upload PDF/DOCX or keep profile resume)</label>
                <div class="p-3 bg-[#f0f7ff] border border-dashed border-[#bae6fd] rounded-xl space-y-2">
                    <div class="flex items-center justify-between gap-2">
                        <span id="apply-resume-label" class="font-bold text-[#0369a1]">${escapeHtml(currentUser.resumeFileName || 'Profile_Resume.pdf')}</span>
                        <label class="px-3 py-1.5 rounded-lg bg-[#0284c7] text-white font-bold cursor-pointer hover:bg-[#0369a1]">
                            Upload File
                            <input type="file" accept=".pdf,.doc,.docx" onchange="handleResumeFileSelect(event, 'apply-resume-label')" class="hidden">
                        </label>
                    </div>
                </div>
            </div>
            <div>
                <label class="font-bold text-[#334155] block mb-1">Cover Note</label>
                <textarea id="apply-cover" rows="3" required placeholder="Highlight your relevant experience for this role..." class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]"></textarea>
            </div>
            <div class="flex justify-end gap-2 pt-2 border-t border-[#f1f5f9]">
                <button type="button" onclick="closeModal()" class="px-4 py-2 font-bold text-[#64748b]">Cancel</button>
                <button type="submit" class="px-6 py-2.5 rounded-xl bg-[#0284c7] hover:bg-[#0369a1] text-white font-bold">Submit Application</button>
            </div>
        </form>
    `);
}

async function handleResumeFileSelect(event, labelId) {
    const file = event.target.files[0];
    if (!file) return;

    const reader = new FileReader();
    reader.onload = async () => {
        try {
            const base64 = reader.result;
            const res = await apiCall('/upload-resume', 'POST', {
                fileName: file.name,
                contentBase64: base64
            });
            currentUser.resumeFileName = res.fileName;
            currentUser.resumeUrl = res.fileUrl;
            const lbl = document.getElementById(labelId);
            if (lbl) lbl.innerText = res.fileName;
            showToast(`Validated & uploaded ${res.fileName}`, 'success');
        } catch (ignored) {}
    };
    reader.readAsDataURL(file);
}

async function submitSeekerApplication(e, jobId) {
    e.preventDefault();
    try {
        await apiCall('/applications', 'POST', {
            jobId,
            applicantName: document.getElementById('apply-name').value,
            applicantEmail: document.getElementById('apply-email').value,
            resumeFileName: currentUser.resumeFileName || 'Resume.pdf',
            resumeUrl: currentUser.resumeUrl || '/uploads/sample_resume_john.pdf',
            coverLetter: document.getElementById('apply-cover').value
        });
        closeModal();
        showToast('Application submitted successfully!', 'success');
        openSeekerSection('applications');
    } catch (ignored) {}
}

async function renderSeekerApplications() {
    const body = document.getElementById('seeker-section-body');
    const apps = await apiCall('/applications');

    if (apps.length === 0) {
        body.innerHTML = `
            <div class="bg-white rounded-2xl border border-[#e2e8f0] p-12 text-center">
                <i class="fa-solid fa-file-lines text-4xl text-[#94a3b8] mb-3"></i>
                <h3 class="font-extrabold text-sm text-[#0f172a]">No applications submitted yet</h3>
                <button onclick="switchSeekerTab('explore')" class="mt-4 px-5 py-2.5 rounded-xl bg-[#0284c7] text-white text-xs font-bold">Browse Open Jobs</button>
            </div>
        `;
        return;
    }

    const stages = ['submitted', 'under_review', 'shortlisted', 'interview_scheduled', 'offered'];
    const labels = ['1. Applied', '2. Under Review', '3. Shortlisted', '4. Interview', '5. Offer / Decision'];

    body.innerHTML = `
        <div class="space-y-4">
            ${apps.map(a => {
                const idx = stages.indexOf(a.status);
                const isRejected = a.status === 'rejected';
                const stageIdx = isRejected ? 4 : (a.status === 'hired' ? 4 : Math.max(0, idx));
                return `
                    <div class="bg-white rounded-2xl border border-[#e2e8f0] p-6 space-y-4">
                        <div class="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                            <div>
                                <h3 class="text-base font-extrabold text-[#0f172a]">${escapeHtml(a.jobTitle)}</h3>
                                <p class="text-xs text-[#64748b] font-semibold">${escapeHtml(a.companyName)} • Applied ${new Date(a.appliedAt).toLocaleDateString()}</p>
                            </div>
                            <div class="flex items-center gap-2">
                                <a href="${authResumeUrl(a.resumeUrl)}" target="_blank" class="px-3 py-1.5 rounded-lg bg-[#f0f7ff] border border-[#bae6fd] text-[#0284c7] text-xs font-bold">
                                    <i class="fa-solid fa-file-pdf mr-1"></i> ${escapeHtml(a.resumeFileName || 'Resume')}
                                </a>
                                <span class="px-3 py-1 rounded-full text-xs font-extrabold uppercase ${isRejected ? 'bg-[#fef2f2] text-[#991b1b] border border-[#fecaca]' : 'bg-[#e0f2fe] text-[#0369a1] border border-[#bae6fd]'}">
                                    ${escapeHtml(a.status.replace('_', ' '))}
                                </span>
                            </div>
                        </div>

                        <div class="p-4 rounded-xl bg-[#f0f7ff] border border-[#bae6fd]">
                            <div class="grid grid-cols-5 gap-2 text-center text-[11px] font-bold">
                                ${labels.map((lbl, i) => {
                                    const active = i <= stageIdx;
                                    const cls = (isRejected && i === 4)
                                        ? 'bg-[#dc2626] text-white'
                                        : (active ? 'bg-[#0284c7] text-white' : 'bg-white text-[#64748b] border border-[#bae6fd]');
                                    return `<div class="p-2 rounded-lg ${cls}">${i === 4 && isRejected ? '5. Not Selected' : lbl}</div>`;
                                }).join('')}
                            </div>
                        </div>

                        ${(a.statusHistory && a.statusHistory.length) ? `
                            <div class="space-y-1.5 text-xs">
                                <span class="font-bold text-[#64748b] uppercase text-[10px]">Status History</span>
                                ${a.statusHistory.map(h => `
                                    <div class="flex items-center justify-between px-3 py-2 rounded-lg bg-[#f8fafc] border border-[#e2e8f0]">
                                        <span><strong class="capitalize text-[#0f172a]">${escapeHtml(h.status.replace('_', ' '))}:</strong> <span class="text-[#475569]">${escapeHtml(h.note)}</span></span>
                                        <span class="text-[10px] text-[#64748b]">${new Date(h.date).toLocaleDateString()}</span>
                                    </div>
                                `).join('')}
                            </div>
                        ` : ''}
                    </div>
                `;
            }).join('')}
        </div>
    `;
}

async function renderSeekerSavedJobs() {
    const body = document.getElementById('seeker-section-body');
    const saved = await apiCall('/saved-jobs');
    if (saved.length === 0) {
        body.innerHTML = `<div class="bg-white rounded-2xl border border-[#e2e8f0] p-12 text-center text-xs text-[#64748b]">No bookmarked jobs yet.</div>`;
        return;
    }
    body.innerHTML = `
        <div class="grid grid-cols-1 md:grid-cols-2 gap-5">
            ${saved.map(j => `
                <div class="bg-white rounded-2xl border border-[#e2e8f0] p-5 flex flex-col justify-between space-y-4">
                    <div>
                        <div class="flex justify-between items-start">
                            <div>
                                <span class="text-xs font-bold text-[#64748b]">${escapeHtml(j.companyName)}</span>
                                <h3 class="text-base font-extrabold text-[#0f172a]">${escapeHtml(j.title)}</h3>
                            </div>
                            <button onclick="toggleSaveJob('${escapeHtml(j.id)}', event)" class="text-rose-600 text-xs font-bold">Remove</button>
                        </div>
                        <p class="text-xs text-[#475569] mt-2 line-clamp-2">${escapeHtml(j.description)}</p>
                    </div>
                    <div class="flex justify-between items-center pt-3 border-t border-[#f1f5f9] text-xs">
                        <span class="font-extrabold">$${Math.round(j.salaryMin/1000)}k - $${Math.round(j.salaryMax/1000)}k</span>
                        <button onclick="navigateTo('job_details', '${escapeHtml(j.id)}')" class="px-4 py-1.5 rounded-xl bg-[#0284c7] text-white font-bold">View & Apply</button>
                    </div>
                </div>
            `).join('')}
        </div>
    `;
}

async function renderSeekerInbox() {
    const body = document.getElementById('seeker-section-body');
    const msgs = await apiCall('/messages');

    // Group by counterpart
    const contacts = new Map();
    msgs.forEach(m => {
        const otherId = m.senderId === currentUser.id ? m.recipientId : m.senderId;
        const otherName = m.senderId === currentUser.id ? m.recipientName : m.senderName;
        if (!contacts.has(otherId)) {
            contacts.set(otherId, { id: otherId, name: otherName, jobId: m.jobId, jobTitle: m.jobTitle, messages: [] });
        }
        contacts.get(otherId).messages.push(m);
    });

    if (contacts.size === 0) {
        body.innerHTML = `<div class="bg-white rounded-2xl border border-[#e2e8f0] p-12 text-center text-xs text-[#64748b]">No recruiter messages yet.</div>`;
        return;
    }

    const first = Array.from(contacts.values())[0];
    body.innerHTML = `
        <div class="bg-white rounded-2xl border border-[#e2e8f0] overflow-hidden grid grid-cols-1 md:grid-cols-3 min-h-[420px]">
            <div class="md:col-span-1 border-r border-[#e2e8f0] bg-[#f8fafc] p-4 space-y-2">
                <h3 class="text-xs font-extrabold uppercase text-[#475569] px-2">Recruiter Threads</h3>
                ${Array.from(contacts.values()).map(c => `
                    <div class="p-3 rounded-xl bg-[#e0f2fe] border border-[#bae6fd] text-xs">
                        <div class="font-extrabold text-[#0c4a6e]">${escapeHtml(c.name)}</div>
                        <div class="text-[11px] text-[#0369a1] truncate">${escapeHtml(c.jobTitle)}</div>
                    </div>
                `).join('')}
            </div>
            <div class="md:col-span-2 flex flex-col justify-between p-5">
                <div class="space-y-3 overflow-y-auto max-h-72 pb-4">
                    ${first.messages.map(m => `
                        <div class="flex flex-col ${m.senderId === currentUser.id ? 'items-end' : 'items-start'}">
                            <div class="max-w-md px-4 py-2.5 rounded-2xl text-xs ${m.senderId === currentUser.id ? 'bg-[#0284c7] text-white' : 'bg-[#f0f7ff] text-[#0f172a] border border-[#bae6fd]'}">
                                ${escapeHtml(m.message)}
                            </div>
                            <span class="text-[10px] text-[#64748b] mt-1">${new Date(m.createdAt).toLocaleTimeString()}</span>
                        </div>
                    `).join('')}
                </div>
                <form onsubmit="sendQuickReply(event, '${escapeHtml(first.id)}', '${escapeHtml(first.jobId)}', '${escapeHtml(first.jobTitle)}', 'seeker')" class="flex gap-2 pt-3 border-t border-[#f1f5f9]">
                    <input id="quick-reply-text" type="text" required placeholder="Reply to recruiter..." class="flex-1 px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] text-xs">
                    <button type="submit" class="px-5 py-2 rounded-xl bg-[#0284c7] text-white text-xs font-bold">Send</button>
                </form>
            </div>
        </div>
    `;
}

async function sendQuickReply(e, recipientId, jobId, jobTitle, mode) {
    e.preventDefault();
    const input = document.getElementById('quick-reply-text');
    if (!input || !input.value.trim()) return;
    await apiCall('/messages', 'POST', { recipientId, jobId, jobTitle, message: input.value.trim() });
    showToast('Message delivered!', 'success');
    if (mode === 'seeker') renderSeekerInbox();
    else renderProviderMessenger();
}

function renderSeekerProfile() {
    const body = document.getElementById('seeker-section-body');
    body.innerHTML = `
        <form onsubmit="saveSeekerProfileForm(event)" class="bg-white rounded-2xl border border-[#e2e8f0] p-6 sm:p-8 space-y-5 text-xs">
            <div class="border-b border-[#f1f5f9] pb-3">
                <h2 class="text-base font-extrabold text-[#0f172a]">Candidate Profile & Resume Vault</h2>
                <p class="text-[#64748b] mt-0.5">Maintain your skills and validated resume document for 1-click applications.</p>
            </div>

            <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Full Name</label>
                    <input id="sp-name" type="text" required value="${escapeHtml(currentUser.name)}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Professional Title</label>
                    <input id="sp-title" type="text" value="${escapeHtml(currentUser.title || '')}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Location</label>
                    <input id="sp-loc" type="text" value="${escapeHtml(currentUser.location || '')}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Years of Experience</label>
                    <input id="sp-exp" type="number" min="0" max="50" value="${currentUser.experienceYears || 0}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                </div>
            </div>

            <div>
                <label class="font-bold text-[#334155] block mb-1">Skills (comma separated)</label>
                <input id="sp-skills" type="text" value="${escapeHtml((currentUser.skills || []).join(', '))}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
            </div>

            <div>
                <label class="font-bold text-[#334155] block mb-1">Professional Summary</label>
                <textarea id="sp-bio" rows="3" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">${escapeHtml(currentUser.bio || '')}</textarea>
            </div>

            <div class="p-4 rounded-xl bg-[#f0f7ff] border border-[#bae6fd] flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div>
                    <span class="font-extrabold text-[#0c4a6e] block">Active Resume File</span>
                    <span id="sp-resume-lbl" class="text-[#0284c7] font-bold">${escapeHtml(currentUser.resumeFileName || 'No resume uploaded')}</span>
                </div>
                <div class="flex items-center gap-2">
                    ${currentUser.resumeUrl ? `<a href="${authResumeUrl(currentUser.resumeUrl)}" target="_blank" class="px-3 py-2 rounded-xl bg-white border border-[#bae6fd] text-[#0284c7] font-bold">Preview</a>` : ''}
                    <label class="px-4 py-2 rounded-xl bg-[#0284c7] text-white font-bold cursor-pointer hover:bg-[#0369a1]">
                        Upload PDF / DOCX
                        <input type="file" accept=".pdf,.doc,.docx" onchange="handleResumeFileSelect(event, 'sp-resume-lbl')" class="hidden">
                    </label>
                </div>
            </div>

            <div class="flex justify-end">
                <button type="submit" class="px-6 py-2.5 rounded-xl bg-[#0284c7] hover:bg-[#0369a1] text-white font-bold">Save Profile</button>
            </div>
        </form>
    `;
}

async function saveSeekerProfileForm(e) {
    e.preventDefault();
    const updated = await apiCall(`/users/${currentUser.id}`, 'PUT', {
        name: document.getElementById('sp-name').value,
        title: document.getElementById('sp-title').value,
        location: document.getElementById('sp-loc').value,
        experienceYears: Number(document.getElementById('sp-exp').value),
        skills: document.getElementById('sp-skills').value,
        bio: document.getElementById('sp-bio').value
    });
    currentUser = updated;
    updateSessionUI();
    showToast('Profile saved!', 'success');
}

// =========================================================================
// SECTION 2: JOB PROVIDER CONSOLE (Distinct Left-Rail B2B Command Center)
// =========================================================================

async function renderProviderSection() {
    const container = document.getElementById('app-container');

    if (!currentUser || (currentUser.role !== 'employer' && currentUser.role !== 'admin')) {
        container.innerHTML = `
            <div class="max-w-3xl mx-auto px-4 py-16">
                <div class="bg-white rounded-3xl border border-[#bae6fd] p-8 sm:p-10 text-center space-y-5">
                    <div class="w-16 h-16 rounded-2xl bg-[#e0f2fe] text-[#0284c7] flex items-center justify-center mx-auto text-2xl border border-[#bae6fd]">
                        <i class="fa-solid fa-building-lock"></i>
                    </div>
                    <h1 class="text-2xl font-black text-[#0f172a]">Job Provider Command Center</h1>
                    <p class="text-xs sm:text-sm text-[#475569] max-w-lg mx-auto leading-relaxed">
                        This specialized B2B hiring workspace is reserved for verified <strong>Job Providers (Employers)</strong>. Sign in with an employer account or submit an application to become a verified Job Provider.
                    </p>
                    <div class="flex flex-wrap items-center justify-center gap-3 pt-2">
                        <button onclick="openAuthModal('login')" class="px-5 py-2.5 rounded-xl bg-white border border-[#bae6fd] text-[#0284c7] font-bold text-xs hover:bg-[#f0f7ff]">
                            Sign In as Employer
                        </button>
                        <button onclick="loginDemoUser('employer1')" class="px-5 py-2.5 rounded-xl bg-[#f0f7ff] border border-[#bae6fd] text-[#0369a1] font-bold text-xs hover:bg-[#e0f2fe]">
                            Demo: TechCorp Provider
                        </button>
                        <button onclick="navigateTo('become_provider')" class="px-5 py-2.5 rounded-xl bg-[#0284c7] hover:bg-[#0369a1] text-white font-bold text-xs">
                            Apply to Become a Job Provider
                        </button>
                    </div>
                </div>
            </div>
        `;
        return;
    }

    // Distinct Two-Column Enterprise Command Console Layout (Left Vertical Command Rail + Right Operational Canvas)
    container.innerHTML = `
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-6">
            <div class="bg-white rounded-3xl border border-[#bae6fd] overflow-hidden flex flex-col lg:flex-row min-h-[680px]">
                <!-- LEFT VERTICAL COMMAND RAIL (Distinct from Seeker Top-Nav Marketplace!) -->
                <aside class="lg:w-64 provider-rail p-5 flex flex-col justify-between shrink-0">
                    <div class="space-y-6">
                        <div class="pb-4 border-b border-[#bae6fd]">
                            <span class="text-[10px] font-extrabold uppercase tracking-widest text-[#0369a1] block mb-1">Provider Workspace</span>
                            <h2 class="text-base font-black text-[#0c4a6e] truncate">${escapeHtml(currentUser.companyName || currentUser.name)}</h2>
                            <span class="inline-block mt-1 px-2 py-0.5 rounded bg-white text-[#0284c7] border border-[#bae6fd] text-[10px] font-extrabold uppercase">Verified Employer</span>
                        </div>

                        <nav class="space-y-1.5 text-xs font-bold">
                            <button onclick="switchProviderTab('overview')" class="w-full text-left px-3.5 py-2.5 rounded-xl flex items-center gap-2.5 transition ${providerTab==='overview'?'bg-[#0284c7] text-white':'text-[#0369a1] hover:bg-white'}">
                                <i class="fa-solid fa-chart-simple w-4"></i> <span>Command Overview</span>
                            </button>
                            <button onclick="switchProviderTab('jobs')" class="w-full text-left px-3.5 py-2.5 rounded-xl flex items-center gap-2.5 transition ${providerTab==='jobs'?'bg-[#0284c7] text-white':'text-[#0369a1] hover:bg-white'}">
                                <i class="fa-solid fa-table-list w-4"></i> <span>Vacancy Operations</span>
                            </button>
                            <button onclick="switchProviderTab('applicants')" class="w-full text-left px-3.5 py-2.5 rounded-xl flex items-center gap-2.5 transition ${providerTab==='applicants'?'bg-[#0284c7] text-white':'text-[#0369a1] hover:bg-white'}">
                                <i class="fa-solid fa-users-viewfinder w-4"></i> <span>Candidate Workbench</span>
                            </button>
                            <button onclick="switchProviderTab('messenger')" class="w-full text-left px-3.5 py-2.5 rounded-xl flex items-center gap-2.5 transition ${providerTab==='messenger'?'bg-[#0284c7] text-white':'text-[#0369a1] hover:bg-white'}">
                                <i class="fa-solid fa-comments w-4"></i> <span>Candidate Messenger</span>
                            </button>
                            <button onclick="startNewJobPost()" class="w-full text-left px-3.5 py-2.5 rounded-xl flex items-center gap-2.5 transition ${providerTab==='post_job'?'bg-[#0284c7] text-white':'text-[#0369a1] hover:bg-white'}">
                                <i class="fa-solid fa-circle-plus w-4"></i> <span>Post Vacancy Studio</span>
                            </button>
                        </nav>
                    </div>

                    <div class="pt-6 border-t border-[#bae6fd] text-[11px] text-[#0369a1] font-semibold">
                        <div><i class="fa-solid fa-shield-check mr-1"></i> RBAC Isolated Data</div>
                        <div class="text-[#64748b] mt-0.5">Logged in: ${escapeHtml(currentUser.name)}</div>
                    </div>
                </aside>

                <!-- RIGHT OPERATIONAL CANVAS -->
                <div class="flex-1 p-6 sm:p-8 bg-white overflow-x-auto" id="provider-canvas">
                    <div class="text-xs text-[#64748b]">Loading Provider Command Center...</div>
                </div>
            </div>
        </div>
    `;

    if (providerTab === 'overview') renderProviderOverview();
    else if (providerTab === 'jobs') renderProviderJobsTable();
    else if (providerTab === 'applicants') renderProviderApplicantWorkbench();
    else if (providerTab === 'messenger') renderProviderMessenger();
    else if (providerTab === 'post_job') renderProviderPostJobStudio();
}

function switchProviderTab(tab) {
    providerTab = tab;
    renderProviderSection();
}

function startNewJobPost() {
    editingJobData = null;
    switchProviderTab('post_job');
}

async function renderProviderOverview() {
    const canvas = document.getElementById('provider-canvas');
    const stats = await apiCall(`/stats/employer/${currentUser.id}`);

    canvas.innerHTML = `
        <div class="space-y-6">
            <div class="flex items-center justify-between border-b border-[#f1f5f9] pb-4">
                <div>
                    <h1 class="text-xl font-black text-[#0f172a]">Hiring Command Overview</h1>
                    <p class="text-xs text-[#64748b]">Real-time applicant pipeline and vacancy conversion metrics</p>
                </div>
                <button onclick="startNewJobPost()" class="px-4 py-2 rounded-xl bg-[#0284c7] text-white text-xs font-bold hover:bg-[#0369a1]">
                    + Publish Vacancy
                </button>
            </div>

            <!-- KPI Strip -->
            <div class="grid grid-cols-2 lg:grid-cols-4 gap-4">
                <div class="p-4 rounded-2xl bg-[#f0f7ff] border-l-4 border-[#0284c7] border border-[#bae6fd]">
                    <span class="text-[11px] font-bold text-[#0369a1] uppercase">Total Postings</span>
                    <p class="text-2xl font-black text-[#0c4a6e] mt-1">${stats.totalJobs}</p>
                    <span class="text-[10px] text-[#64748b] font-semibold">${stats.activeJobs} Active • ${stats.pendingJobs} Pending</span>
                </div>
                <div class="p-4 rounded-2xl bg-[#f0f7ff] border-l-4 border-[#0284c7] border border-[#bae6fd]">
                    <span class="text-[11px] font-bold text-[#0369a1] uppercase">Applications</span>
                    <p class="text-2xl font-black text-[#0c4a6e] mt-1">${stats.totalApplications}</p>
                    <span class="text-[10px] text-[#64748b] font-semibold">${stats.shortlistedCount} Shortlisted/Interview</span>
                </div>
                <div class="p-4 rounded-2xl bg-[#f0f7ff] border-l-4 border-[#0284c7] border border-[#bae6fd]">
                    <span class="text-[11px] font-bold text-[#0369a1] uppercase">Total Job Views</span>
                    <p class="text-2xl font-black text-[#0c4a6e] mt-1">${stats.totalViews}</p>
                    <span class="text-[10px] text-[#64748b] font-semibold">Candidate impressions</span>
                </div>
                <div class="p-4 rounded-2xl bg-[#f0f7ff] border-l-4 border-[#0284c7] border border-[#bae6fd]">
                    <span class="text-[11px] font-bold text-[#0369a1] uppercase">Conversion Rate</span>
                    <p class="text-2xl font-black text-[#0c4a6e] mt-1">${stats.conversionRate}%</p>
                    <span class="text-[10px] text-[#64748b] font-semibold">View to application</span>
                </div>
            </div>

            <!-- Charts -->
            <div class="grid grid-cols-1 lg:grid-cols-2 gap-6">
                <div class="p-5 rounded-2xl bg-white border border-[#e2e8f0]">
                    <h3 class="text-xs font-extrabold uppercase text-[#0f172a] mb-3">Candidate Hiring Funnel</h3>
                    <div class="h-64"><canvas id="prov-funnel-chart"></canvas></div>
                </div>
                <div class="p-5 rounded-2xl bg-white border border-[#e2e8f0]">
                    <h3 class="text-xs font-extrabold uppercase text-[#0f172a] mb-3">Applications per Vacancy</h3>
                    <div class="h-64"><canvas id="prov-jobs-chart"></canvas></div>
                </div>
            </div>
        </div>
    `;

    setTimeout(() => {
        const c1 = document.getElementById('prov-funnel-chart');
        if (c1) {
            activeCharts['pf'] = new Chart(c1, {
                type: 'bar',
                data: {
                    labels: ['Submitted', 'Review', 'Shortlisted', 'Interview', 'Offered', 'Hired', 'Rejected'],
                    datasets: [{
                        label: 'Candidates',
                        data: [
                            stats.statusFunnel.submitted,
                            stats.statusFunnel.under_review,
                            stats.statusFunnel.shortlisted,
                            stats.statusFunnel.interview_scheduled,
                            stats.statusFunnel.offered,
                            stats.statusFunnel.hired,
                            stats.statusFunnel.rejected
                        ],
                        backgroundColor: '#0284c7',
                        borderRadius: 6
                    }]
                },
                options: { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }
            });
        }
        const c2 = document.getElementById('prov-jobs-chart');
        if (c2) {
            activeCharts['pj'] = new Chart(c2, {
                type: 'doughnut',
                data: {
                    labels: stats.applicationsByJob.map(j => j.title.slice(0, 22)),
                    datasets: [{
                        data: stats.applicationsByJob.map(j => j.applications),
                        backgroundColor: ['#0284c7', '#38bdf8', '#7dd3fc', '#0369a1', '#bae6fd']
                    }]
                },
                options: { responsive: true, maintainAspectRatio: false }
            });
        }
    }, 50);
}

async function renderProviderJobsTable() {
    const canvas = document.getElementById('provider-canvas');
    const jobs = await apiCall(`/jobs?employerId=${encodeURIComponent(currentUser.id)}`);

    canvas.innerHTML = `
        <div class="space-y-5">
            <div class="flex items-center justify-between border-b border-[#f1f5f9] pb-4">
                <div>
                    <h1 class="text-xl font-black text-[#0f172a]">Vacancy Operations Table</h1>
                    <p class="text-xs text-[#64748b]">Edit, toggle active/closed status, or remove your job listings</p>
                </div>
                <button onclick="startNewJobPost()" class="px-4 py-2 rounded-xl bg-[#0284c7] text-white text-xs font-bold">+ New Job</button>
            </div>

            <div class="border border-[#e2e8f0] rounded-2xl overflow-hidden">
                <table class="w-full text-left text-xs">
                    <thead class="bg-[#f0f7ff] text-[#0369a1] font-extrabold uppercase border-b border-[#bae6fd]">
                        <tr>
                            <th class="p-4">Position</th>
                            <th class="p-4">Salary</th>
                            <th class="p-4">Approval</th>
                            <th class="p-4">State</th>
                            <th class="p-4">Views</th>
                            <th class="p-4 text-right">Actions</th>
                        </tr>
                    </thead>
                    <tbody class="divide-y divide-[#f1f5f9]">
                        ${jobs.map(j => `
                            <tr class="hover:bg-[#f8fafc]">
                                <td class="p-4">
                                    <div class="font-extrabold text-[#0f172a]">${escapeHtml(j.title)}</div>
                                    <div class="text-[11px] text-[#64748b]">${escapeHtml(j.category)} • ${escapeHtml(j.workplaceType)}</div>
                                    ${j.rejectionReason ? `<div class="text-[10px] text-rose-600 mt-0.5">Note: ${escapeHtml(j.rejectionReason)}</div>` : ''}
                                </td>
                                <td class="p-4 font-bold">$${Math.round(j.salaryMin/1000)}k-$${Math.round(j.salaryMax/1000)}k</td>
                                <td class="p-4"><span class="px-2 py-0.5 rounded text-[10px] font-extrabold uppercase ${j.approvalStatus==='approved'?'bg-[#ecfdf5] text-[#047857]':'bg-[#fffbeb] text-[#b45309]'}">${escapeHtml(j.approvalStatus)}</span></td>
                                <td class="p-4">
                                    <button onclick="toggleProviderJobState('${escapeHtml(j.id)}', '${escapeHtml(j.status)}')" class="px-2 py-0.5 rounded border text-[10px] font-bold ${j.status==='active'?'bg-[#e0f2fe] text-[#0284c7] border-[#bae6fd]':'bg-slate-100 text-slate-600 border-slate-300'}">${escapeHtml(j.status)}</button>
                                </td>
                                <td class="p-4 font-bold text-[#0284c7]">${j.viewsCount || 0}</td>
                                <td class="p-4 text-right space-x-2">
                                    <button onclick="editProviderJob('${escapeHtml(j.id)}')" class="text-[#0284c7] hover:text-[#0369a1]" title="Edit"><i class="fa-solid fa-pen-to-square"></i></button>
                                    <button onclick="deleteProviderJob('${escapeHtml(j.id)}')" class="text-rose-600 hover:text-rose-800" title="Delete"><i class="fa-solid fa-trash"></i></button>
                                </td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>
        </div>
    `;
}

async function toggleProviderJobState(jobId, currentStatus) {
    const next = currentStatus === 'active' ? 'closed' : 'active';
    await apiCall(`/jobs/${jobId}`, 'PUT', { status: next });
    showToast(`Vacancy state set to ${next}`, 'success');
    renderProviderJobsTable();
}

async function editProviderJob(jobId) {
    editingJobData = await apiCall(`/jobs/${jobId}`);
    switchProviderTab('post_job');
}

async function deleteProviderJob(jobId) {
    if (confirm('Delete this vacancy permanently?')) {
        await apiCall(`/jobs/${jobId}`, 'DELETE');
        showToast('Vacancy deleted', 'success');
        renderProviderJobsTable();
    }
}

async function renderProviderApplicantWorkbench() {
    const canvas = document.getElementById('provider-canvas');
    const apps = await apiCall('/applications');

    if (apps.length === 0) {
        canvas.innerHTML = `<div class="p-12 text-center text-xs text-[#64748b]">No candidate applications received yet.</div>`;
        return;
    }

    if (!selectedApplicantId || !apps.some(a => a.id === selectedApplicantId)) {
        selectedApplicantId = apps[0].id;
    }
    const activeApp = apps.find(a => a.id === selectedApplicantId);

    // Master-detail Split Workbench (Distinct B2B UI)
    canvas.innerHTML = `
        <div class="space-y-4">
            <div class="border-b border-[#f1f5f9] pb-3">
                <h1 class="text-xl font-black text-[#0f172a]">Candidate Review Workbench</h1>
                <p class="text-xs text-[#64748b]">Select an applicant on the left to review resume, rate fit, and advance stage</p>
            </div>

            <div class="grid grid-cols-1 lg:grid-cols-3 gap-5">
                <!-- Left Queue -->
                <div class="lg:col-span-1 space-y-2 max-h-[500px] overflow-y-auto pr-1">
                    ${apps.map(a => `
                        <div onclick="selectProviderApplicant('${escapeHtml(a.id)}')" class="p-3.5 rounded-xl border cursor-pointer transition ${a.id===activeApp.id?'bg-[#e0f2fe] border-[#0284c7]':'bg-[#f8fafc] border-[#e2e8f0] hover:bg-[#f0f7ff]'}">
                            <div class="flex justify-between items-start gap-2">
                                <div class="font-extrabold text-xs text-[#0f172a]">${escapeHtml(a.applicantName)}</div>
                                <span class="px-2 py-0.5 rounded bg-white text-[#0284c7] text-[10px] font-bold uppercase border border-[#bae6fd]">${escapeHtml(a.status.replace('_',' '))}</span>
                            </div>
                            <div class="text-[11px] text-[#475569] truncate mt-0.5">${escapeHtml(a.jobTitle)}</div>
                            <div class="text-[10px] text-[#64748b] mt-1">${'★'.repeat(a.rating || 0)}${'☆'.repeat(5 - (a.rating || 0))}</div>
                        </div>
                    `).join('')}
                </div>

                <!-- Right Candidate Dossier -->
                <div class="lg:col-span-2 bg-[#f8fafc] rounded-2xl border border-[#e2e8f0] p-5 space-y-4 text-xs">
                    <div class="flex flex-wrap items-start justify-between gap-3 border-b border-[#e2e8f0] pb-4">
                        <div>
                            <h2 class="text-lg font-black text-[#0f172a]">${escapeHtml(activeApp.applicantName)}</h2>
                            <p class="text-[#475569] font-semibold">${escapeHtml(activeApp.applicantTitle || 'Candidate')} • ${activeApp.experienceYears || 0} yrs exp</p>
                            <p class="text-[#64748b] text-[11px] mt-0.5">${escapeHtml(activeApp.applicantEmail)} • ${escapeHtml(activeApp.applicantPhone || '')}</p>
                        </div>
                        <a href="${authResumeUrl(activeApp.resumeUrl)}" target="_blank" class="px-4 py-2 rounded-xl bg-[#0284c7] text-white font-bold flex items-center gap-1.5">
                            <i class="fa-solid fa-file-pdf"></i> Open Resume
                        </a>
                    </div>

                    <div>
                        <span class="font-bold text-[#334155] block mb-1">Cover Note</span>
                        <div class="p-3 bg-white rounded-xl border border-[#e2e8f0] text-[#475569] leading-relaxed">${escapeHtml(activeApp.coverLetter || 'None')}</div>
                    </div>

                    <div class="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-2">
                        <div>
                            <label class="font-bold text-[#334155] block mb-1">Hiring Stage</label>
                            <select onchange="updateProviderAppStatus('${escapeHtml(activeApp.id)}', this.value)" class="w-full px-3 py-2 rounded-xl bg-white border border-[#bae6fd] font-bold text-[#0369a1]">
                                ${['submitted','under_review','shortlisted','interview_scheduled','offered','hired','rejected'].map(st =>
                                    `<option value="${st}" ${activeApp.status===st?'selected':''}>${st.replace('_',' ').toUpperCase()}</option>`
                                ).join('')}
                            </select>
                        </div>
                        <div>
                            <label class="font-bold text-[#334155] block mb-1">Candidate Fit Rating (1-5)</label>
                            <select id="wb-rating" class="w-full px-3 py-2 rounded-xl bg-white border border-[#cbd5e1] font-bold">
                                ${[0,1,2,3,4,5].map(r => `<option value="${r}" ${activeApp.rating===r?'selected':''}>${r === 0 ? 'Unrated' : r + ' Stars'}</option>`).join('')}
                            </select>
                        </div>
                    </div>

                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Internal Recruiter Notes</label>
                        <textarea id="wb-notes" rows="3" class="w-full px-3 py-2 rounded-xl bg-white border border-[#cbd5e1]">${escapeHtml(activeApp.employerNotes || '')}</textarea>
                    </div>

                    <div class="flex justify-between items-center pt-2">
                        <button onclick="jumpToMessenger('${escapeHtml(activeApp.seekerId)}')" class="px-4 py-2 rounded-xl bg-white border border-[#bae6fd] text-[#0284c7] font-bold">
                            <i class="fa-solid fa-paper-plane mr-1"></i> Message Candidate
                        </button>
                        <button onclick="saveProviderAppNotes('${escapeHtml(activeApp.id)}')" class="px-5 py-2 rounded-xl bg-[#0284c7] text-white font-bold">
                            Save Evaluation
                        </button>
                    </div>
                </div>
            </div>
        </div>
    `;
}

function selectProviderApplicant(id) {
    selectedApplicantId = id;
    renderProviderApplicantWorkbench();
}

async function updateProviderAppStatus(appId, status) {
    await apiCall(`/applications/${appId}/status`, 'PATCH', { status });
    showToast(`Applicant stage updated to ${status.replace('_', ' ')}`, 'success');
    renderProviderApplicantWorkbench();
}

async function saveProviderAppNotes(appId) {
    const notes = document.getElementById('wb-notes').value;
    const rating = Number(document.getElementById('wb-rating').value);
    await apiCall(`/applications/${appId}/notes`, 'PATCH', { notes, rating });
    showToast('Evaluation saved!', 'success');
    renderProviderApplicantWorkbench();
}

function jumpToMessenger() {
    switchProviderTab('messenger');
}

async function renderProviderMessenger() {
    const canvas = document.getElementById('provider-canvas');
    const [apps, msgs] = await Promise.all([apiCall('/applications'), apiCall('/messages')]);

    if (apps.length === 0) {
        canvas.innerHTML = `<div class="p-12 text-center text-xs text-[#64748b]">No candidates to message yet.</div>`;
        return;
    }

    const activeApp = apps.find(a => a.id === selectedApplicantId) || apps[0];
    const thread = msgs.filter(m =>
        (m.senderId === currentUser.id && m.recipientId === activeApp.seekerId) ||
        (m.recipientId === currentUser.id && m.senderId === activeApp.seekerId)
    );

    canvas.innerHTML = `
        <div class="space-y-4">
            <h1 class="text-xl font-black text-[#0f172a] border-b border-[#f1f5f9] pb-3">Candidate Messenger</h1>
            <div class="grid grid-cols-1 md:grid-cols-3 border border-[#e2e8f0] rounded-2xl overflow-hidden min-h-[420px]">
                <div class="border-r border-[#e2e8f0] bg-[#f8fafc] p-3 space-y-1.5">
                    ${apps.map(a => `
                        <button onclick="selectedApplicantId='${escapeHtml(a.id)}'; renderProviderMessenger();" class="w-full text-left p-3 rounded-xl text-xs ${a.id===activeApp.id?'bg-[#e0f2fe] border border-[#bae6fd] font-bold':'hover:bg-white'}">
                            <div class="text-[#0f172a]">${escapeHtml(a.applicantName)}</div>
                            <div class="text-[11px] text-[#64748b] truncate">${escapeHtml(a.jobTitle)}</div>
                        </button>
                    `).join('')}
                </div>
                <div class="md:col-span-2 flex flex-col justify-between p-4 bg-white">
                    <div class="space-y-3 overflow-y-auto max-h-72 pb-4">
                        ${thread.length === 0 ? `<div class="text-center py-12 text-xs text-[#64748b]">No messages yet with ${escapeHtml(activeApp.applicantName)}.</div>` : thread.map(m => `
                            <div class="flex flex-col ${m.senderId === currentUser.id ? 'items-end' : 'items-start'}">
                                <div class="max-w-md px-4 py-2.5 rounded-2xl text-xs ${m.senderId === currentUser.id ? 'bg-[#0284c7] text-white' : 'bg-[#f0f7ff] text-[#0f172a] border border-[#bae6fd]'}">
                                    ${escapeHtml(m.message)}
                                </div>
                                <span class="text-[10px] text-[#64748b] mt-1">${new Date(m.createdAt).toLocaleTimeString()}</span>
                            </div>
                        `).join('')}
                    </div>
                    <form onsubmit="sendQuickReply(event, '${escapeHtml(activeApp.seekerId)}', '${escapeHtml(activeApp.jobId)}', '${escapeHtml(activeApp.jobTitle)}', 'provider')" class="flex gap-2 pt-3 border-t border-[#f1f5f9]">
                        <input id="quick-reply-text" type="text" required placeholder="Message ${escapeHtml(activeApp.applicantName)}..." class="flex-1 px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] text-xs">
                        <button type="submit" class="px-5 py-2 rounded-xl bg-[#0284c7] text-white text-xs font-bold">Send</button>
                    </form>
                </div>
            </div>
        </div>
    `;
}

function renderProviderPostJobStudio() {
    const canvas = document.getElementById('provider-canvas');
    const j = editingJobData || {};
    canvas.innerHTML = `
        <form onsubmit="submitProviderJobForm(event)" class="space-y-4 text-xs">
            <div class="border-b border-[#f1f5f9] pb-3 flex justify-between items-center">
                <div>
                    <h1 class="text-xl font-black text-[#0f172a]">${editingJobData ? 'Edit Job Vacancy' : 'Post New Vacancy Studio'}</h1>
                    <p class="text-[#64748b]">Submitted vacancies enter the Admin verification queue unless auto-approve is enabled.</p>
                </div>
            </div>

            <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div class="sm:col-span-2">
                    <label class="font-bold text-[#334155] block mb-1">Job Title *</label>
                    <input id="pj-title" type="text" required value="${escapeHtml(j.title || '')}" placeholder="e.g. Senior Java Cloud Engineer" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Category</label>
                    <select id="pj-cat" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] font-bold">
                        ${['Software Engineering','UI/UX & Product Design','Data Science & AI','DevOps & Cloud','Product Management','Marketing & Sales'].map(c =>
                            `<option value="${c}" ${j.category===c?'selected':''}>${c}</option>`
                        ).join('')}
                    </select>
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Workplace Policy</label>
                    <select id="pj-wp" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] font-bold">
                        ${['Remote','Hybrid','Onsite'].map(w => `<option value="${w}" ${j.workplaceType===w?'selected':''}>${w}</option>`).join('')}
                    </select>
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Employment Type</label>
                    <select id="pj-type" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] font-bold">
                        ${['Full-time','Part-time','Contract','Internship'].map(t => `<option value="${t}" ${j.jobType===t?'selected':''}>${t}</option>`).join('')}
                    </select>
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Location</label>
                    <input id="pj-loc" type="text" value="${escapeHtml(j.location || 'Remote')}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Min Salary (USD)</label>
                    <input id="pj-smin" type="number" min="0" value="${j.salaryMin || 110000}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Max Salary (USD)</label>
                    <input id="pj-smax" type="number" min="0" value="${j.salaryMax || 150000}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                </div>
            </div>

            <div>
                <label class="font-bold text-[#334155] block mb-1">Required Skills (comma separated)</label>
                <input id="pj-skills" type="text" value="${escapeHtml((j.skills || []).join(', '))}" placeholder="Java, SQL, REST API, Docker" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
            </div>
            <div>
                <label class="font-bold text-[#334155] block mb-1">Description *</label>
                <textarea id="pj-desc" rows="4" required class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">${escapeHtml(j.description || '')}</textarea>
            </div>
            <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Requirements (one per line)</label>
                    <textarea id="pj-reqs" rows="3" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">${escapeHtml((j.requirements || []).join('\n'))}</textarea>
                </div>
                <div>
                    <label class="font-bold text-[#334155] block mb-1">Benefits (one per line)</label>
                    <textarea id="pj-bens" rows="3" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">${escapeHtml((j.benefits || []).join('\n'))}</textarea>
                </div>
            </div>

            <div class="flex justify-end gap-2 pt-2">
                <button type="submit" class="px-6 py-2.5 rounded-xl bg-[#0284c7] hover:bg-[#0369a1] text-white font-bold">
                    ${editingJobData ? 'Save Vacancy Updates' : 'Publish Vacancy'}
                </button>
            </div>
        </form>
    `;
}

async function submitProviderJobForm(e) {
    e.preventDefault();
    const payload = {
        title: document.getElementById('pj-title').value,
        category: document.getElementById('pj-cat').value,
        workplaceType: document.getElementById('pj-wp').value,
        jobType: document.getElementById('pj-type').value,
        location: document.getElementById('pj-loc').value,
        salaryMin: Number(document.getElementById('pj-smin').value),
        salaryMax: Number(document.getElementById('pj-smax').value),
        skills: document.getElementById('pj-skills').value,
        description: document.getElementById('pj-desc').value,
        requirements: document.getElementById('pj-reqs').value,
        benefits: document.getElementById('pj-bens').value
    };

    if (editingJobData) {
        await apiCall(`/jobs/${editingJobData.id}`, 'PUT', payload);
        showToast('Vacancy updated!', 'success');
        editingJobData = null;
    } else {
        await apiCall('/jobs', 'POST', payload);
        showToast('Vacancy created and queued for Admin review!', 'success');
    }
    switchProviderTab('jobs');
}

// =========================================================================
// SECTION 3: BECOME A JOB PROVIDER (Anyone Can Apply Onboarding Portal)
// =========================================================================

async function renderBecomeProviderSection() {
    const container = document.getElementById('app-container');
    const isGuest = !currentUser;

    container.innerHTML = `
        <div class="max-w-6xl mx-auto px-4 sm:px-6 lg:px-8 py-10 space-y-8">
            <div class="grid grid-cols-1 lg:grid-cols-5 gap-8">
                <!-- Left Onboarding & Status Panel (Solid Light Blue) -->
                <div class="lg:col-span-2 space-y-6">
                    <div class="solid-banner p-7 space-y-5">
                        <span class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-white text-[#0284c7] text-xs font-extrabold uppercase border border-[#bae6fd]">
                            <i class="fa-solid fa-building-circle-check"></i> Provider Onboarding
                        </span>
                        <h1 class="text-2xl sm:text-3xl font-black text-[#0c4a6e] leading-tight">
                            Apply to Become a Verified Job Provider
                        </h1>
                        <p class="text-xs text-[#0369a1] font-medium leading-relaxed">
                            Any organization, recruiter, or existing Job Seeker can apply for Job Provider privileges. Once verified by an Administrator, you unlock the full Recruiter Command Center.
                        </p>

                        <div class="space-y-3 pt-2 text-xs">
                            <div class="p-3 rounded-xl bg-white border border-[#bae6fd] flex items-start gap-3">
                                <span class="w-6 h-6 rounded-full bg-[#0284c7] text-white font-bold flex items-center justify-center shrink-0">1</span>
                                <div>
                                    <strong class="text-[#0c4a6e] block">Submit Company Details</strong>
                                    <span class="text-[#475569]">Provide organization registration info & hiring needs.</span>
                                </div>
                            </div>
                            <div class="p-3 rounded-xl bg-white border border-[#bae6fd] flex items-start gap-3">
                                <span class="w-6 h-6 rounded-full bg-[#0284c7] text-white font-bold flex items-center justify-center shrink-0">2</span>
                                <div>
                                    <strong class="text-[#0c4a6e] block">Administrator Verification</strong>
                                    <span class="text-[#475569]">Admins verify legitimacy before granting posting rights.</span>
                                </div>
                            </div>
                            <div class="p-3 rounded-xl bg-white border border-[#bae6fd] flex items-start gap-3">
                                <span class="w-6 h-6 rounded-full bg-[#0284c7] text-white font-bold flex items-center justify-center shrink-0">3</span>
                                <div>
                                    <strong class="text-[#0c4a6e] block">Access Provider Console</strong>
                                    <span class="text-[#475569]">Post vacancies, review resumes, and message talent.</span>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- Status Check Box -->
                    <div class="bg-white rounded-2xl border border-[#bae6fd] p-6 space-y-4">
                        <h3 class="text-sm font-extrabold text-[#0f172a]">Track Existing Application</h3>
                        <div id="provider-app-status-area" class="space-y-3 text-xs">
                            <form onsubmit="lookupProviderApplicationStatus(event)" class="space-y-2.5">
                                <input id="lookup-prov-email" type="email" required placeholder="Applicant email" value="${currentUser ? escapeHtml(currentUser.email) : ''}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                                <input id="lookup-prov-id" type="text" required placeholder="Tracking ID (e.g. prov-501)" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                                <button type="submit" class="w-full py-2 rounded-xl bg-[#f0f7ff] border border-[#bae6fd] text-[#0284c7] font-bold hover:bg-[#e0f2fe]">
                                    Check Status
                                </button>
                            </form>
                            <div id="lookup-prov-result"></div>
                        </div>
                    </div>
                </div>

                <!-- Right Application Form (Solid White) -->
                <div class="lg:col-span-3 bg-white rounded-3xl border border-[#e2e8f0] p-7 sm:p-9">
                    <h2 class="text-lg font-black text-[#0f172a] border-b border-[#f1f5f9] pb-3 mb-5">
                        Job Provider Verification Form
                    </h2>

                    <form onsubmit="submitBecomeProviderForm(event)" class="space-y-4 text-xs">
                        <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                            <div>
                                <label class="font-bold text-[#334155] block mb-1">Applicant Full Name *</label>
                                <input id="bp-name" type="text" required value="${currentUser ? escapeHtml(currentUser.name) : ''}" placeholder="Elena Rostova" class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                            </div>
                            <div>
                                <label class="font-bold text-[#334155] block mb-1">Work / Contact Email *</label>
                                <input id="bp-email" type="email" required value="${currentUser ? escapeHtml(currentUser.email) : ''}" placeholder="talent@company.com" class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                            </div>
                        </div>

                        ${isGuest ? `
                            <div>
                                <label class="font-bold text-[#334155] block mb-1">Account Password (used once approved, 8+ chars with letters & digits) *</label>
                                <input id="bp-password" type="password" required minlength="8" placeholder="Create a strong password" class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                            </div>
                        ` : `
                            <div class="p-3 rounded-xl bg-[#f0f7ff] border border-[#bae6fd] text-[#0369a1] font-semibold">
                                Applying with your signed-in account (${escapeHtml(currentUser.email)}). Upon admin approval, your account will be upgraded to Job Provider.
                            </div>
                        `}

                        <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                            <div>
                                <label class="font-bold text-[#334155] block mb-1">Company / Organization Name *</label>
                                <input id="bp-company" type="text" required placeholder="Skyline Cloud Robotics" class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                            </div>
                            <div>
                                <label class="font-bold text-[#334155] block mb-1">Industry *</label>
                                <input id="bp-industry" type="text" required placeholder="Software / FinTech / AI" class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                            </div>
                            <div>
                                <label class="font-bold text-[#334155] block mb-1">Company Website</label>
                                <input id="bp-website" type="url" placeholder="https://company.com" class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                            </div>
                            <div>
                                <label class="font-bold text-[#334155] block mb-1">Business Registration / Tax ID</label>
                                <input id="bp-reg" type="text" placeholder="REG-US-123456" class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                            </div>
                        </div>

                        <div>
                            <label class="font-bold text-[#334155] block mb-1">Headquarters / Primary Location *</label>
                            <input id="bp-location" type="text" required placeholder="Seattle, WA" class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                        </div>

                        <div>
                            <label class="font-bold text-[#334155] block mb-1">Hiring Justification & Role Overview *</label>
                            <textarea id="bp-justification" rows="3" required placeholder="Describe your company and the types of positions you plan to post..." class="w-full px-3 py-2.5 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]"></textarea>
                        </div>

                        <button type="submit" class="w-full py-3 rounded-xl bg-[#0284c7] hover:bg-[#0369a1] text-white font-extrabold text-xs">
                            Submit Job Provider Application
                        </button>
                    </form>
                </div>
            </div>
        </div>
    `;

    if (currentUser) {
        try {
            const ownApps = await apiCall('/provider-applications', 'GET', null, true);
            if (ownApps.length > 0) {
                renderProviderStatusResult(ownApps);
            }
        } catch (ignored) {}
    }
}

async function submitBecomeProviderForm(e) {
    e.preventDefault();
    const payload = {
        applicantName: document.getElementById('bp-name').value,
        applicantEmail: document.getElementById('bp-email').value,
        companyName: document.getElementById('bp-company').value,
        industry: document.getElementById('bp-industry').value,
        companyWebsite: document.getElementById('bp-website').value,
        businessRegistrationNumber: document.getElementById('bp-reg').value,
        location: document.getElementById('bp-location').value,
        justification: document.getElementById('bp-justification').value
    };
    const pwdEl = document.getElementById('bp-password');
    if (pwdEl) payload.password = pwdEl.value;

    try {
        const res = await apiCall('/provider-applications', 'POST', payload);
        showToast(res.message, 'success');
        renderProviderStatusResult([res.application]);
    } catch (ignored) {}
}

async function lookupProviderApplicationStatus(e) {
    e.preventDefault();
    const email = document.getElementById('lookup-prov-email').value;
    const appId = document.getElementById('lookup-prov-id').value;
    try {
        const list = await apiCall(`/provider-applications?email=${encodeURIComponent(email)}&applicationId=${encodeURIComponent(appId)}`);
        renderProviderStatusResult(list);
    } catch (ignored) {}
}

function renderProviderStatusResult(list) {
    const target = document.getElementById('lookup-prov-result');
    if (!target) return;
    if (!list || list.length === 0) {
        target.innerHTML = `<div class="p-3 rounded-xl bg-[#fef2f2] border border-[#fecaca] text-[#991b1b] font-semibold">No matching provider application found.</div>`;
        return;
    }
    target.innerHTML = list.map(pa => `
        <div class="p-3.5 rounded-xl bg-[#f0f7ff] border border-[#bae6fd] space-y-1">
            <div class="flex justify-between items-center">
                <strong class="text-[#0c4a6e]">${escapeHtml(pa.companyName)}</strong>
                <span class="px-2 py-0.5 rounded bg-white text-[#0284c7] font-extrabold uppercase text-[10px] border border-[#bae6fd]">${escapeHtml(pa.status)}</span>
            </div>
            <div class="text-[11px] text-[#475569]">Tracking ID: <code class="font-bold">${escapeHtml(pa.id)}</code></div>
            ${pa.adminNotes ? `<div class="text-[11px] text-[#0369a1]">Admin Note: ${escapeHtml(pa.adminNotes)}</div>` : ''}
        </div>
    `).join('');
}

// =========================================================================
// SECTION 4: ADMIN CONSOLE
// =========================================================================

async function renderAdminSection() {
    const container = document.getElementById('app-container');
    if (!currentUser || currentUser.role !== 'admin') {
        container.innerHTML = `<div class="max-w-xl mx-auto p-12 text-center text-xs font-bold text-rose-700">Forbidden: Administrator authorization required.</div>`;
        return;
    }

    container.innerHTML = `
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
            <div class="solid-banner p-6 sm:p-8 flex flex-col md:flex-row md:items-center justify-between gap-4">
                <div>
                    <span class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-white text-[#0284c7] text-xs font-bold uppercase border border-[#bae6fd] mb-2">
                        <i class="fa-solid fa-shield-halved"></i> Super Administrator Console
                    </span>
                    <h1 class="text-2xl sm:text-3xl font-black text-[#0c4a6e]">System Governance & Verification</h1>
                    <p class="text-xs text-[#0369a1] font-medium mt-1">Manage users, verify Job Provider onboarding requests, approve jobs, and inspect audit logs.</p>
                </div>
                <button onclick="renderAdminSection()" class="px-4 py-2 rounded-xl bg-[#0284c7] text-white text-xs font-bold self-start">Refresh</button>
            </div>

            <div class="flex flex-wrap gap-2 border-b border-[#e2e8f0] pb-3 text-xs font-bold">
                ${[
                    ['users', 'fa-users', 'Users'],
                    ['jobs', 'fa-briefcase', 'Job Approvals'],
                    ['provider_apps', 'fa-building-circle-check', 'Provider Applications'],
                    ['stats', 'fa-chart-pie', 'Statistics'],
                    ['activity', 'fa-bolt', 'Audit Logs'],
                    ['settings', 'fa-gear', 'System Settings']
                ].map(([key, icon, label]) => `
                    <button onclick="openAdminSection('${key}')" class="px-4 py-2 rounded-xl transition flex items-center gap-1.5 ${adminTab===key?'bg-[#0284c7] text-white':'bg-white text-[#475569] border border-[#e2e8f0] hover:bg-[#f0f7ff]'}">
                        <i class="fa-solid ${icon}"></i> <span>${label}</span>
                    </button>
                `).join('')}
            </div>

            <div id="admin-tab-content"></div>
        </div>
    `;

    const target = document.getElementById('admin-tab-content');
    if (adminTab === 'users') {
        const users = await apiCall('/users');
        target.innerHTML = `
            <div class="bg-white rounded-2xl border border-[#e2e8f0] overflow-hidden">
                <div class="p-4 border-b border-[#f1f5f9] flex justify-between items-center">
                    <h3 class="text-xs font-extrabold uppercase text-[#0f172a]">User Accounts (${users.length})</h3>
                    <button onclick="openAdminCreateUserModal()" class="px-3.5 py-1.5 rounded-xl bg-[#0284c7] text-white text-xs font-bold">+ Create User</button>
                </div>
                <table class="w-full text-left text-xs">
                    <thead class="bg-[#f0f7ff] text-[#0369a1] font-bold uppercase border-b border-[#bae6fd]">
                        <tr><th class="p-4">Name & Email</th><th class="p-4">Role</th><th class="p-4">Status</th><th class="p-4 text-right">Actions</th></tr>
                    </thead>
                    <tbody class="divide-y divide-[#f1f5f9]">
                        ${users.map(u => `
                            <tr class="hover:bg-[#f8fafc]">
                                <td class="p-4 font-bold">${escapeHtml(u.name)} <span class="block font-normal text-[#64748b] text-[11px]">${escapeHtml(u.email)}</span></td>
                                <td class="p-4"><span class="px-2 py-0.5 rounded bg-[#e0f2fe] text-[#0284c7] text-[10px] font-extrabold uppercase">${escapeHtml(u.role)}</span></td>
                                <td class="p-4">
                                    <button onclick="toggleUserAccountStatus('${escapeHtml(u.id)}', '${escapeHtml(u.status)}')" class="px-2 py-0.5 rounded text-[10px] font-bold ${u.status==='active'?'bg-[#ecfdf5] text-[#047857]':'bg-[#fef2f2] text-[#991b1b]'}">${escapeHtml(u.status)}</button>
                                </td>
                                <td class="p-4 text-right">
                                    ${u.id !== currentUser.id ? `<button onclick="adminDeleteUser('${escapeHtml(u.id)}')" class="text-rose-600 hover:text-rose-800"><i class="fa-solid fa-trash"></i></button>` : '<span class="text-[10px] text-[#64748b]">Self</span>'}
                                </td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>
        `;
    } else if (adminTab === 'jobs') {
        const jobs = await apiCall('/jobs');
        target.innerHTML = `
            <div class="bg-white rounded-2xl border border-[#e2e8f0] overflow-hidden">
                <table class="w-full text-left text-xs">
                    <thead class="bg-[#f0f7ff] text-[#0369a1] font-bold uppercase border-b border-[#bae6fd]">
                        <tr><th class="p-4">Job Title</th><th class="p-4">Employer</th><th class="p-4">Approval</th><th class="p-4 text-right">Review</th></tr>
                    </thead>
                    <tbody class="divide-y divide-[#f1f5f9]">
                        ${jobs.map(j => `
                            <tr>
                                <td class="p-4 font-bold">${escapeHtml(j.title)} <span class="block text-[11px] font-normal text-[#64748b]">${escapeHtml(j.category)}</span></td>
                                <td class="p-4 font-semibold">${escapeHtml(j.companyName)}</td>
                                <td class="p-4"><span class="px-2 py-0.5 rounded text-[10px] font-extrabold uppercase ${j.approvalStatus==='approved'?'bg-[#ecfdf5] text-[#047857]':j.approvalStatus==='rejected'?'bg-[#fef2f2] text-[#991b1b]':'bg-[#fffbeb] text-[#b45309]'}">${escapeHtml(j.approvalStatus)}</span></td>
                                <td class="p-4 text-right space-x-1">
                                    ${j.approvalStatus !== 'approved' ? `<button onclick="adminReviewJob('${escapeHtml(j.id)}', 'approved')" class="px-2.5 py-1 rounded-lg bg-[#0284c7] text-white font-bold">Approve</button>` : ''}
                                    ${j.approvalStatus !== 'rejected' ? `<button onclick="adminReviewJob('${escapeHtml(j.id)}', 'rejected')" class="px-2.5 py-1 rounded-lg bg-rose-600 text-white font-bold">Reject</button>` : ''}
                                </td>
                            </tr>
                        `).join('')}
                    </tbody>
                </table>
            </div>
        `;
    } else if (adminTab === 'provider_apps') {
        const pApps = await apiCall('/provider-applications');
        target.innerHTML = `
            <div class="bg-white rounded-2xl border border-[#e2e8f0] overflow-hidden">
                <div class="p-4 border-b border-[#f1f5f9]">
                    <h3 class="text-xs font-extrabold uppercase text-[#0f172a]">Job Provider Onboarding Applications (${pApps.length})</h3>
                </div>
                <div class="divide-y divide-[#f1f5f9]">
                    ${pApps.map(pa => `
                        <div class="p-5 flex flex-col md:flex-row md:items-center justify-between gap-4 text-xs">
                            <div class="space-y-1">
                                <div class="flex items-center gap-2">
                                    <strong class="text-sm text-[#0f172a]">${escapeHtml(pa.companyName)}</strong>
                                    <span class="px-2 py-0.5 rounded text-[10px] font-extrabold uppercase ${pa.status==='approved'?'bg-[#ecfdf5] text-[#047857]':pa.status==='rejected'?'bg-[#fef2f2] text-[#991b1b]':'bg-[#e0f2fe] text-[#0369a1]'}">${escapeHtml(pa.status)}</span>
                                </div>
                                <div class="text-[#475569] font-semibold">${escapeHtml(pa.applicantName)} (${escapeHtml(pa.applicantEmail)}) • ${escapeHtml(pa.industry || 'General')} • ${escapeHtml(pa.location || '')}</div>
                                <div class="text-[11px] text-[#64748b]">Reg: ${escapeHtml(pa.businessRegistrationNumber || 'N/A')} | Website: ${escapeHtml(pa.companyWebsite || 'N/A')}</div>
                                <p class="text-[#334155] bg-[#f8fafc] p-2.5 rounded-xl border border-[#e2e8f0] mt-1">${escapeHtml(pa.justification)}</p>
                            </div>
                            <div class="flex items-center gap-2 shrink-0">
                                ${pa.status === 'pending' ? `
                                    <button onclick="adminReviewProviderApp('${escapeHtml(pa.id)}', 'approved')" class="px-4 py-2 rounded-xl bg-[#0284c7] text-white font-bold">Approve & Grant Access</button>
                                    <button onclick="adminReviewProviderApp('${escapeHtml(pa.id)}', 'rejected')" class="px-4 py-2 rounded-xl bg-rose-600 text-white font-bold">Reject</button>
                                ` : `<span class="text-[11px] text-[#64748b] font-semibold">Reviewed by ${escapeHtml(pa.reviewedBy)}</span>`}
                            </div>
                        </div>
                    `).join('')}
                </div>
            </div>
        `;
    } else if (adminTab === 'stats') {
        const stats = await apiCall('/stats/admin');
        target.innerHTML = `
            <div class="grid grid-cols-1 md:grid-cols-2 gap-6">
                <div class="bg-white p-6 rounded-2xl border border-[#e2e8f0]">
                    <h4 class="font-extrabold text-xs uppercase mb-3">Monthly Trends</h4>
                    <div class="h-64"><canvas id="adm-trend"></canvas></div>
                </div>
                <div class="bg-white p-6 rounded-2xl border border-[#e2e8f0]">
                    <h4 class="font-extrabold text-xs uppercase mb-3">Jobs by Category</h4>
                    <div class="h-64"><canvas id="adm-cat"></canvas></div>
                </div>
            </div>
        `;
        setTimeout(() => {
            const t1 = document.getElementById('adm-trend');
            if (t1) activeCharts['at'] = new Chart(t1, {
                type: 'line',
                data: {
                    labels: stats.monthlyTrends.map(m => m.month),
                    datasets: [
                        { label: 'Applications', data: stats.monthlyTrends.map(m => m.applications), borderColor: '#0284c7', tension: 0.3 },
                        { label: 'Jobs', data: stats.monthlyTrends.map(m => m.jobs), borderColor: '#38bdf8', tension: 0.3 }
                    ]
                },
                options: { responsive: true, maintainAspectRatio: false }
            });
            const t2 = document.getElementById('adm-cat');
            if (t2) activeCharts['ac'] = new Chart(t2, {
                type: 'doughnut',
                data: {
                    labels: Object.keys(stats.jobsByCategory),
                    datasets: [{ data: Object.values(stats.jobsByCategory), backgroundColor: ['#0284c7','#38bdf8','#7dd3fc','#0369a1','#bae6fd','#0c4a6e'] }]
                },
                options: { responsive: true, maintainAspectRatio: false }
            });
        }, 50);
    } else if (adminTab === 'activity') {
        const logs = await apiCall('/activity-logs');
        target.innerHTML = `
            <div class="bg-white p-6 rounded-2xl border border-[#e2e8f0] space-y-2.5 max-h-[540px] overflow-y-auto text-xs">
                ${logs.map(l => `
                    <div class="p-3 rounded-xl bg-[#f8fafc] border border-[#e2e8f0] flex justify-between items-center gap-3">
                        <div><strong>${escapeHtml(l.user)}</strong> <span class="text-[#64748b]">(${escapeHtml(l.role)})</span> — ${escapeHtml(l.details)}</div>
                        <span class="text-[10px] text-[#64748b] whitespace-nowrap">${new Date(l.timestamp).toLocaleString()}</span>
                    </div>
                `).join('')}
            </div>
        `;
    } else if (adminTab === 'settings') {
        const s = await apiCall('/settings');
        target.innerHTML = `
            <form onsubmit="saveAdminSettingsForm(event)" class="bg-white p-6 rounded-2xl border border-[#e2e8f0] space-y-4 text-xs">
                <div class="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Portal Name</label>
                        <input id="as-name" type="text" value="${escapeHtml(s.portalName)}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                    </div>
                    <div>
                        <label class="font-bold text-[#334155] block mb-1">Support Email</label>
                        <input id="as-email" type="email" value="${escapeHtml(s.supportEmail)}" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]">
                    </div>
                </div>
                <div class="flex flex-wrap gap-6 pt-2">
                    <label class="flex items-center gap-2 font-bold"><input id="as-reg" type="checkbox" ${s.allowNewRegistrations?'checked':''}> Allow New Registrations</label>
                    <label class="flex items-center gap-2 font-bold"><input id="as-auto" type="checkbox" ${s.autoApproveJobs?'checked':''}> Auto-Approve Jobs</label>
                </div>
                <button type="submit" class="px-6 py-2.5 rounded-xl bg-[#0284c7] text-white font-bold">Save Settings</button>
            </form>
        `;
    }
}

function openAdminCreateUserModal() {
    openModal('Create User Account', `
        <form onsubmit="submitAdminCreateUser(event)" class="space-y-3 text-xs">
            <div><label class="font-bold block mb-1">Full Name *</label><input id="cu-name" required class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]"></div>
            <div><label class="font-bold block mb-1">Email *</label><input id="cu-email" type="email" required class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]"></div>
            <div><label class="font-bold block mb-1">Password (8+ chars, letters + numbers) *</label><input id="cu-pwd" type="password" required minlength="8" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1]"></div>
            <div>
                <label class="font-bold block mb-1">Role</label>
                <select id="cu-role" class="w-full px-3 py-2 rounded-xl bg-[#f8fafc] border border-[#cbd5e1] font-bold">
                    <option value="seeker">Job Seeker</option>
                    <option value="employer">Job Provider (Employer)</option>
                    <option value="admin">Administrator</option>
                </select>
            </div>
            <div class="flex justify-end gap-2 pt-2">
                <button type="button" onclick="closeModal()" class="px-4 py-2 font-bold text-[#64748b]">Cancel</button>
                <button type="submit" class="px-5 py-2 rounded-xl bg-[#0284c7] text-white font-bold">Create User</button>
            </div>
        </form>
    `);
}

async function submitAdminCreateUser(e) {
    e.preventDefault();
    try {
        await apiCall('/users', 'POST', {
            name: document.getElementById('cu-name').value,
            email: document.getElementById('cu-email').value,
            password: document.getElementById('cu-pwd').value,
            role: document.getElementById('cu-role').value
        });
        closeModal();
        showToast('User account created!', 'success');
        renderAdminSection();
    } catch (ignored) {}
}

async function toggleUserAccountStatus(id, current) {
    const next = current === 'active' ? 'suspended' : 'active';
    await apiCall(`/users/${id}`, 'PUT', { status: next });
    showToast(`Account marked ${next}`, 'success');
    renderAdminSection();
}

async function adminDeleteUser(id) {
    if (confirm('Delete this user account?')) {
        await apiCall(`/users/${id}`, 'DELETE');
        showToast('User deleted', 'success');
        renderAdminSection();
    }
}

async function adminReviewJob(id, status) {
    let reason = '';
    if (status === 'rejected') {
        reason = prompt('Enter rejection feedback for employer:', 'Incomplete job description or salary details.');
        if (!reason) return;
    }
    await apiCall(`/jobs/${id}/approval`, 'PATCH', { approvalStatus: status, rejectionReason: reason });
    showToast(`Job ${status}!`, 'success');
    renderAdminSection();
}

async function adminReviewProviderApp(id, decision) {
    const notes = decision === 'approved'
        ? 'Verified company credentials and approved Job Provider privileges.'
        : (prompt('Enter reason for rejecting this provider application:', 'Unable to verify company details.') || '');
    await apiCall(`/provider-applications/${id}/review`, 'PATCH', { status: decision, adminNotes: notes });
    showToast(`Provider application ${decision}!`, 'success');
    renderAdminSection();
}

async function saveAdminSettingsForm(e) {
    e.preventDefault();
    await apiCall('/settings', 'PUT', {
        portalName: document.getElementById('as-name').value,
        supportEmail: document.getElementById('as-email').value,
        allowNewRegistrations: document.getElementById('as-reg').checked,
        autoApproveJobs: document.getElementById('as-auto').checked
    });
    showToast('System settings updated!', 'success');
}
