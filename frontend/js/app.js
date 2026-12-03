const state = {
    token: localStorage.getItem('teamup_token') || null,
    user: null,
    events: [],
    currentEventId: null,
    candidates: [],
    matches: [],
    activeMatch: null,
    teams: [],
    stompClient: null,
    stompSub: null,
    swiping: false
};

async function api(path, options = {}) {
    const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
    if (state.token) headers['Authorization'] = `Bearer ${state.token}`;
    const res = await fetch(path, { ...options, headers });
    if (res.status === 204) return null;
    const text = await res.text();
    const data = text ? JSON.parse(text) : null;
    if (!res.ok) {
        throw new Error((data && (data.error || data.message)) || `Request failed (${res.status})`);
    }
    return data;
}

function toast(msg, type = 'success') {
    const el = document.createElement('div');
    el.className = `toast ${type}`;
    el.textContent = msg;
    document.getElementById('toast-container').appendChild(el);
    setTimeout(() => el.remove(), 3500);
}

// --- Auth ---
function switchAuthTab(tab) {
    document.getElementById('tab-login').classList.toggle('active', tab === 'login');
    document.getElementById('tab-register').classList.toggle('active', tab === 'register');
    document.getElementById('login-form').classList.toggle('hidden', tab !== 'login');
    document.getElementById('register-form').classList.toggle('hidden', tab !== 'register');
}

async function handleLogin(e) {
    e.preventDefault();
    try {
        const res = await api('/api/auth/login', {
            method: 'POST',
            body: JSON.stringify({
                email: document.getElementById('login-email').value,
                password: document.getElementById('login-password').value
            })
        });
        onAuthenticated(res);
    } catch (err) { toast(err.message, 'error'); }
}

async function quickLogin(email) {
    document.getElementById('login-email').value = email;
    document.getElementById('login-password').value = 'Password123!';
    try {
        const res = await api('/api/auth/login', {
            method: 'POST',
            body: JSON.stringify({ email, password: 'Password123!' })
        });
        onAuthenticated(res);
    } catch (err) { toast(err.message, 'error'); }
}

async function handleRegister(e) {
    e.preventDefault();
    try {
        const res = await api('/api/auth/register', {
            method: 'POST',
            body: JSON.stringify({
                fullName: document.getElementById('reg-name').value,
                email: document.getElementById('reg-email').value,
                password: document.getElementById('reg-password').value,
                role: document.getElementById('reg-role').value
            })
        });
        onAuthenticated(res);
        toast('Account created!');
    } catch (err) { toast(err.message, 'error'); }
}

function onAuthenticated(res) {
    state.token = res.token;
    state.user = res.user;
    localStorage.setItem('teamup_token', res.token);
    bootApp();
}

function logout() {
    state.token = null;
    state.user = null;
    localStorage.removeItem('teamup_token');
    if (state.stompClient) state.stompClient.disconnect();
    document.getElementById('app-shell').classList.add('hidden');
    document.getElementById('auth-screen').classList.remove('hidden');
}

// --- Boot ---
async function bootApp() {
    try {
        if (!state.user) state.user = await api('/api/auth/me');
        document.getElementById('auth-screen').classList.add('hidden');
        document.getElementById('app-shell').classList.remove('hidden');
        document.getElementById('user-pill').textContent = `${state.user.fullName} (${state.user.role})`;
        document.getElementById('nav-admin').classList.toggle('hidden', state.user.role !== 'ADMIN');

        await loadEvents();
        connectWebSocket();
        await onEventChange();
    } catch {
        logout();
    }
}

async function loadEvents() {
    state.events = await api('/api/events');
    const sel = document.getElementById('event-selector');
    sel.innerHTML = state.events.map(ev => `<option value="${ev.id}">${ev.title}</option>`).join('');
    if (state.events.length > 0 && !state.currentEventId) {
        state.currentEventId = state.events[0].id;
    }
    sel.value = state.currentEventId;
}

async function onEventChange() {
    state.currentEventId = Number(document.getElementById('event-selector').value);
    await Promise.all([loadCandidates(), loadMatches(), loadTeamsAndInvites(), loadProfile(), loadBlockedUsers()]);
    if (state.user.role === 'ADMIN') loadAdminReports();
}

function showView(name) {
    document.querySelectorAll('.view').forEach(v => v.classList.add('hidden'));
    const target = document.getElementById(`view-${name}`);
    target.classList.remove('hidden');
    document.querySelectorAll('.nav-btn').forEach(b => b.classList.toggle('active', b.dataset.view === name));
}

// --- Discover & Swipe ---
async function loadCandidates() {
    if (!state.currentEventId) return;
    state.candidates = await api(`/api/events/${state.currentEventId}/candidates`);
    renderSwipeDeck();
}

function renderSwipeDeck() {
    const stage = document.getElementById('swipe-stage');
    const controls = document.getElementById('swipe-controls');
    if (state.candidates.length === 0) {
        stage.innerHTML = `<div class="empty-state">No more candidates in this hackathon right now. Check back soon or update your profile!</div>`;
        controls.classList.add('hidden');
        return;
    }
    controls.classList.remove('hidden');
    const c = state.candidates[0];
    const initials = c.displayName.split(' ').map(p => p[0]).join('').slice(0, 2).toUpperCase();
    const theyBringSet = new Set(c.complementarySkillsTheyBring.map(s => s.toLowerCase()));

    stage.innerHTML = `
        <div class="candidate-card" id="active-card">
            <div class="swipe-stamp like" id="stamp-like">LIKE</div>
            <div class="swipe-stamp pass" id="stamp-pass">PASS</div>
            <div class="card-top">
                <div style="display:flex;gap:0.85rem;align-items:center;">
                    <div class="avatar">${initials}</div>
                    <div>
                        <h3>${escapeHtml(c.displayName)}</h3>
                        <div class="muted">${escapeHtml(c.primaryRole)} • ${c.availabilityHours}h • ${escapeHtml(c.timezone)}</div>
                    </div>
                </div>
                <span class="score-pill">${c.compatibilityScore}% Match</span>
            </div>

            <p style="margin-top:0.85rem;font-weight:600;">${escapeHtml(c.headline || '')}</p>
            <p class="muted" style="margin-top:0.35rem;">${escapeHtml(c.bio || '')}</p>

            <div class="explanation-box">
                <strong>Why you match:</strong> ${escapeHtml(c.explanation)}
            </div>

            <div>
                <div class="muted">Skills</div>
                <div class="tag-row">
                    ${c.skills.map(s => `<span class="tag ${theyBringSet.has(s.toLowerCase()) ? 'highlight' : ''}">${escapeHtml(s)}</span>`).join('')}
                </div>
            </div>

            <div style="margin-top:0.75rem;">
                <div class="muted">Looking for</div>
                <div class="tag-row">
                    ${c.desiredSkills.map(s => `<span class="tag">${escapeHtml(s)}</span>`).join('')}
                </div>
            </div>

            <div class="card-footer-safety">
                <span class="muted">Slots: ${c.availabilitySlots.join(', ')}</span>
                <div>
                    <button class="btn btn-ghost btn-sm danger-text" onclick="blockCandidate(${c.userId})">Block</button>
                    <button class="btn btn-ghost btn-sm danger-text" onclick="openReportModal(${c.userId})">Report</button>
                </div>
            </div>
        </div>
    `;
    attachTouchDrag(document.getElementById('active-card'));
}

function attachTouchDrag(card) {
    let startX = 0, currentX = 0, dragging = false;
    const likeStamp = document.getElementById('stamp-like');
    const passStamp = document.getElementById('stamp-pass');

    card.addEventListener('pointerdown', (e) => {
        if (e.target.closest('button') || state.swiping) return;
        dragging = true;
        startX = e.clientX;
        card.style.transition = 'none';
        card.setPointerCapture(e.pointerId);
    });
    card.addEventListener('pointermove', (e) => {
        if (!dragging) return;
        currentX = e.clientX - startX;
        card.style.transform = `translateX(${currentX}px) rotate(${currentX * 0.045}deg)`;
        const ratio = Math.min(1, Math.abs(currentX) / 90);
        if (currentX > 0) {
            likeStamp.style.opacity = ratio;
            passStamp.style.opacity = 0;
        } else {
            passStamp.style.opacity = ratio;
            likeStamp.style.opacity = 0;
        }
    });
    card.addEventListener('pointerup', () => {
        if (!dragging) return;
        dragging = false;
        card.style.transition = '';
        if (currentX > 90) swipeCurrent('LIKE');
        else if (currentX < -90) swipeCurrent('PASS');
        else {
            card.style.transform = '';
            likeStamp.style.opacity = 0;
            passStamp.style.opacity = 0;
        }
        currentX = 0;
    });
}

async function swipeCurrent(direction) {
    if (state.candidates.length === 0 || state.swiping) return;
    state.swiping = true;
    const target = state.candidates[0];
    const card = document.getElementById('active-card');
    if (card) {
        const stamp = document.getElementById(direction === 'LIKE' ? 'stamp-like' : 'stamp-pass');
        if (stamp) stamp.style.opacity = 1;
        card.classList.add(direction === 'LIKE' ? 'swipe-out-right' : 'swipe-out-left');
    }

    try {
        const [res] = await Promise.all([
            api('/api/swipes', {
                method: 'POST',
                body: JSON.stringify({
                    eventId: state.currentEventId,
                    targetUserId: target.userId,
                    direction
                })
            }),
            new Promise(r => setTimeout(r, 240))
        ]);
        state.candidates.shift();
        renderSwipeDeck();
        if (res.matched) {
            toast(`It's a Match with ${target.displayName}!`);
            await loadMatches();
        }
    } catch (err) {
        if (card) card.classList.remove('swipe-out-right', 'swipe-out-left');
        toast(err.message, 'error');
    } finally {
        state.swiping = false;
    }
}

document.addEventListener('keydown', (e) => {
    const discoverVisible = !document.getElementById('view-discover').classList.contains('hidden');
    const authHidden = document.getElementById('auth-screen').classList.contains('hidden');
    if (!authHidden || !discoverVisible || document.activeElement.tagName === 'INPUT' || document.activeElement.tagName === 'TEXTAREA') return;
    if (e.key === 'ArrowRight' || e.key === 'd' || e.key === 'D') swipeCurrent('LIKE');
    if (e.key === 'ArrowLeft' || e.key === 'a' || e.key === 'A') swipeCurrent('PASS');
});

// --- Matches & WebSocket Chat ---
async function loadMatches() {
    state.matches = await api(`/api/matches?eventId=${state.currentEventId}`);
    const badge = document.getElementById('match-badge');
    badge.textContent = state.matches.length;
    badge.classList.toggle('hidden', state.matches.length === 0);

    const list = document.getElementById('match-list');
    if (state.matches.length === 0) {
        list.innerHTML = `<div class="muted">No matches yet. Like teammates in Discover!</div>`;
        return;
    }
    list.innerHTML = state.matches.map(m => `
        <div class="match-item ${state.activeMatch && state.activeMatch.matchId === m.matchId ? 'active' : ''}" onclick="openMatchChat(${m.matchId})">
            <strong>${escapeHtml(m.peerDisplayName)}</strong>
            <div class="muted">${escapeHtml(m.peerPrimaryRole)}</div>
        </div>
    `).join('');
}

function connectWebSocket() {
    if (typeof SockJS === 'undefined' || typeof Stomp === 'undefined') return;
    const sock = new SockJS('/ws');
    const client = Stomp.over(sock);
    client.debug = null;
    client.connect({ Authorization: `Bearer ${state.token}` }, () => {
        state.stompClient = client;
    });
}

async function openMatchChat(matchId) {
    state.activeMatch = state.matches.find(m => m.matchId === matchId);
    if (!state.activeMatch) return;
    await loadMatches();
    document.getElementById('chat-empty').classList.add('hidden');
    document.getElementById('chat-active').classList.remove('hidden');
    document.getElementById('chat-peer-name').textContent = state.activeMatch.peerDisplayName;
    document.getElementById('chat-peer-role').textContent = `${state.activeMatch.peerPrimaryRole} • ${state.activeMatch.peerSkills.join(', ')}`;

    const msgs = await api(`/api/matches/${matchId}/messages`);
    const container = document.getElementById('chat-messages');
    container.innerHTML = '';
    msgs.forEach(appendChatMessage);

    if (state.stompSub) state.stompSub.unsubscribe();
    if (state.stompClient && state.stompClient.connected) {
        state.stompSub = state.stompClient.subscribe(`/topic/matches/${matchId}/chat`, (frame) => {
            appendChatMessage(JSON.parse(frame.body));
        });
    }
}

function appendChatMessage(msg) {
    const container = document.getElementById('chat-messages');
    const mine = msg.senderId === state.user.id;
    const div = document.createElement('div');
    div.className = `msg ${mine ? 'mine' : 'theirs'}`;
    div.innerHTML = `<div>${escapeHtml(msg.content)}</div><div class="msg-meta">${escapeHtml(msg.senderName)}</div>`;
    container.appendChild(div);
    container.scrollTop = container.scrollHeight;
}

async function sendChatMessage(e) {
    e.preventDefault();
    if (!state.activeMatch) return;
    const input = document.getElementById('chat-input');
    const content = input.value.trim();
    if (!content) return;
    input.value = '';

    if (state.stompClient && state.stompClient.connected) {
        state.stompClient.send(`/app/matches/${state.activeMatch.matchId}/chat`, {}, JSON.stringify({ content }));
    } else {
        const saved = await api(`/api/matches/${state.activeMatch.matchId}/messages`, {
            method: 'POST',
            body: JSON.stringify({ content })
        });
        appendChatMessage(saved);
    }
}

// --- Teams & Invitations ---
async function loadTeamsAndInvites() {
    const [teams, invites] = await Promise.all([
        api(`/api/events/${state.currentEventId}/teams`),
        api('/api/invitations/me')
    ]);
    state.teams = teams;

    const teamInvitesMap = {};
    for (const t of teams) {
        if (t.captainId === state.user.id) {
            try {
                teamInvitesMap[t.id] = await api(`/api/teams/${t.id}/invitations`);
            } catch { teamInvitesMap[t.id] = []; }
        }
    }

    document.getElementById('teams-list').innerHTML = teams.length === 0
        ? '<div class="muted">No teams created yet for this event.</div>'
        : teams.map(t => {
            const isCaptain = t.captainId === state.user.id;
            const isMember = t.members.some(m => m.userId === state.user.id);
            const sentPending = (teamInvitesMap[t.id] || []).filter(i => i.status === 'PENDING');
            return `
            <div class="item-card">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:0.5rem;">
                    <strong>${escapeHtml(t.name)}</strong>
                    <div style="display:flex;gap:0.4rem;align-items:center;">
                        <span class="tag">${t.currentSize} / ${t.maxSize} members</span>
                        ${isMember ? `<button class="btn btn-ghost btn-sm danger-text" onclick="leaveTeam(${t.id})">Leave</button>` : ''}
                    </div>
                </div>
                <p class="muted" style="margin:0.3rem 0 0.6rem;">${escapeHtml(t.description || '')}</p>
                <div class="stack" style="gap:0.35rem;">
                    ${t.members.map(m => `
                        <div style="display:flex;justify-content:space-between;align-items:center;font-size:0.85rem;">
                            <span>${escapeHtml(m.fullName)} (${escapeHtml(m.primaryRole)}) ${m.roleInTeam === 'CAPTAIN' ? '★ Captain' : ''}</span>
                            ${isCaptain && m.userId !== state.user.id ? `<button class="btn btn-secondary btn-sm" onclick="transferCaptain(${t.id}, ${m.userId})">Make Captain</button>` : ''}
                        </div>
                    `).join('')}
                </div>
                ${isCaptain && sentPending.length > 0 ? `
                    <div class="sub-section">
                        <div class="muted" style="margin-bottom:0.35rem;">Pending Sent Invitations</div>
                        ${sentPending.map(inv => `
                            <div style="display:flex;justify-content:space-between;align-items:center;font-size:0.84rem;margin-top:0.25rem;">
                                <span>${escapeHtml(inv.inviteeName)}</span>
                                <button class="btn btn-ghost btn-sm danger-text" onclick="cancelInvitation(${inv.id})">Cancel</button>
                            </div>
                        `).join('')}
                    </div>
                ` : ''}
            </div>`;
        }).join('');

    document.getElementById('invitations-list').innerHTML = invites.length === 0
        ? '<div class="muted">No team invitations yet.</div>'
        : invites.map(inv => `
            <div class="item-card">
                <div><strong>${escapeHtml(inv.teamName)}</strong> — invited by ${escapeHtml(inv.inviterName)}</div>
                <div class="muted" style="margin:0.25rem 0;">Status: ${inv.status}${inv.message ? ' • ' + escapeHtml(inv.message) : ''}</div>
                ${inv.status === 'PENDING' ? `
                    <div style="display:flex;gap:0.5rem;margin-top:0.5rem;">
                        <button class="btn btn-primary btn-sm" onclick="respondInvite(${inv.id}, 'accept')">Accept</button>
                        <button class="btn btn-ghost btn-sm" onclick="respondInvite(${inv.id}, 'decline')">Decline</button>
                    </div>
                ` : ''}
            </div>
        `).join('');
}

function toggleCreateTeamForm() {
    document.getElementById('create-team-form').classList.toggle('hidden');
}

async function handleCreateTeam(e) {
    e.preventDefault();
    try {
        await api('/api/teams', {
            method: 'POST',
            body: JSON.stringify({
                eventId: state.currentEventId,
                name: document.getElementById('team-name').value,
                description: document.getElementById('team-desc').value,
                maxSize: Number(document.getElementById('team-maxsize').value)
            })
        });
        toggleCreateTeamForm();
        toast('Team created!');
        await loadTeamsAndInvites();
    } catch (err) { toast(err.message, 'error'); }
}

async function inviteChatPeerToTeam() {
    if (!state.activeMatch) return;
    const myTeam = state.teams.find(t => t.captainId === state.user.id);
    if (!myTeam) {
        toast('Create a team first (or become a captain) to send invitations.', 'error');
        return;
    }
    try {
        await api(`/api/teams/${myTeam.id}/invitations`, {
            method: 'POST',
            body: JSON.stringify({
                inviteeId: state.activeMatch.peerUserId,
                message: `Join ${myTeam.name}!`
            })
        });
        toast(`Invitation sent to ${state.activeMatch.peerDisplayName}`);
        await loadTeamsAndInvites();
    } catch (err) { toast(err.message, 'error'); }
}

async function respondInvite(id, action) {
    try {
        await api(`/api/invitations/${id}/${action}`, { method: 'POST' });
        toast(`Invitation ${action}ed`);
        await loadTeamsAndInvites();
    } catch (err) { toast(err.message, 'error'); }
}

async function cancelInvitation(id) {
    try {
        await api(`/api/invitations/${id}/cancel`, { method: 'POST' });
        toast('Invitation cancelled');
        await loadTeamsAndInvites();
    } catch (err) { toast(err.message, 'error'); }
}

async function leaveTeam(teamId) {
    try {
        await api(`/api/teams/${teamId}/leave`, { method: 'POST' });
        toast('Left the team');
        await loadTeamsAndInvites();
    } catch (err) { toast(err.message, 'error'); }
}

async function transferCaptain(teamId, newCaptainUserId) {
    try {
        await api(`/api/teams/${teamId}/transfer-captain`, {
            method: 'POST',
            body: JSON.stringify({ newCaptainUserId })
        });
        toast('Captaincy transferred!');
        await loadTeamsAndInvites();
    } catch (err) { toast(err.message, 'error'); }
}

// --- Profile & Blocked Users ---
async function loadProfile() {
    const p = await api(`/api/events/${state.currentEventId}/profiles/me`);
    document.getElementById('prof-name').value = p ? p.displayName : state.user.fullName;
    document.getElementById('prof-role').value = p ? p.primaryRole : 'Full Stack';
    document.getElementById('prof-headline').value = p?.headline || '';
    document.getElementById('prof-bio').value = p?.bio || '';
    document.getElementById('prof-skills').value = p?.skills || '';
    document.getElementById('prof-desired').value = p?.desiredSkills || '';
    document.getElementById('prof-hours').value = p?.availabilityHours || 24;
    document.getElementById('prof-slots').value = p?.availabilitySlots || 'MORNING,AFTERNOON,EVENING';
    document.getElementById('prof-tz').value = p?.timezone || 'UTC+5:30';
    document.getElementById('prof-github').value = p?.githubUrl || '';
}

async function saveProfile(e) {
    e.preventDefault();
    try {
        await api(`/api/events/${state.currentEventId}/profiles/me`, {
            method: 'PUT',
            body: JSON.stringify({
                displayName: document.getElementById('prof-name').value,
                primaryRole: document.getElementById('prof-role').value,
                headline: document.getElementById('prof-headline').value,
                bio: document.getElementById('prof-bio').value,
                skills: document.getElementById('prof-skills').value,
                desiredSkills: document.getElementById('prof-desired').value,
                availabilityHours: Number(document.getElementById('prof-hours').value),
                availabilitySlots: document.getElementById('prof-slots').value,
                timezone: document.getElementById('prof-tz').value,
                githubUrl: document.getElementById('prof-github').value
            })
        });
        toast('Profile saved! Candidate rankings updated.');
        await loadCandidates();
    } catch (err) { toast(err.message, 'error'); }
}

async function loadBlockedUsers() {
    try {
        const blocks = await api('/api/safety/blocks');
        const list = document.getElementById('blocked-users-list');
        list.innerHTML = blocks.length === 0
            ? '<div class="muted">You have not blocked anyone.</div>'
            : blocks.map(b => `
                <div class="item-card" style="display:flex;justify-content:space-between;align-items:center;">
                    <div>
                        <strong>${escapeHtml(b.fullName)}</strong>
                        <div class="muted">${escapeHtml(b.email)}</div>
                    </div>
                    <button class="btn btn-secondary btn-sm" onclick="unblockUser(${b.userId})">Unblock</button>
                </div>
            `).join('');
    } catch {}
}

async function unblockUser(userId) {
    try {
        await api(`/api/safety/block/${userId}`, { method: 'DELETE' });
        toast('User unblocked.');
        await Promise.all([loadBlockedUsers(), loadCandidates(), loadMatches()]);
    } catch (err) { toast(err.message, 'error'); }
}

// --- Safety (Block & Report) & Admin ---
async function blockCandidate(userId) {
    try {
        await api('/api/safety/block', { method: 'POST', body: JSON.stringify({ targetUserId: userId }) });
        toast('User blocked.');
        await Promise.all([loadCandidates(), loadBlockedUsers()]);
    } catch (err) { toast(err.message, 'error'); }
}

async function blockChatPeer() {
    if (!state.activeMatch) return;
    await blockCandidate(state.activeMatch.peerUserId);
    state.activeMatch = null;
    document.getElementById('chat-active').classList.add('hidden');
    document.getElementById('chat-empty').classList.remove('hidden');
    await loadMatches();
}

function openReportModal(targetId) {
    document.getElementById('report-target-id').value = targetId;
    document.getElementById('report-modal').classList.remove('hidden');
}
function openReportModalForChat() {
    if (state.activeMatch) openReportModal(state.activeMatch.peerUserId);
}
function closeReportModal() {
    document.getElementById('report-modal').classList.add('hidden');
}

async function submitReport(e) {
    e.preventDefault();
    try {
        await api('/api/safety/report', {
            method: 'POST',
            body: JSON.stringify({
                reportedUserId: Number(document.getElementById('report-target-id').value),
                eventId: state.currentEventId,
                reason: document.getElementById('report-reason').value,
                details: document.getElementById('report-details').value
            })
        });
        closeReportModal();
        toast('Report submitted for admin review.');
        if (state.user.role === 'ADMIN') loadAdminReports();
    } catch (err) { toast(err.message, 'error'); }
}

async function createEvent(e) {
    e.preventDefault();
    try {
        await api('/api/events', {
            method: 'POST',
            body: JSON.stringify({
                title: document.getElementById('ev-title').value,
                theme: document.getElementById('ev-theme').value,
                description: document.getElementById('ev-desc').value,
                startDate: document.getElementById('ev-start').value,
                endDate: document.getElementById('ev-end').value,
                maxTeamSize: Number(document.getElementById('ev-max').value)
            })
        });
        toast('Event created!');
        await loadEvents();
    } catch (err) { toast(err.message, 'error'); }
}

async function loadAdminReports() {
    try {
        const reports = await api('/api/admin/reports');
        document.getElementById('admin-reports-list').innerHTML = reports.length === 0
            ? '<div class="muted">No safety reports.</div>'
            : reports.map(r => `
                <div class="item-card">
                    <div><strong>${escapeHtml(r.reason)}</strong> — ${escapeHtml(r.reportedName)} (${r.status})</div>
                    <div class="muted">Reported by ${escapeHtml(r.reporterName)}${r.details ? ' • ' + escapeHtml(r.details) : ''}</div>
                    <div style="display:flex;gap:0.45rem;margin-top:0.55rem;flex-wrap:wrap;">
                        ${r.status === 'OPEN' ? `<button class="btn btn-secondary btn-sm" onclick="resolveReport(${r.id})">Mark Resolved</button>` : ''}
                        <button class="btn ${r.reportedEnabled ? 'btn-danger' : 'btn-secondary'} btn-sm" onclick="toggleUserStatus(${r.reportedId}, ${!r.reportedEnabled})">
                            ${r.reportedEnabled ? 'Suspend Account' : 'Reactivate Account'}
                        </button>
                    </div>
                </div>
            `).join('');
    } catch {}
}

async function resolveReport(id) {
    await api(`/api/admin/reports/${id}`, { method: 'PATCH', body: JSON.stringify({ status: 'RESOLVED' }) });
    toast('Report marked resolved.');
    await loadAdminReports();
}

async function toggleUserStatus(userId, enabled) {
    try {
        await api(`/api/admin/users/${userId}/status`, {
            method: 'PATCH',
            body: JSON.stringify({ enabled })
        });
        toast(enabled ? 'Account reactivated.' : 'Account suspended.');
        await loadAdminReports();
    } catch (err) { toast(err.message, 'error'); }
}

function escapeHtml(str) {
    return String(str || '').replace(/[&<>"']/g, s => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[s]));
}

if (state.token) bootApp();
