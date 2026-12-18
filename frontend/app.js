/* 智能工单分派助手前端：纯静态页面，无构建依赖，直接由任意静态服务器托管 */
(function () {
  'use strict';

  // ------------------------------------------------------------------ 基础配置
  var LS = { token: 'g01_token', user: 'g01_user', api: 'g01_api' };
  var token = localStorage.getItem(LS.token) || '';
  var user = null;
  try { user = JSON.parse(localStorage.getItem(LS.user) || 'null'); } catch (e) { user = null; }
  var apiBase = localStorage.getItem(LS.api) || 'http://localhost:8080';
  var page = { num: 1, size: 10, status: '', keyword: '' };

  var STATUS_LABEL = {
    SUBMITTED: '已提交', AI_SUGGESTED: 'AI 建议', ASSIGNED: '已派单',
    PROCESSING: '处理中', CLOSED: '已关闭'
  };
  var PRIORITY_LABEL = { 1: '低', 2: '中', 3: '高' };
  var ROLE_LABEL = { REPORTER: '提交人', ENGINEER: '工程师', DISPATCHER: '调度员' };
  var ROLE_TAB = { REPORTER: '提交工单', ENGINEER: '我的工单', DISPATCHER: '全部工单' };

  function $(sel) { return document.querySelector(sel); }
  function esc(v) {
    return String(v == null ? '' : v)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }
  function rid() {
    if (window.crypto && crypto.randomUUID) return crypto.randomUUID();
    return 'r' + Date.now() + Math.random().toString(36).slice(2, 8);
  }
  function toast(msg, isError) {
    var t = $('#toast');
    t.textContent = msg;
    t.className = 'toast' + (isError ? ' error' : '');
    t.hidden = false;
    clearTimeout(toast._t);
    toast._t = setTimeout(function () { t.hidden = true; }, 2800);
  }

  // ------------------------------------------------------------------ 请求封装
  function api(method, path, body) {
    var headers = { 'Content-Type': 'application/json' };
    if (token) headers.Authorization = 'Bearer ' + token;
    var opts = { method: method, headers: headers };
    if (body !== undefined) opts.body = JSON.stringify(body);
    return fetch(apiBase.replace(/\/$/, '') + path, opts).then(function (res) {
      return res.text().then(function (text) {
        var data = null;
        try { data = text ? JSON.parse(text) : null; } catch (e) { data = null; }
        if (!res.ok || !data || data.code !== 200) {
          var msg = (data && data.message) ? data.message : ('请求失败 HTTP ' + res.status);
          var err = new Error(msg);
          err.status = res.status;
          throw err;
        }
        return data.data;
      });
    });
  }

  // ------------------------------------------------------------------ 登录 / 登出
  function showLogin() {
    $('#loginView').hidden = false;
    $('#appView').hidden = true;
    $('#loginApiBase').value = apiBase;
    $('#loginError').textContent = '';
  }

  function clearAuth() {
    token = ''; user = null;
    localStorage.removeItem(LS.token);
    localStorage.removeItem(LS.user);
  }

  function doLogin() {
    var username = $('#loginUsername').value.trim();
    var password = $('#loginPassword').value;
    var base = $('#loginApiBase').value.trim() || 'http://localhost:8080';
    $('#loginError').textContent = '';
    if (!username || !password) { $('#loginError').textContent = '请输入用户名和密码'; return; }
    apiBase = base.replace(/\/$/, '');
    localStorage.setItem(LS.api, apiBase);
    api('POST', '/api/auth/login', { username: username, password: password }).then(function (data) {
      token = data.token;
      user = data.user;
      localStorage.setItem(LS.token, token);
      localStorage.setItem(LS.user, JSON.stringify(user));
      enterApp();
    }).catch(function (e) {
      $('#loginError').textContent = e.message || '登录失败';
    });
  }

  function doLogout() {
    var done = function () { clearAuth(); showLogin(); };
    api('POST', '/api/auth/logout').then(done).catch(done);
  }

  // ------------------------------------------------------------------ 主界面
  function enterApp() {
    $('#loginView').hidden = true;
    $('#appView').hidden = false;
    $('#userInfo').textContent = user.realName + ' · ' + (ROLE_LABEL[user.role] || user.role);
    renderNav();
    switchTab(currentDefaultTab());
  }

  function currentDefaultTab() {
    return user.role === 'DISPATCHER' ? 'list' : (user.role === 'REPORTER' ? 'submit' : 'list');
  }

  function renderNav() {
    var items = [{ id: 'list', label: user.role === 'DISPATCHER' ? '全部工单' : '我的工单' }];
    if (user.role === 'REPORTER') items.push({ id: 'submit', label: '提交工单' });
    if (user.role === 'DISPATCHER') items.push({ id: 'stats', label: '统计看板' });
    var nav = $('#nav');
    nav.innerHTML = items.map(function (it) {
      return '<button class="tab" data-tab="' + it.id + '">' + esc(it.label) + '</button>';
    }).join('');
    Array.prototype.forEach.call(nav.querySelectorAll('.tab'), function (btn) {
      btn.addEventListener('click', function () { switchTab(btn.getAttribute('data-tab')); });
    });
  }

  function switchTab(tabId) {
    ['list', 'submit', 'stats'].forEach(function (id) {
      var section = document.getElementById(id + 'View');
      if (section) section.hidden = id !== tabId;
    });
    Array.prototype.forEach.call(document.querySelectorAll('#nav .tab'), function (b) {
      b.classList.toggle('active', b.getAttribute('data-tab') === tabId);
    });
    if (tabId === 'list') loadTickets();
    if (tabId === 'submit') loadCategories();
    if (tabId === 'stats') loadStats();
  }

  // ------------------------------------------------------------------ 工单列表
  function loadTickets() {
    var q = '?pageNum=' + page.num + '&pageSize=' + page.size;
    if (page.status) q += '&status=' + encodeURIComponent(page.status);
    if (page.keyword) q += '&keyword=' + encodeURIComponent(page.keyword);
    api('GET', '/api/tickets' + q).then(function (data) {
      renderTicketRows(data.list || []);
      renderPager(data);
    }).catch(function (e) { toast(e.message, true); });
  }

  function renderTicketRows(list) {
    var tbody = $('#ticketRows');
    if (!list.length) {
      tbody.innerHTML = '<tr><td colspan="8" class="empty">暂无工单</td></tr>';
      return;
    }
    tbody.innerHTML = list.map(function (t) {
      return '<tr>' +
        '<td>' + esc(t.ticketNo) + '</td>' +
        '<td>' + esc(t.title) + '</td>' +
        '<td>' + esc(t.categoryName) + '</td>' +
        '<td><span class="badge ' + esc(t.status) + '">' + esc(STATUS_LABEL[t.status] || t.status) + '</span></td>' +
        '<td>' + esc(t.reporterName) + '</td>' +
        '<td>' + esc(t.assigneeName || '-') + '</td>' +
        '<td>' + esc(t.submitTime || t.createTime || '-') + '</td>' +
        '<td><button class="btn small" onclick="openTicket(' + Number(t.id) + ')">查看</button></td>' +
        '</tr>';
    }).join('');
  }

  function renderPager(data) {
    var total = data.total || 0;
    var totalPage = Math.max(1, Math.ceil(total / page.size));
    $('#pager').innerHTML =
      '<span>共 ' + total + ' 条，第 ' + page.num + ' / ' + totalPage + ' 页</span>' +
      '<button class="btn small" id="prevPage"' + (page.num <= 1 ? ' disabled' : '') + '>上一页</button>' +
      '<button class="btn small" id="nextPage"' + (page.num >= totalPage ? ' disabled' : '') + '>下一页</button>';
    var prev = $('#prevPage'), next = $('#nextPage');
    if (prev) prev.onclick = function () { page.num--; loadTickets(); };
    if (next) next.onclick = function () { page.num++; loadTickets(); };
  }

  function search() {
    page.num = 1;
    page.status = $('#filterStatus').value;
    page.keyword = $('#filterKeyword').value.trim();
    loadTickets();
  }

  // ------------------------------------------------------------------ 详情与操作
  function openModal(title) {
    $('#modalTitle').textContent = title;
    $('#modal').hidden = false;
  }
  function closeModal() { $('#modal').hidden = true; }

  var detailCache = null;

  function openTicket(id) {
    openModal('工单详情 #' + id);
    $('#modalBody').innerHTML = '加载中…';
    api('GET', '/api/tickets/' + id).then(function (d) {
      detailCache = d;
      renderDetail(d);
    }).catch(function (e) {
      $('#modalBody').innerHTML = '<div class="error">' + esc(e.message) + '</div>';
    });
  }

  function renderDetail(d) {
    var html = '';
    html += '<div class="kv">';
    html += kv('单号', d.ticketNo) + kv('状态', '<span class="badge ' + esc(d.status) + '">' + esc(STATUS_LABEL[d.status] || d.status) + '</span>');
    html += kv('分类', d.categoryName) + kv('优先级', PRIORITY_LABEL[d.priority] || d.priority);
    html += kv('提交人', d.reporterName + (d.reporterPhone ? '（' + d.reporterPhone + '）' : ''));
    html += kv('处理人', d.assigneeName ? d.assigneeName + (d.assigneePhone ? '（' + d.assigneePhone + '）' : '') : '-');
    html += kv('提交时间', d.submitTime) + kv('派单时间', d.assignTime || '-');
    html += kv('接单时间', d.acceptTime || '-') + kv('完工时间', d.finishTime || '-');
    html += kv('关闭时间', d.closeTime || '-') + kv('返工次数', d.reworkCount == null ? 0 : d.reworkCount);
    html += '</div>';
    html += '<div class="section-title">问题描述</div><div class="desc-box">' + esc(d.description) + '</div>';

    if (d.latestSuggestion) {
      var s = d.latestSuggestion;
      html += '<div class="section-title">AI 分派建议</div>' +
        '<div class="desc-box">' +
        '建议分类：' + esc(s.suggestedCategoryName || '-') + '；建议工程师：' + esc(s.suggestedEngineerName || '-') +
        '；置信度：' + esc(s.confidence) + '；状态：' + (s.adopted === 1 ? '已采纳' : '未采纳') +
        (s.rejectReason ? '；驳回原因：' + esc(s.rejectReason) : '') +
        '<br>理由：' + esc(s.reason || '-') +
        '</div>';
    }

    html += '<div class="section-title">处理记录</div>';
    if (d.records && d.records.length) {
      html += '<ul class="timeline">' + d.records.map(function (r) {
        return '<li><time>' + esc(r.createTime) + '</time>' + esc(r.operatorName) + '：' + esc(r.content) + '</li>';
      }).join('') + '</ul>';
    } else {
      html += '<div class="desc-box">暂无处理记录</div>';
    }

    html += '<div class="section-title">状态日志</div>';
    if (d.statusLogs && d.statusLogs.length) {
      html += '<ul class="timeline">' + d.statusLogs.map(function (l) {
        var from = l.fromStatus ? (STATUS_LABEL[l.fromStatus] || l.fromStatus) : '新建';
        var to = STATUS_LABEL[l.toStatus] || l.toStatus;
        return '<li><time>' + esc(l.createTime) + '</time>' + esc(l.operatorName) + ' 将工单从「' + esc(from) + '」变更为「' + esc(to) + '」' +
          (l.remark ? '（' + esc(l.remark) + '）' : '') + '</li>';
      }).join('') + '</ul>';
    } else {
      html += '<div class="desc-box">暂无状态日志</div>';
    }

    html += '<div class="action-bar" id="actionBar">' + actionButtons(d) + '</div>';
    $('#modalBody').innerHTML = html;
  }

  function kv(k, v) {
    return '<div><span>' + esc(k) + '：</span>' + (v == null ? '-' : v) + '</div>';
  }

  function actionButtons(d) {
    var role = user.role, status = d.status, id = Number(d.id);
    var btns = [];
    var btn = function (label, onclick, cls) {
      return '<button class="btn ' + (cls || '') + '" onclick="' + onclick + '">' + label + '</button>';
    };
    if (role === 'DISPATCHER') {
      if (status === 'AI_SUGGESTED') {
        btns.push(btn('采纳 AI 建议', 'doAdopt(' + id + ')', 'primary'));
        btns.push(btn('驳回建议', 'doReject(' + id + ')'));
        btns.push(btn('人工派单', 'showAssignForm(' + id + ')'));
      }
      if (status === 'SUBMITTED') btns.push(btn('人工派单', 'showAssignForm(' + id + ')'));
      if (status === 'PROCESSING') {
        btns.push(btn('验收通过', 'doVerify(' + id + ')', 'primary'));
        btns.push(btn('验收不通过', 'doRework(' + id + ')'));
      }
      if (status !== 'CLOSED') btns.push(btn('强制关闭', 'doClose(' + id + ')', 'danger'));
    } else if (role === 'ENGINEER') {
      if (status === 'ASSIGNED') btns.push(btn('接单', 'doAccept(' + id + ')', 'primary'));
      if (status === 'PROCESSING') {
        btns.push(btn('提交处理结果', 'doFinish(' + id + ')', 'primary'));
        btns.push(btn('追加处理记录', 'doRecord(' + id + ')'));
      }
    } else if (role === 'REPORTER') {
      if (status === 'PROCESSING') {
        btns.push(btn('验收通过', 'doVerify(' + id + ')', 'primary'));
        btns.push(btn('验收不通过', 'doRework(' + id + ')'));
      }
    }
    if (!btns.length) {
      btns.push('<span style="color:#9ca3af">当前角色在此状态下没有可执行的操作</span>');
    }
    return btns.join('');
  }

  function afterAction(msg) {
    return function () {
      toast(msg);
      var id = detailCache && detailCache.id;
      if (id) {
        api('GET', '/api/tickets/' + id).then(function (d) {
          detailCache = d; renderDetail(d);
        }).catch(function () { closeModal(); });
      }
      if (!$('#listView').hidden) loadTickets();
    };
  }

  function fail(e) { toast(e.message || '操作失败', true); }

  // 采纳 AI 建议：把建议工程师（engineer 表 id）映射成候选里的 userId，再调用 adopt
  function doAdopt(id) {
    api('GET', '/api/tickets/' + id + '/suggestion').then(function (s) {
      if (!s || !s.suggestedEngineerId) {
        throw new Error('该工单没有可用的 AI 建议，请改用「人工派单」');
      }
      var cand = (s.candidates || []).filter(function (c) { return c.engineerId === s.suggestedEngineerId; })[0];
      if (!cand) throw new Error('找不到建议工程师对应的用户，请改用「人工派单」');
      return api('POST', '/api/tickets/' + id + '/adopt', { requestId: rid(), engineerId: cand.userId });
    }).then(afterAction('已采纳建议并派单')).catch(fail);
  }

  function doReject(id) {
    var reason = prompt('请输入驳回原因（必填）');
    if (reason === null) return;
    if (!reason.trim()) return toast('驳回原因不能为空', true);
    api('POST', '/api/tickets/' + id + '/reject', { requestId: rid(), reason: reason.trim() })
      .then(afterAction('已驳回建议，工单回到已提交')).catch(fail);
  }

  function showAssignForm(id) {
    api('GET', '/api/engineers?pageNum=1&pageSize=100&onDuty=1').then(function (data) {
      var list = data.list || [];
      if (!list.length) return toast('没有在岗工程师，无法派单', true);
      var opts = list.map(function (e) {
        return '<option value="' + e.userId + '">' + esc(e.name) + '（' + esc(e.groupName || '') +
          '，负载 ' + (e.currentLoad == null ? 0 : e.currentLoad) + '/' + (e.capacity == null ? 0 : e.capacity) + '）</option>';
      }).join('');
      openModal('人工派单 / 改派 #' + id);
      $('#modalBody').innerHTML =
        '<div class="section-title">选择处理工程师</div>' +
        '<div class="assign-row"><select id="assignEngineer">' + opts + '</select>' +
        '<input id="assignReason" placeholder="派单备注（可选）" style="flex:1;min-width:180px">' +
        '<button class="btn primary" style="width:auto;padding:8px 16px" onclick="confirmAssign(' + id + ')">确认派单</button></div>';
    }).catch(fail);
  }

  function confirmAssign(id) {
    var userId = Number($('#assignEngineer').value);
    var reason = $('#assignReason').value.trim();
    if (!userId) return toast('请选择工程师', true);
    api('POST', '/api/tickets/' + id + '/assign', { requestId: rid(), engineerId: userId, reason: reason || null })
      .then(afterAction('派单成功')).catch(fail);
  }

  function doAccept(id) {
    api('POST', '/api/tickets/' + id + '/accept', { requestId: rid() })
      .then(afterAction('接单成功')).catch(fail);
  }

  function doFinish(id) {
    var content = prompt('请输入处理结果（必填）');
    if (content === null) return;
    if (!content.trim()) return toast('处理结果不能为空', true);
    api('POST', '/api/tickets/' + id + '/finish', { requestId: rid(), content: content.trim() })
      .then(afterAction('处理结果已提交')).catch(fail);
  }

  function doRecord(id) {
    var content = prompt('请输入追加的处理记录');
    if (content === null) return;
    if (!content.trim()) return toast('记录内容不能为空', true);
    api('POST', '/api/tickets/' + id + '/records', { requestId: rid(), content: content.trim() })
      .then(afterAction('处理记录已追加')).catch(fail);
  }

  function doVerify(id) {
    if (!confirm('确认验收通过并关闭工单？')) return;
    api('POST', '/api/tickets/' + id + '/verify', { requestId: rid() })
      .then(afterAction('验收通过，工单已关闭')).catch(fail);
  }

  function doRework(id) {
    var reason = prompt('请输入验收不通过的原因（必填）');
    if (reason === null) return;
    if (!reason.trim()) return toast('原因不能为空', true);
    api('POST', '/api/tickets/' + id + '/rework', { requestId: rid(), reason: reason.trim() })
      .then(afterAction('已退回处理中，返工次数+1')).catch(fail);
  }

  function doClose(id) {
    var reason = prompt('请输入强制关闭原因（必填）');
    if (reason === null) return;
    if (!reason.trim()) return toast('原因不能为空', true);
    api('POST', '/api/tickets/' + id + '/close', { requestId: rid(), reason: reason.trim() })
      .then(afterAction('工单已强制关闭')).catch(fail);
  }

  // ------------------------------------------------------------------ 提交工单
  var categoriesLoaded = false;
  function loadCategories() {
    if (categoriesLoaded) return;
    api('GET', '/api/categories?pageNum=1&pageSize=100&enabled=1').then(function (data) {
      var opts = (data.list || []).map(function (c) {
        return '<option value="' + c.id + '">' + esc(c.name) + '</option>';
      }).join('');
      $('#fCategory').innerHTML = opts;
      categoriesLoaded = true;
    }).catch(function (e) { toast(e.message, true); });
  }

  function submitTicket(ev) {
    if (ev) ev.preventDefault();
    var body = {
      requestId: rid(),
      title: $('#fTitle').value.trim(),
      description: $('#fDescription').value.trim(),
      location: $('#fLocation').value.trim(),
      categoryId: Number($('#fCategory').value),
      priority: Number($('#fPriority').value)
    };
    if (!body.title || !body.description || !body.location || !body.categoryId) {
      return toast('请完整填写标题、地点、分类和描述', true);
    }
    $('#submitHint').textContent = '提交中…';
    api('POST', '/api/tickets/submit', body).then(function (ticketId) {
      $('#submitHint').textContent = '提交成功，工单 id=' + ticketId;
      $('#fTitle').value = ''; $('#fDescription').value = '';
      toast('工单已提交，正在等待调度员确认');
      delay(function () { switchTab('list'); }, 700);
    }).catch(function (e) {
      $('#submitHint').textContent = '';
      toast(e.message, true);
    });
  }
  function delay(fn, ms) { setTimeout(fn, ms); }

  // ------------------------------------------------------------------ 统计
  function loadStats() {
    Promise.all([
      api('GET', '/api/stats/overview'),
      api('GET', '/api/stats/adoption'),
      api('GET', '/api/stats/duration')
    ]).then(function (arr) {
      renderStats(arr[0], arr[1], arr[2]);
    }).catch(function (e) { toast(e.message, true); });
  }

  function renderStats(o, a, du) {
    var statusRows = Object.keys(o.statusCounts || {}).map(function (k) {
      return '<tr><td>' + esc(STATUS_LABEL[k] || k) + '</td><td>' + esc(o.statusCounts[k]) + '</td></tr>';
    }).join('');
    var adoptionRows = (a.groups || []).map(function (g) {
      return '<tr><td>' + esc(g.categoryName) + '</td><td>' + g.totalCount + '</td><td>' + g.adoptedCount +
        '</td><td>' + g.adoptionRate + '%</td></tr>';
    }).join('');
    var durationRows = (du.groups || []).map(function (g) {
      return '<tr><td>' + esc(g.categoryName) + '</td><td>' + g.closedCount + '</td><td>' + g.avgMinutes + ' 分钟</td></tr>';
    }).join('');

    $('#statsContent').innerHTML =
      '<div class="stat-card"><h3>概览</h3><div class="stat-nums">' +
        '<div>工单总数<b>' + o.totalTickets + '</b></div>' +
        '<div>今日新增<b>' + o.todayNew + '</b></div>' +
        '<div>超时未关闭<b>' + o.overdueCount + '</b></div>' +
      '</div><table class="mini-table"><thead><tr><th>状态</th><th>数量</th></tr></thead><tbody>' +
        (statusRows || '<tr><td colspan="2">暂无数据</td></tr>') + '</tbody></table></div>' +

      '<div class="stat-card"><h3>AI 建议采纳率</h3><div class="stat-nums">' +
        '<div>建议总数<b>' + a.totalCount + '</b></div>' +
        '<div>已采纳<b>' + a.adoptedCount + '</b></div>' +
        '<div>采纳率<b>' + a.adoptionRate + '%</b></div>' +
        '<div>驳回率<b>' + a.rejectionRate + '%</b></div>' +
      '</div><table class="mini-table"><thead><tr><th>分类</th><th>总数</th><th>采纳</th><th>采纳率</th></tr></thead><tbody>' +
        (adoptionRows || '<tr><td colspan="4">暂无数据</td></tr>') + '</tbody></table></div>' +

      '<div class="stat-card"><h3>平均处理时长</h3><div class="stat-nums">' +
        '<div>已关闭<b>' + du.closedCount + '</b></div>' +
        '<div>平均时长<b>' + du.avgMinutes + ' 分钟</b></div>' +
      '</div><table class="mini-table"><thead><tr><th>分类</th><th>关闭数</th><th>平均时长</th></tr></thead><tbody>' +
        (durationRows || '<tr><td colspan="3">暂无数据</td></tr>') + '</tbody></table></div>';
  }

  // ------------------------------------------------------------------ 绑定事件 / 启动
  function bind() {
    $('#loginBtn').addEventListener('click', doLogin);
    $('#loginPassword').addEventListener('keydown', function (e) { if (e.key === 'Enter') doLogin(); });
    $('#logoutBtn').addEventListener('click', doLogout);
    $('#searchBtn').addEventListener('click', search);
    $('#filterStatus').addEventListener('change', search);
    $('#filterKeyword').addEventListener('keydown', function (e) { if (e.key === 'Enter') search(); });
    $('#submitForm').addEventListener('submit', submitTicket);
    $('#refreshStats').addEventListener('click', loadStats);
    $('#modalClose').addEventListener('click', closeModal);
    $('#modal').addEventListener('click', function (e) { if (e.target === $('#modal')) closeModal(); });
    document.addEventListener('keydown', function (e) { if (e.key === 'Escape') closeModal(); });
  }

  // 把供内联 onclick 使用的函数挂到 window
  window.openTicket = openTicket;
  window.doAdopt = doAdopt;
  window.doReject = doReject;
  window.showAssignForm = showAssignForm;
  window.confirmAssign = confirmAssign;
  window.doAccept = doAccept;
  window.doFinish = doFinish;
  window.doRecord = doRecord;
  window.doVerify = doVerify;
  window.doRework = doRework;
  window.doClose = doClose;

  function boot() {
    bind();
    if (token) {
      api('GET', '/api/auth/me').then(function (me) {
        user = me;
        localStorage.setItem(LS.user, JSON.stringify(user));
        enterApp();
      }).catch(function () {
        clearAuth();
        showLogin();
      });
    } else {
      showLogin();
    }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', boot);
  } else {
    boot();
  }
})();
