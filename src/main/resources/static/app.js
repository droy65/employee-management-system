const $ = (s) => document.querySelector(s);
const $$ = (s) => [...document.querySelectorAll(s)];

let currentUser = null;
let authMode = 'login';
let employees = [];
let attendanceRecords = [];
let leaveRecords = [];
let announcements = [];
let pendingConfirmFn = null;

const todayStr = new Date().toISOString().slice(0, 10);
$('#today').textContent = new Date().toLocaleDateString(undefined, {
  weekday: 'short', month: 'short', day: 'numeric', year: 'numeric'
});
$('#attendance-date').value = todayStr;

function esc(value = '') {
  return String(value ?? '').replace(/[&<>"']/g, (c) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[c]));
}

function toast(message, isError = false) {
  const el = $('#toast');
  el.textContent = message;
  el.classList.toggle('error', isError);
  el.classList.add('show');
  setTimeout(() => el.classList.remove('show'), 3200);
}

function isAdmin() {
  return currentUser?.role === 'ROLE_ADMIN';
}

const nativeFetch = window.fetch;
window.fetch = (url, opts = {}) => {
  const token = sessionStorage.getItem('basicAuth');
  const nextOpts = { ...opts };
  if (
    token &&
    String(url).startsWith('/api/') &&
    !url.includes('/api/auth/register') &&
    !url.includes('/api/auth/bootstrap-admin') &&
    !url.includes('/api/auth/status')
  ) {
    nextOpts.headers = { ...(opts.headers || {}), Authorization: 'Basic ' + token };
  }
  return nativeFetch(url, nextOpts);
};

async function api(url, opts = {}) {
  const headers = { 'Content-Type': 'application/json', ...(opts.headers || {}) };
  const res = await fetch(url, { ...opts, headers, credentials: 'same-origin' });
  let data = {};
  try {
    data = await res.json();
  } catch {
    data = {};
  }
  if (!res.ok) {
    const fieldMsg = data.fieldErrors ? Object.values(data.fieldErrors)[0] : null;
    throw new Error(fieldMsg || data.message || data.error || `Request failed (${res.status})`);
  }
  return data;
}

/* ---------------- Auth & Navigation ---------------- */

async function checkAuthStatus() {
  try {
    const status = await api('/api/auth/status');
    $('#bootstrap-banner').classList.toggle('hidden', !status.needsBootstrap);
    if (status.needsBootstrap) {
      setAuthMode('admin');
    }
  } catch {
    // ignore if backend starting
  }
}

function setAuthMode(mode) {
  authMode = mode;
  $$('.tab').forEach((t) => t.classList.toggle('selected', t.dataset.auth === mode));
  $('#register-fields').classList.toggle('hidden', mode !== 'register');
  $('#admin-name-field').classList.toggle('hidden', mode !== 'admin');

  const titles = {
    login: ['Welcome back', 'Enter your work credentials to continue.', 'Sign In'],
    register: ['Create employee account', 'Register your profile to access attendance and leave tools.', 'Create Account'],
    admin: ['Initialize administrator', 'Available once before the first account is created.', 'Create Administrator']
  };
  const [title, desc, btn] = titles[mode];
  $('#auth-title').textContent = title;
  $('#auth-desc').textContent = desc;
  $('#auth-submit').textContent = btn;
  $('#auth-message').textContent = '';
}

$$('.tab').forEach((t) => (t.onclick = () => setAuthMode(t.dataset.auth)));

$('#toggle-pw').onclick = () => {
  const input = $('#auth-password');
  const show = input.type === 'password';
  input.type = show ? 'text' : 'password';
  $('#toggle-pw').textContent = show ? 'Hide' : 'Show';
};

$('#auth-form').onsubmit = async (e) => {
  e.preventDefault();
  const form = new FormData(e.target);
  const v = Object.fromEntries(form);
  $('#auth-message').textContent = '';

  try {
    if (authMode === 'login') {
      const token = btoa(`${v.email}:${v.password}`);
      const res = await nativeFetch('/api/auth/me', {
        headers: { Authorization: 'Basic ' + token },
        credentials: 'same-origin'
      });
      if (!res.ok) throw new Error('Incorrect email or password.');
      const me = await res.json();
      sessionStorage.setItem('basicAuth', token);
      showApp(me);
    } else if (authMode === 'register') {
      const payload = {
        name: v.name,
        email: v.email,
        password: v.password,
        department: v.department,
        designation: v.designation,
        phone: v.phone,
        location: v.location
      };
      const res = await api('/api/auth/register', { method: 'POST', body: JSON.stringify(payload) });
      toast(res.message);
      setAuthMode('login');
      e.target.reset();
    } else {
      const res = await api('/api/auth/bootstrap-admin', {
        method: 'POST',
        body: JSON.stringify({ email: v.email, password: v.password, name: v.adminName })
      });
      toast(res.message);
      $('#bootstrap-banner').classList.add('hidden');
      setAuthMode('login');
    }
  } catch (err) {
    $('#auth-message').textContent = err.message;
  }
};

function showAuth() {
  currentUser = null;
  $('#auth-view').classList.remove('hidden');
  $('#app-view').classList.add('hidden');
  $('#main-nav').classList.add('hidden');
  $('#logout').classList.add('hidden');
  $('#header-add').classList.add('hidden');
  $('#role-badge').classList.add('hidden');
  $('#user-name').textContent = 'Guest';
  $('#user-role').textContent = 'Sign in required';
  $('#avatar').textContent = 'G';
  $('#page-title').textContent = 'Welcome to PeopleDesk';
  checkAuthStatus();
}

function showApp(me) {
  currentUser = me;
  $('#auth-view').classList.add('hidden');
  $('#app-view').classList.remove('hidden');
  $('#main-nav').classList.remove('hidden');
  $('#logout').classList.remove('hidden');
  $('#role-badge').classList.remove('hidden');

  const roleName = me.role.replace('ROLE_', '');
  $('#role-badge').textContent = roleName;
  $('#user-name').textContent = me.name || me.email;
  $('#user-role').textContent = me.designation ? `${roleName} · ${me.designation}` : roleName;
  $('#avatar').textContent = (me.name || me.email || 'U')[0].toUpperCase();
  $('#welcome-heading').textContent = `Welcome back, ${(me.name || 'Team').split(' ')[0]}.`;

  $('#header-add').classList.toggle('hidden', !isAdmin());
  $$('.admin-only').forEach((el) => el.classList.toggle('hidden', !isAdmin()));

  // Non-admin employees submit leaves only for themselves
  $('#leave-emp-wrap').classList.toggle('hidden', !isAdmin());
  $('#quick-checkin-box').classList.toggle('hidden', !me.employeeId);
  $('#self-attendance-panel').classList.toggle('hidden', !me.employeeId);

  updateLeaveBalancesUI(me);
  go('dashboard');
  loadAllData();
}

function updateLeaveBalancesUI(me) {
  $('#bal-annual').textContent = me.annualLeaveBalance ?? 18;
  $('#bal-sick').textContent = me.sickLeaveBalance ?? 10;
  $('#bal-casual').textContent = me.casualLeaveBalance ?? 8;
}

function go(page) {
  $$('.page').forEach((p) => p.classList.add('hidden'));
  $(`#${page}-page`).classList.remove('hidden');
  $$('.nav').forEach((n) => n.classList.toggle('active', n.dataset.page === page));

  const titles = {
    dashboard: 'Dashboard',
    employees: 'Employee Directory',
    attendance: 'Attendance Tracking',
    leaves: 'Leave Management',
    announcements: 'Announcements & Holidays',
    profile: 'My Profile & Security'
  };
  $('#page-title').textContent = titles[page] || 'PeopleDesk';
  closeMobileMenu();
}

$$('.nav').forEach((n) => (n.onclick = () => go(n.dataset.page)));
$$('[data-goto]').forEach((n) => (n.onclick = () => go(n.dataset.goto)));

function closeMobileMenu() {
  $('#sidebar').classList.remove('open');
  $('#sidebar-backdrop').classList.add('hidden');
}
$('#menu-toggle').onclick = () => {
  $('#sidebar').classList.add('open');
  $('#sidebar-backdrop').classList.remove('hidden');
};
$('#sidebar-backdrop').onclick = closeMobileMenu;

$('#logout').onclick = () => {
  sessionStorage.removeItem('basicAuth');
  showAuth();
  toast('Signed out safely');
};

/* ---------------- Data Loading ---------------- */

async function loadAllData() {
  try {
    await Promise.all([
      loadDashboardSummary(),
      loadEmployees(),
      loadDepartments(),
      loadAttendance(),
      loadLeaves(),
      loadAnnouncements(),
      loadMyProfile()
    ]);
  } catch (err) {
    toast(err.message, true);
  }
}

async function loadDashboardSummary() {
  const s = await api('/api/dashboard/summary');
  $('#stat-employees').textContent = s.totalEmployees;
  $('#stat-active-sub').textContent = `${s.activeEmployees} active in directory`;
  $('#stat-present').textContent = s.presentToday;
  $('#stat-rate-sub').textContent = `${s.attendanceRatePercent}% attendance rate`;
  $('#stat-remote').textContent = s.remoteToday;
  $('#stat-pending').textContent = s.pendingLeaves;
  $('#stat-onleave-sub').textContent = `${s.onLeaveEmployees} currently on leave`;

  renderDepartmentChart(s.departments || []);
  renderTrendChart(s.attendanceTrend || []);
}

function renderDepartmentChart(departments) {
  const container = $('#dept-chart');
  if (!departments.length) {
    container.innerHTML = '<div class="empty">No department data yet. Add employees or load sample data.</div>';
    return;
  }
  const max = Math.max(...departments.map((d) => d.headcount), 1);
  container.innerHTML = `<div class="dept-bars">${departments.map((d) => {
    const pct = Math.round((d.headcount / max) * 100);
    const salaryNote = d.averageSalary != null ? ` · Avg ₹${Number(d.averageSalary).toLocaleString('en-IN')}` : '';
    return `
      <div>
        <div class="dept-row-head">
          <span>${esc(d.department)}</span>
          <span>${d.headcount} people (${d.activeCount} active${salaryNote})</span>
        </div>
        <div class="bar-track"><div class="bar-fill" style="width:${pct}%"></div></div>
      </div>`;
  }).join('')}</div>`;
}

function renderTrendChart(points) {
  const container = $('#trend-chart');
  if (!points.length) {
    container.innerHTML = '<div class="empty">No attendance logs in the last 7 days.</div>';
    return;
  }
  const totals = points.map((p) => p.presentCount + p.remoteCount + p.absentCount + p.halfDayCount);
  const max = Math.max(...totals, 1);

  container.innerHTML = `<div class="trend-bars">${points.map((p) => {
    const total = p.presentCount + p.remoteCount + p.absentCount + p.halfDayCount;
    const hTotal = Math.max(Math.round((total / max) * 130), 6);
    const pH = total ? Math.round((p.presentCount / total) * hTotal) : 0;
    const rH = total ? Math.round((p.remoteCount / total) * hTotal) : 0;
    const aH = total ? Math.max(hTotal - pH - rH, 0) : 0;
    const label = p.date.slice(5);
    return `
      <div class="trend-col" title="${esc(p.date)}: ${p.presentCount} present, ${p.remoteCount} remote, ${p.absentCount} absent">
        <div class="trend-stack" style="height:${hTotal}px">
          <div class="seg-present" style="height:${pH}px"></div>
          <div class="seg-remote" style="height:${rH}px"></div>
          <div class="seg-absent" style="height:${aH}px"></div>
        </div>
        <span class="trend-label">${esc(label)}</span>
      </div>`;
  }).join('')}</div>`;
}

/* ---------------- Employees ---------------- */

async function loadDepartments() {
  const depts = await api('/api/employees/departments');
  const select = $('#filter-department');
  const prev = select.value;
  select.innerHTML = `<option value="">All Departments</option>` +
    depts.map((d) => `<option value="${esc(d)}">${esc(d)}</option>`).join('');
  if (prev) select.value = prev;
}

async function loadEmployees() {
  const params = new URLSearchParams();
  const q = $('#employee-search').value.trim();
  const dept = $('#filter-department').value;
  const status = $('#filter-status').value;
  const type = $('#filter-type').value;
  const [sortBy, sortDir] = ($('#filter-sort').value || 'id:desc').split(':');

  if (q) params.set('q', q);
  if (dept) params.set('department', dept);
  if (status) params.set('status', status);
  if (type) params.set('employmentType', type);
  params.set('sortBy', sortBy);
  params.set('sortDir', sortDir);

  employees = await api(`/api/employees?${params.toString()}`);
  $('#employee-table').innerHTML = renderEmployeesTable(employees, true);

  if (!q && !dept && !status && !type) {
    $('#recent-employees').innerHTML = renderEmployeesTable(employees.slice(0, 5), false);
    populateEmployeeSelects();
  }
}

function renderEmployeesTable(list, showActions) {
  if (!list.length) return '<div class="empty">No matching employees found.</div>';
  return `
    <table>
      <thead>
        <tr>
          <th>Employee</th>
          <th>Code</th>
          <th>Department &amp; Role</th>
          <th>Location</th>
          <th>Status</th>
          ${showActions ? '<th>Actions</th>' : ''}
        </tr>
      </thead>
      <tbody>
        ${list.map((e) => `
          <tr class="clickable-row" onclick="openEmployeeDrawer(${e.id})">
            <td>
              <div class="person">
                <div class="person-avatar">${esc((e.name || 'E')[0].toUpperCase())}</div>
                <div>
                  <strong>${esc(e.name)}</strong>
                  <small>${esc(e.email)}</small>
                </div>
              </div>
            </td>
            <td><span class="code-chip">${esc(e.employeeCode)}</span></td>
            <td>
              <strong>${esc(e.department)}</strong><br>
              <small class="muted">${esc(e.designation)}</small>
            </td>
            <td>${esc(e.location || 'Headquarters')}</td>
            <td><span class="pill ${esc(e.status.toLowerCase())}">${esc(e.status.replace('_', ' '))}</span></td>
            ${showActions ? `
              <td onclick="event.stopPropagation()">
                <div class="actions">
                  <button class="action-link" onclick="openEmployeeDrawer(${e.id})">View</button>
                  ${isAdmin() ? `
                    <button class="action-link" onclick="editEmployee(${e.id})">Edit</button>
                    <button class="action-link danger" onclick="confirmDeleteEmployee(${e.id})">Delete</button>
                  ` : ''}
                </div>
              </td>
            ` : ''}
          </tr>
        `).join('')}
      </tbody>
    </table>`;
}

function populateEmployeeSelects() {
  ['attendance-employee', 'leave-employee'].forEach((id) => {
    const sel = $(`#${id}`);
    const old = sel.value;
    sel.innerHTML = employees.map((e) =>
      `<option value="${e.id}">${esc(e.name)} (${esc(e.employeeCode)}) — ${esc(e.department)}</option>`
    ).join('');
    if (old) sel.value = old;
  });
}

['employee-search', 'filter-department', 'filter-status', 'filter-type', 'filter-sort'].forEach((id) => {
  const el = $(`#${id}`);
  el.addEventListener(id === 'employee-search' ? 'input' : 'change', loadEmployees);
});

$('#clear-filters-btn').onclick = () => {
  $('#employee-search').value = '';
  $('#filter-department').value = '';
  $('#filter-status').value = '';
  $('#filter-type').value = '';
  $('#filter-sort').value = 'id:desc';
  loadEmployees();
};

$('#export-csv-btn').onclick = async () => {
  try {
    const res = await fetch('/api/employees/export');
    if (!res.ok) throw new Error('Export failed');
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'employees.csv';
    a.click();
    URL.revokeObjectURL(url);
    toast('Downloaded employees.csv');
  } catch (err) {
    toast(err.message, true);
  }
};

window.openEmployeeDrawer = async (id) => {
  try {
    const e = await api(`/api/employees/${id}`);
    $('#drawer-avatar').textContent = (e.name || 'E')[0].toUpperCase();
    $('#drawer-code').textContent = e.employeeCode;
    $('#drawer-name').textContent = e.name;
    $('#drawer-role').textContent = `${e.designation} · ${e.department}`;
    $('#drawer-body').innerHTML = `
      <div class="detail-grid">
        <div class="detail-item"><span>Work Email</span><strong>${esc(e.email)}</strong></div>
        <div class="detail-item"><span>Phone</span><strong>${esc(e.phone)}</strong></div>
        <div class="detail-item"><span>Status</span><strong>${esc(e.status)}</strong></div>
        <div class="detail-item"><span>Engagement</span><strong>${esc(e.employmentType || 'FULL_TIME')}</strong></div>
        <div class="detail-item"><span>Location</span><strong>${esc(e.location || 'Headquarters')}</strong></div>
        <div class="detail-item"><span>Reporting Manager</span><strong>${esc(e.managerName || '—')}</strong></div>
        <div class="detail-item"><span>Joining Date</span><strong>${esc(e.joiningDate)}</strong></div>
        <div class="detail-item"><span>Annual Compensation</span><strong>${e.salary != null ? '₹' + Number(e.salary).toLocaleString('en-IN') : 'Restricted'}</strong></div>
        <div class="detail-item"><span>Annual Leave Balance</span><strong>${e.annualLeaveBalance} days</strong></div>
        <div class="detail-item"><span>Sick / Casual Balance</span><strong>${e.sickLeaveBalance} sick · ${e.casualLeaveBalance} casual</strong></div>
      </div>
    `;
    $('#drawer-backdrop').classList.remove('hidden');
    $('#employee-drawer').classList.remove('hidden');
  } catch (err) {
    toast(err.message, true);
  }
};

$('#close-drawer').onclick = $('#drawer-backdrop').onclick = () => {
  $('#drawer-backdrop').classList.add('hidden');
  $('#employee-drawer').classList.add('hidden');
};

function openEmployeeModal(emp = null) {
  if (!isAdmin()) return;
  const f = $('#employee-form');
  f.reset();
  f.elements.id.value = emp?.id || '';
  f.elements.employeeCode.value = emp?.employeeCode || '';
  f.elements.name.value = emp?.name || '';
  f.elements.email.value = emp?.email || '';
  f.elements.phone.value = emp?.phone || '';
  f.elements.department.value = emp?.department || '';
  f.elements.designation.value = emp?.designation || '';
  f.elements.location.value = emp?.location || 'Headquarters';
  f.elements.managerName.value = emp?.managerName || '';
  f.elements.joiningDate.value = emp?.joiningDate || todayStr;
  f.elements.employmentType.value = emp?.employmentType || 'FULL_TIME';
  f.elements.status.value = emp?.status || 'ACTIVE';
  f.elements.salary.value = emp?.salary ?? '';
  $('#modal-title').textContent = emp ? 'Edit Employee' : 'Add Employee';
  $('#employee-modal').classList.remove('hidden');
}

window.editEmployee = (id) => {
  const emp = employees.find((x) => x.id === id);
  if (emp) openEmployeeModal(emp);
};

$('#add-employee').onclick = () => openEmployeeModal();
$('#header-add').onclick = () => openEmployeeModal();
$('#close-modal').onclick = $('#cancel-modal').onclick = () => $('#employee-modal').classList.add('hidden');

$('#employee-form').onsubmit = async (e) => {
  e.preventDefault();
  const data = Object.fromEntries(new FormData(e.target));
  const id = data.id;
  delete data.id;
  if (!data.salary) data.salary = null;
  if (!data.employeeCode) data.employeeCode = null;

  try {
    await api('/api/employees' + (id ? `/${id}` : ''), {
      method: id ? 'PUT' : 'POST',
      body: JSON.stringify(data)
    });
    $('#employee-modal').classList.add('hidden');
    toast(id ? 'Employee updated' : 'Employee created');
    await loadAllData();
  } catch (err) {
    toast(err.message, true);
  }
};

window.confirmDeleteEmployee = (id) => {
  const emp = employees.find((x) => x.id === id);
  const label = emp ? emp.name : `employee #${id}`;
  openConfirmModal(
    'Delete Employee Record',
    `Are you sure you want to delete ${label}? Their attendance and leave records will also be removed.`,
    async () => {
      await api(`/api/employees/${id}`, { method: 'DELETE' });
      toast('Employee deleted');
      await loadAllData();
    }
  );
};

/* ---------------- Attendance ---------------- */

async function loadAttendance() {
  const params = new URLSearchParams();
  const d = $('#att-filter-date').value;
  const s = $('#att-filter-status').value;
  if (d) params.set('date', d);
  if (s) params.set('status', s);

  const list = await api(`/api/attendance?${params.toString()}`);
  attendanceRecords = list;

  // Check if current user already checked in today
  if (currentUser?.employeeId) {
    const mineToday = list.find((r) => r.employeeId === currentUser.employeeId && r.date === todayStr);
    const checkedIn = Boolean(mineToday);
    const checkedOut = Boolean(mineToday?.checkOutTime);

    $('#quick-checkin-btn').classList.toggle('hidden', checkedIn);
    $('#quick-checkout-btn').classList.toggle('hidden', !checkedIn || checkedOut);
    $('#att-checkin-btn').classList.toggle('hidden', checkedIn);
    $('#att-checkout-btn').classList.toggle('hidden', !checkedIn || checkedOut);

    if (checkedOut) {
      $('#today-att-status').textContent = `Checked in at ${mineToday.checkInTime || '—'} · Checked out at ${mineToday.checkOutTime}`;
    } else if (checkedIn) {
      $('#today-att-status').textContent = `Checked in today at ${mineToday.checkInTime || '—'} (${mineToday.workMode})`;
    } else {
      $('#today-att-status').textContent = 'You have not checked in today.';
    }
  }

  $('#attendance-table').innerHTML = list.length ? `
    <table>
      <thead>
        <tr>
          <th>Employee</th>
          <th>Date</th>
          <th>Status</th>
          <th>Work Mode</th>
          <th>Check-In / Out</th>
          <th>Notes</th>
        </tr>
      </thead>
      <tbody>
        ${list.map((a) => `
          <tr>
            <td><strong>${esc(a.employeeName)}</strong><br><small class="muted">${esc(a.employeeCode)} · ${esc(a.department)}</small></td>
            <td>${esc(a.date)}</td>
            <td><span class="pill ${esc(a.status.toLowerCase())}">${esc(a.status.replace('_', ' '))}</span></td>
            <td><span class="pill ${esc(a.workMode.toLowerCase())}">${esc(a.workMode)}</span></td>
            <td>${esc(a.checkInTime || '—')} → ${esc(a.checkOutTime || '—')}</td>
            <td>${esc(a.notes || '—')}</td>
          </tr>
        `).join('')}
      </tbody>
    </table>` : '<div class="empty">No attendance logs match your filters.</div>';
}

async function performCheckIn(workMode, notes = '') {
  try {
    await api('/api/attendance/check-in', {
      method: 'POST',
      body: JSON.stringify({ workMode, notes })
    });
    toast('Checked in successfully');
    await Promise.all([loadAttendance(), loadDashboardSummary()]);
  } catch (err) {
    toast(err.message, true);
  }
}

async function performCheckOut() {
  try {
    await api('/api/attendance/check-out', { method: 'POST' });
    toast('Checked out successfully');
    await Promise.all([loadAttendance(), loadDashboardSummary()]);
  } catch (err) {
    toast(err.message, true);
  }
}

$('#quick-checkin-btn').onclick = () => performCheckIn($('#quick-work-mode').value);
$('#att-checkin-btn').onclick = () => performCheckIn($('#att-work-mode').value, $('#att-checkin-note').value);
$('#quick-checkout-btn').onclick = performCheckOut;
$('#att-checkout-btn').onclick = performCheckOut;

$('#attendance-form').onsubmit = async (e) => {
  e.preventDefault();
  const data = Object.fromEntries(new FormData(e.target));
  if (!data.checkInTime) data.checkInTime = null;
  if (!data.checkOutTime) data.checkOutTime = null;

  try {
    await api('/api/attendance', { method: 'POST', body: JSON.stringify(data) });
    toast('Attendance saved');
    e.target.reset();
    $('#attendance-date').value = todayStr;
    await Promise.all([loadAttendance(), loadDashboardSummary()]);
  } catch (err) {
    toast(err.message, true);
  }
};

$('#att-filter-date').onchange = loadAttendance;
$('#att-filter-status').onchange = loadAttendance;
$('#att-filter-reset').onclick = () => {
  $('#att-filter-date').value = '';
  $('#att-filter-status').value = '';
  loadAttendance();
};

/* ---------------- Leaves ---------------- */

function updateLeaveDaysPreview() {
  const s = $('#leave-start').value;
  const e = $('#leave-end').value;
  if (!s || !e) {
    $('#leave-days-preview').textContent = 'Select dates';
    return;
  }
  const diff = Math.floor((new Date(e) - new Date(s)) / 86400000) + 1;
  $('#leave-days-preview').textContent = diff > 0 ? `${diff} day(s)` : 'Invalid range';
}
$('#leave-start').onchange = updateLeaveDaysPreview;
$('#leave-end').onchange = updateLeaveDaysPreview;

async function loadLeaves() {
  const status = $('#leave-filter-status').value;
  const q = status ? `?status=${status}` : '';
  leaveRecords = await api(`/api/leaves${q}`);

  $('#leave-table').innerHTML = leaveRecords.length ? `
    <table>
      <thead>
        <tr>
          <th>Employee</th>
          <th>Type</th>
          <th>Dates &amp; Days</th>
          <th>Reason</th>
          <th>Status</th>
          <th>Reviewer Notes</th>
          <th>Action</th>
        </tr>
      </thead>
      <tbody>
        ${leaveRecords.map((l) => `
          <tr>
            <td><strong>${esc(l.employeeName)}</strong><br><small class="muted">${esc(l.department)}</small></td>
            <td><span class="pill ${esc(l.leaveType.toLowerCase())}">${esc(l.leaveType)}</span></td>
            <td>${esc(l.startDate)} → ${esc(l.endDate)}<br><small class="muted">${l.daysCount} day(s)</small></td>
            <td>${esc(l.reason)}</td>
            <td><span class="pill ${esc(l.status.toLowerCase())}">${esc(l.status)}</span></td>
            <td>${l.reviewerComment ? esc(l.reviewerComment) : '<span class="muted">—</span>'}</td>
            <td>
              <div class="actions">
                ${isAdmin() && l.status === 'PENDING' ? `
                  <button class="action-link approve" onclick="openDecisionModal(${l.id}, 'APPROVED')">Approve</button>
                  <button class="action-link danger" onclick="openDecisionModal(${l.id}, 'REJECTED')">Reject</button>
                ` : ''}
                ${l.status === 'PENDING' ? `
                  <button class="action-link" onclick="cancelLeave(${l.id})">Cancel</button>
                ` : '<span class="muted">—</span>'}
              </div>
            </td>
          </tr>
        `).join('')}
      </tbody>
    </table>` : '<div class="empty">No leave requests found.</div>';
}

$('#leave-filter-status').onchange = loadLeaves;

$('#leave-form').onsubmit = async (e) => {
  e.preventDefault();
  const data = Object.fromEntries(new FormData(e.target));
  if (!isAdmin()) delete data.employeeId;

  try {
    await api('/api/leaves', { method: 'POST', body: JSON.stringify(data) });
    toast('Leave request submitted');
    e.target.reset();
    $('#leave-days-preview').textContent = 'Select dates';
    await Promise.all([loadLeaves(), loadDashboardSummary(), refreshMe()]);
  } catch (err) {
    toast(err.message, true);
  }
};

window.openDecisionModal = (id, status) => {
  const leave = leaveRecords.find((x) => x.id === id);
  const empName = leave ? leave.employeeName : `request #${id}`;
  $('#decision-leave-id').value = id;
  $('#decision-status-val').value = status;
  $('#decision-modal-title').textContent = status === 'APPROVED' ? 'Approve Leave Request' : 'Reject Leave Request';
  $('#decision-summary').textContent = `${status === 'APPROVED' ? 'Approving' : 'Rejecting'} leave request for ${empName}.`;
  $('#decision-comment').value = '';
  $('#confirm-decision-btn').textContent = status === 'APPROVED' ? 'Approve Request' : 'Reject Request';
  $('#leave-decision-modal').classList.remove('hidden');
};

$('#close-decision-modal').onclick = $('#cancel-decision-modal').onclick = () => {
  $('#leave-decision-modal').classList.add('hidden');
};

$('#leave-decision-form').onsubmit = async (e) => {
  e.preventDefault();
  const id = $('#decision-leave-id').value;
  const status = $('#decision-status-val').value;
  const reviewerComment = $('#decision-comment').value;

  try {
    await api(`/api/leaves/${id}/decision`, {
      method: 'PUT',
      body: JSON.stringify({ status, reviewerComment })
    });
    $('#leave-decision-modal').classList.add('hidden');
    toast(`Leave request ${status.toLowerCase()}`);
    await Promise.all([loadLeaves(), loadDashboardSummary(), loadEmployees(), refreshMe()]);
  } catch (err) {
    toast(err.message, true);
  }
};

window.cancelLeave = async (id) => {
  try {
    await api(`/api/leaves/${id}/cancel`, { method: 'PUT' });
    toast('Leave request cancelled');
    await Promise.all([loadLeaves(), loadDashboardSummary()]);
  } catch (err) {
    toast(err.message, true);
  }
};

/* ---------------- Announcements ---------------- */

async function loadAnnouncements() {
  announcements = await api('/api/announcements');

  $('#dashboard-announcements').innerHTML = announcements.length
    ? announcements.slice(0, 3).map((a) => `
      <div class="notice-mini">
        <div class="notice-mini-top">
          <span class="pill ${esc(a.category.toLowerCase())}">${esc(a.category.replace('_', ' '))}</span>
          ${a.eventDate ? `<small class="muted">${esc(a.eventDate)}</small>` : ''}
        </div>
        <strong>${a.pinned ? '📌 ' : ''}${esc(a.title)}</strong>
        <p>${esc(a.content)}</p>
      </div>
    `).join('')
    : '<div class="empty">No announcements posted yet.</div>';

  $('#announcements-grid').innerHTML = announcements.length
    ? announcements.map((a) => `
      <article class="ann-card ${a.pinned ? 'pinned' : ''}">
        <div class="notice-mini-top">
          <span class="pill ${esc(a.category.toLowerCase())}">${esc(a.category.replace('_', ' '))}</span>
          ${a.eventDate ? `<span class="code-chip">${esc(a.eventDate)}</span>` : ''}
        </div>
        <h3>${a.pinned ? '📌 ' : ''}${esc(a.title)}</h3>
        <p>${esc(a.content)}</p>
        <div class="ann-footer">
          <span>By ${esc(a.createdBy)}</span>
          ${isAdmin() ? `<button class="action-link danger" onclick="deleteAnnouncement(${a.id})">Delete</button>` : ''}
        </div>
      </article>
    `).join('')
    : '<div class="empty">No announcements yet.</div>';
}

$('#add-announcement-btn').onclick = () => {
  $('#announcement-form').reset();
  $('#announcement-modal').classList.remove('hidden');
};
$('#close-ann-modal').onclick = $('#cancel-ann-modal').onclick = () => $('#announcement-modal').classList.add('hidden');

$('#announcement-form').onsubmit = async (e) => {
  e.preventDefault();
  const f = e.target;
  const payload = {
    title: f.elements.title.value,
    category: f.elements.category.value,
    eventDate: f.elements.eventDate.value || null,
    content: f.elements.content.value,
    pinned: f.elements.pinned.checked
  };
  try {
    await api('/api/announcements', { method: 'POST', body: JSON.stringify(payload) });
    $('#announcement-modal').classList.add('hidden');
    toast('Announcement published');
    await loadAnnouncements();
  } catch (err) {
    toast(err.message, true);
  }
};

window.deleteAnnouncement = async (id) => {
  try {
    await api(`/api/announcements/${id}`, { method: 'DELETE' });
    toast('Announcement deleted');
    await loadAnnouncements();
  } catch (err) {
    toast(err.message, true);
  }
};

/* ---------------- Profile, Security & Demo Data ---------------- */

async function refreshMe() {
  try {
    currentUser = await api('/api/auth/me');
    updateLeaveBalancesUI(currentUser);
  } catch {
    // ignore
  }
}

async function loadMyProfile() {
  if (!currentUser?.employeeId) {
    $('#profile-code-subtitle').textContent = 'Admin account without linked employee record';
    return;
  }
  const emp = await api(`/api/employees/${currentUser.employeeId}`);
  $('#profile-code-subtitle').textContent = `${emp.employeeCode} · Joined ${emp.joiningDate}`;
  $('#profile-name').value = emp.name;
  $('#profile-phone').value = emp.phone;
  $('#profile-location').value = emp.location || '';
  $('#profile-department').value = emp.department;
  $('#profile-designation').value = emp.designation;
  $('#profile-email').value = emp.email;
}

$('#profile-form').onsubmit = async (e) => {
  e.preventDefault();
  try {
    const updated = await api('/api/profile', {
      method: 'PUT',
      body: JSON.stringify({
        name: $('#profile-name').value,
        phone: $('#profile-phone').value,
        location: $('#profile-location').value
      })
    });
    $('#user-name').textContent = updated.name;
    toast('Profile updated');
    await loadEmployees();
  } catch (err) {
    toast(err.message, true);
  }
};

$('#password-form').onsubmit = async (e) => {
  e.preventDefault();
  const data = Object.fromEntries(new FormData(e.target));
  try {
    const res = await api('/api/auth/change-password', {
      method: 'PUT',
      body: JSON.stringify(data)
    });
    sessionStorage.setItem('basicAuth', btoa(`${currentUser.email}:${data.newPassword}`));
    e.target.reset();
    toast(res.message);
  } catch (err) {
    toast(err.message, true);
  }
};

$('#seed-demo-btn').onclick = async () => {
  try {
    const res = await api('/api/admin/seed-demo', { method: 'POST' });
    toast(res.message);
    await loadAllData();
  } catch (err) {
    toast(err.message, true);
  }
};

/* ---------------- Confirm Modal ---------------- */

function openConfirmModal(title, text, onAccept) {
  $('#confirm-title').textContent = title;
  $('#confirm-text').textContent = text;
  pendingConfirmFn = onAccept;
  $('#confirm-modal').classList.remove('hidden');
}
$('#close-confirm-modal').onclick = $('#cancel-confirm-modal').onclick = () => {
  $('#confirm-modal').classList.add('hidden');
  pendingConfirmFn = null;
};
$('#accept-confirm-modal').onclick = async () => {
  const fn = pendingConfirmFn;
  $('#confirm-modal').classList.add('hidden');
  pendingConfirmFn = null;
  if (fn) {
    try {
      await fn();
    } catch (err) {
      toast(err.message, true);
    }
  }
};

/* ---------------- Boot ---------------- */

(async () => {
  const token = sessionStorage.getItem('basicAuth');
  if (token) {
    try {
      const res = await nativeFetch('/api/auth/me', {
        headers: { Authorization: 'Basic ' + token },
        credentials: 'same-origin'
      });
      if (res.ok) {
        showApp(await res.json());
        return;
      }
    } catch {
      // fall through to auth view
    }
  }
  showAuth();
})();
