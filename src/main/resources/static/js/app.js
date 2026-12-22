(() => {
  'use strict';

  const API = (window.APP_CONFIG && window.APP_CONFIG.apiBase) || '/api';
  const money = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' });
  const $ = (id) => document.getElementById(id);

  // ---------------------------------------------------------------
  // State
  // ---------------------------------------------------------------
  const state = {
    token: localStorage.getItem('token'),
    user: readUser(),
    page: 0,
    size: 10,
    sortBy: 'expenseDate',
    direction: 'desc',
    totalPages: 0,
    categories: [],
    expenses: new Map(),   // id -> expense, used when editing
    editingId: null
  };

  function readUser() {
    try { return JSON.parse(localStorage.getItem('user')); } catch { return null; }
  }

  // ---------------------------------------------------------------
  // Helpers
  // ---------------------------------------------------------------
  function esc(value) {
    // Escape text before putting it in innerHTML (prevents XSS from user-entered titles)
    const d = document.createElement('div');
    d.textContent = value ?? '';
    return d.innerHTML;
  }

  function todayIso() {
    const d = new Date();
    d.setMinutes(d.getMinutes() - d.getTimezoneOffset());
    return d.toISOString().slice(0, 10);
  }

  function currentMonthIso() {
    return todayIso().slice(0, 7);
  }

  let toastTimer;
  function toast(message, type = 'success') {
    const el = $('toast');
    el.textContent = message;
    el.className = 'toast ' + type;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.add('hidden'), 4500);
  }

  function errorText(err) {
    if (err.fieldErrors) return Object.values(err.fieldErrors).join(' | ');
    return err.message || 'Something went wrong';
  }

  function debounce(fn, ms) {
    let t;
    return (...args) => { clearTimeout(t); t = setTimeout(() => fn(...args), ms); };
  }

  // ---------------------------------------------------------------
  // API wrapper: adds the JWT, parses errors from the backend
  // ---------------------------------------------------------------
  async function api(path, { method = 'GET', body, auth = true } = {}) {
    const headers = {};
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (auth && state.token) headers['Authorization'] = 'Bearer ' + state.token;

    const res = await fetch(API + path, {
      method,
      headers,
      body: body !== undefined ? JSON.stringify(body) : undefined
    });

    if (res.status === 401 && auth) {
      logout();
      throw new Error('Session expired. Please log in again.');
    }
    if (res.status === 204) return null;

    let data = null;
    try { data = await res.json(); } catch { /* no body */ }

    if (!res.ok) {
      const err = new Error((data && data.message) || 'Request failed (' + res.status + ')');
      err.fieldErrors = data && data.fieldErrors;
      throw err;
    }
    return data;
  }

  // ---------------------------------------------------------------
  // Auth
  // ---------------------------------------------------------------
  function saveSession(data) {
    state.token = data.token;
    state.user = { name: data.name, email: data.email, role: data.role };
    localStorage.setItem('token', state.token);
    localStorage.setItem('user', JSON.stringify(state.user));
  }

  function logout() {
    state.token = null;
    state.user = null;
    localStorage.removeItem('token');
    localStorage.removeItem('user');
    $('appView').classList.add('hidden');
    $('authView').classList.remove('hidden');
  }

  document.querySelectorAll('.tab').forEach((btn) => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.tab').forEach((b) => b.classList.toggle('active', b === btn));
      const isLogin = btn.dataset.tab === 'login';
      $('loginForm').classList.toggle('hidden', !isLogin);
      $('registerForm').classList.toggle('hidden', isLogin);
    });
  });

  $('loginForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    $('loginError').textContent = '';
    try {
      const data = await api('/auth/login', {
        method: 'POST', auth: false,
        body: { email: $('loginEmail').value.trim(), password: $('loginPassword').value }
      });
      saveSession(data);
      $('loginForm').reset();
      await showApp();
    } catch (err) {
      $('loginError').textContent = errorText(err);
    }
  });

  $('registerForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    $('registerError').textContent = '';
    try {
      const data = await api('/auth/register', {
        method: 'POST', auth: false,
        body: {
          name: $('registerName').value.trim(),
          email: $('registerEmail').value.trim(),
          password: $('registerPassword').value
        }
      });
      saveSession(data);
      $('registerForm').reset();
      await showApp();
      toast('Welcome! Default categories were created for you.');
    } catch (err) {
      $('registerError').textContent = errorText(err);
    }
  });

  $('logoutBtn').addEventListener('click', logout);

  // ---------------------------------------------------------------
  // Categories
  // ---------------------------------------------------------------
  async function loadCategories() {
    state.categories = await api('/categories');
    renderCategories();
  }

  function renderCategories() {
    // chips with rename / delete
    const list = $('categoryList');
    list.innerHTML = '';
    state.categories.forEach((c) => {
      const chip = document.createElement('span');
      chip.className = 'chip';
      chip.innerHTML =
        `${esc(c.name)}` +
        `<button type="button" title="Rename" data-action="rename" data-id="${c.id}">&#9998;</button>` +
        `<button type="button" title="Delete" data-action="remove" data-id="${c.id}">&#10005;</button>`;
      list.appendChild(chip);
    });

    // filter dropdown (keep current selection)
    const filter = $('fCategory');
    const selected = filter.value;
    filter.innerHTML = '<option value="">All categories</option>' +
      state.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
    filter.value = state.categories.some((c) => String(c.id) === selected) ? selected : '';

    // expense form dropdown
    $('eCategory').innerHTML =
      state.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('');
  }

  $('categoryForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const name = $('categoryName').value.trim();
    if (!name) return;
    try {
      await api('/categories', { method: 'POST', body: { name } });
      $('categoryName').value = '';
      await loadCategories();
      toast('Category added');
    } catch (err) {
      toast(errorText(err), 'error');
    }
  });

  $('categoryList').addEventListener('click', async (e) => {
    const btn = e.target.closest('button');
    if (!btn) return;
    const id = Number(btn.dataset.id);
    const category = state.categories.find((c) => c.id === id);
    if (!category) return;

    try {
      if (btn.dataset.action === 'rename') {
        const name = prompt('New name for category:', category.name);
        if (name === null || !name.trim()) return;
        await api('/categories/' + id, { method: 'PUT', body: { name: name.trim() } });
        toast('Category renamed');
      } else if (btn.dataset.action === 'remove') {
        if (!confirm(`Delete category "${category.name}"?`)) return;
        await api('/categories/' + id, { method: 'DELETE' });
        toast('Category deleted');
      }
      await loadCategories();
      await loadExpenses();
      await loadSummary();
    } catch (err) {
      toast(errorText(err), 'error');
    }
  });

  // ---------------------------------------------------------------
  // Summary and budget
  // ---------------------------------------------------------------
  function selectedMonth() {
    const [year, month] = $('monthPicker').value.split('-').map(Number);
    return { year, month };
  }

  async function loadSummary() {
    const { year, month } = selectedMonth();
    if (!year || !month) return;

    const s = await api(`/summary/monthly?year=${year}&month=${month}`);

    $('sumSpent').textContent = money.format(s.totalSpent);
    $('sumBudget').textContent = s.budget != null ? money.format(s.budget) : 'Not set';
    $('sumRemaining').textContent = s.remaining != null ? money.format(s.remaining) : '-';

    const status = $('sumStatus');
    status.className = '';
    if (s.budget == null) {
      status.textContent = 'No budget';
    } else if (s.overBudget) {
      status.textContent = 'Over budget';
      status.classList.add('text-over');
    } else {
      status.textContent = 'On track';
      status.classList.add('text-ok');
    }

    // progress bar
    const bar = $('budgetBar');
    const pct = s.budget ? Math.min(100, (s.totalSpent / s.budget) * 100) : 0;
    bar.style.width = pct + '%';
    bar.className = 'progress-bar' + (s.overBudget ? ' over' : pct >= 80 ? ' warn' : '');

    $('budgetInput').value = s.budget != null ? s.budget : '';

    renderBreakdown(s.byCategory || []);
  }

  function renderBreakdown(rows) {
    const box = $('categoryBreakdown');
    box.innerHTML = '';
    if (!rows.length) {
      box.innerHTML = '<p class="muted">No spending this month.</p>';
      return;
    }
    const max = Math.max(...rows.map((r) => Number(r.total)));
    rows.forEach((r) => {
      const row = document.createElement('div');
      row.className = 'bar-row';
      const width = max > 0 ? (Number(r.total) / max) * 100 : 0;
      row.innerHTML =
        `<span>${esc(r.category)}</span>` +
        `<div class="bar-track"><div class="bar-fill" style="width:${width}%"></div></div>` +
        `<span>${money.format(r.total)}</span>`;
      box.appendChild(row);
    });
  }

  $('monthPicker').addEventListener('change', () => loadSummary().catch((e) => toast(errorText(e), 'error')));

  $('budgetForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    const { year, month } = selectedMonth();
    const limit = Number($('budgetInput').value);
    if (!limit || limit < 1) { toast('Enter a budget of at least 1', 'error'); return; }
    try {
      await api('/budgets', { method: 'PUT', body: { year, month, limitAmount: limit } });
      toast('Budget saved');
      await loadSummary();
    } catch (err) {
      toast(errorText(err), 'error');
    }
  });

  // ---------------------------------------------------------------
  // Expenses: list, filter, sort, paginate
  // ---------------------------------------------------------------
  async function loadExpenses() {
    const params = new URLSearchParams({
      page: state.page,
      size: state.size,
      sortBy: state.sortBy,
      direction: state.direction
    });
    const keyword = $('fKeyword').value.trim();
    if (keyword) params.set('keyword', keyword);
    if ($('fCategory').value) params.set('categoryId', $('fCategory').value);
    if ($('fFrom').value) params.set('from', $('fFrom').value);
    if ($('fTo').value) params.set('to', $('fTo').value);

    const data = await api('/expenses?' + params.toString());
    state.totalPages = data.totalPages;
    state.expenses = new Map(data.content.map((e) => [e.id, e]));

    renderExpenses(data);
  }

  function renderExpenses(data) {
    const body = $('expenseBody');
    body.innerHTML = '';

    data.content.forEach((e) => {
      const tr = document.createElement('tr');
      tr.innerHTML =
        `<td>${esc(e.expenseDate)}</td>` +
        `<td title="${esc(e.description || '')}">${esc(e.title)}</td>` +
        `<td><span class="chip">${esc(e.categoryName)}</span></td>` +
        `<td class="num">${money.format(e.amount)}</td>` +
        `<td class="actions">` +
          `<button type="button" class="btn-sm" data-action="edit" data-id="${e.id}">Edit</button>` +
          `<button type="button" class="btn-sm danger" data-action="delete" data-id="${e.id}">Delete</button>` +
        `</td>`;
      body.appendChild(tr);
    });

    $('emptyMsg').classList.toggle('hidden', data.content.length > 0);

    const pages = Math.max(data.totalPages, 1);
    $('pageInfo').textContent = `Page ${data.page + 1} of ${pages} (${data.totalElements} total)`;
    $('prevPage').disabled = data.page <= 0;
    $('nextPage').disabled = data.last;

    // sort arrows
    document.querySelectorAll('th.sortable').forEach((th) => {
      const arrow = th.querySelector('.arrow');
      arrow.textContent = th.dataset.sort === state.sortBy
        ? (state.direction === 'asc' ? '▲' : '▼') : '';
    });
  }

  document.querySelectorAll('th.sortable').forEach((th) => {
    th.addEventListener('click', () => {
      const field = th.dataset.sort;
      if (state.sortBy === field) {
        state.direction = state.direction === 'asc' ? 'desc' : 'asc';
      } else {
        state.sortBy = field;
        state.direction = 'asc';
      }
      state.page = 0;
      loadExpenses().catch((e) => toast(errorText(e), 'error'));
    });
  });

  $('prevPage').addEventListener('click', () => {
    if (state.page > 0) { state.page--; loadExpenses().catch((e) => toast(errorText(e), 'error')); }
  });
  $('nextPage').addEventListener('click', () => {
    state.page++;
    loadExpenses().catch((e) => toast(errorText(e), 'error'));
  });

  const refilter = () => { state.page = 0; loadExpenses().catch((e) => toast(errorText(e), 'error')); };
  $('fKeyword').addEventListener('input', debounce(refilter, 300));
  ['fCategory', 'fFrom', 'fTo'].forEach((id) => $(id).addEventListener('change', refilter));
  $('clearFilters').addEventListener('click', () => {
    $('fKeyword').value = '';
    $('fCategory').value = '';
    $('fFrom').value = '';
    $('fTo').value = '';
    refilter();
  });

  // edit / delete buttons (event delegation)
  $('expenseBody').addEventListener('click', async (e) => {
    const btn = e.target.closest('button');
    if (!btn) return;
    const id = Number(btn.dataset.id);

    if (btn.dataset.action === 'edit') {
      openExpenseDialog(state.expenses.get(id));
    } else if (btn.dataset.action === 'delete') {
      if (!confirm('Delete this expense?')) return;
      try {
        await api('/expenses/' + id, { method: 'DELETE' });
        toast('Expense deleted');
        await refreshData();
      } catch (err) {
        toast(errorText(err), 'error');
      }
    }
  });

  // ---------------------------------------------------------------
  // Add / edit expense dialog
  // ---------------------------------------------------------------
  const dialog = $('expenseDialog');

  function openExpenseDialog(expense) {
    state.editingId = expense ? expense.id : null;
    $('dialogTitle').textContent = expense ? 'Edit expense' : 'Add expense';
    $('expenseError').textContent = '';

    $('eTitle').value = expense ? expense.title : '';
    $('eAmount').value = expense ? expense.amount : '';
    $('eDate').value = expense ? expense.expenseDate : todayIso();
    $('eDate').max = todayIso();                   // backend rejects future dates
    $('eDescription').value = expense && expense.description ? expense.description : '';
    if (expense) $('eCategory').value = String(expense.categoryId);

    dialog.showModal();
    $('eTitle').focus();
  }

  $('addExpenseBtn').addEventListener('click', () => openExpenseDialog(null));
  $('cancelExpense').addEventListener('click', () => dialog.close());

  $('expenseForm').addEventListener('submit', async (e) => {
    e.preventDefault();
    $('expenseError').textContent = '';

    const body = {
      title: $('eTitle').value.trim(),
      amount: Number($('eAmount').value),
      expenseDate: $('eDate').value,
      description: $('eDescription').value.trim() || null,
      categoryId: Number($('eCategory').value)
    };

    try {
      const editing = state.editingId !== null;
      const saved = await api(editing ? '/expenses/' + state.editingId : '/expenses', {
        method: editing ? 'PUT' : 'POST',
        body
      });
      dialog.close();
      toast(editing ? 'Expense updated' : 'Expense added');
      if (saved.budgetWarning) {
        setTimeout(() => toast(saved.budgetWarning, 'warn'), 600);   // show the warning after the success toast
      }
      await refreshData();
    } catch (err) {
      $('expenseError').textContent = errorText(err);   // validation errors from the backend
    }
  });

  // ---------------------------------------------------------------
  // Startup
  // ---------------------------------------------------------------
  function isAdmin() {
    return state.user && state.user.role === 'ADMIN';
  }

  // Admin only: the backend also enforces this with hasRole("ADMIN"), the UI just hides it
  async function loadAdminUsers() {
    const users = await api('/admin/users');
    const body = $('adminBody');
    body.innerHTML = '';
    users.forEach((u) => {
      const tr = document.createElement('tr');
      tr.innerHTML =
        `<td>${u.id}</td><td>${esc(u.name)}</td><td>${esc(u.email)}</td>` +
        `<td><span class="badge ${u.role === 'ADMIN' ? 'admin' : ''}">${esc(u.role)}</span></td>` +
        `<td class="num">${u.expenseCount}</td><td class="num">${money.format(u.totalSpent)}</td>`;
      body.appendChild(tr);
    });
  }

  async function refreshData() {
    const tasks = [loadExpenses(), loadSummary()];
    if (isAdmin()) tasks.push(loadAdminUsers());
    await Promise.all(tasks);
  }

  async function showApp() {
    $('authView').classList.add('hidden');
    $('appView').classList.remove('hidden');
    $('userName').textContent = state.user ? state.user.name : '';
    const badge = $('roleBadge');
    badge.textContent = state.user ? state.user.role : '';
    badge.classList.toggle('admin', isAdmin());
    $('adminSection').classList.toggle('hidden', !isAdmin());
    if (!$('monthPicker').value) $('monthPicker').value = currentMonthIso();

    try {
      await loadCategories();
      await refreshData();
    } catch (err) {
      toast(errorText(err), 'error');
    }
  }

  if (state.token) {
    showApp();
  } else {
    $('authView').classList.remove('hidden');
  }
})();
