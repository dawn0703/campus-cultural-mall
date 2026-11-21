(function () {
    'use strict';

    function el(id) { return document.getElementById(id); }

    function showAlert(target, message) {
        if (!target) { return; }
        target.textContent = message;
        target.hidden = false;
    }

    function hideAlert(target) {
        if (!target) { return; }
        target.hidden = true;
        target.textContent = '';
    }

    function setBusy(btn, busy, label) {
        if (!btn) { return; }
        btn.disabled = busy;
        if (busy) {
            btn.dataset.original = btn.textContent;
            btn.textContent = label || '处理中…';
        } else if (btn.dataset.original) {
            btn.textContent = btn.dataset.original;
        }
    }

    function errorText(err) {
        if (!err) { return '请求失败'; }
        if (err.status === 401) { return '登录已失效，请重新登录'; }
        if (err.status === 403) { return '没有权限执行该操作'; }
        if (err.status === 501) { return '该功能尚未实现：需要启用 mysql 配置档或等待相关模块完成'; }
        if (err.status === 0) { return '网络异常，请稍后重试'; }
        return err.message || ('请求失败（' + err.status + '）');
    }

    function redirectLogin() {
        window.location.assign('/login');
    }

    function initPickupPicker(form) {
        if (!form) { return; }
        var point = form.elements.pointId;
        var date = form.elements.pickupDate;
        var slot = form.elements.slotId;
        var message = el('pickup-status');
        var revision = 0;
        if (!point || !date || !slot) { return; }
        date.min = new Intl.DateTimeFormat('sv-SE', {
            timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit'
        }).format(new Date());
        date.value = date.min;
        function clearSelect(select, text) {
            select.textContent = '';
            var option = document.createElement('option');
            option.value = ''; option.textContent = text;
            select.appendChild(option);
        }
        async function loadSlots() {
            var current = ++revision;
            slot.disabled = true;
            clearSelect(slot, '请选择可用时段');
            if (!point.value || !date.value) { return; }
            message.textContent = '正在查询可预约时段…';
            try {
                var rows = await window.mallApi.request('/api/v1/pickup-points/' + encodeURIComponent(point.value) +
                    '/slots?date=' + encodeURIComponent(date.value));
                if (current !== revision) { return; }
                var count = 0;
                rows.forEach(function (row) {
                    var remaining = row.remaining == null ? row.capacity - row.bookedCount : row.remaining;
                    if (row.status !== 'OPEN' || remaining <= 0) { return; }
                    var option = document.createElement('option');
                    option.value = String(row.id);
                    option.textContent = window.mallApi.formatDate(row.startsAt) + ' — ' +
                        window.mallApi.formatDate(row.endsAt) + '（剩余 ' + remaining + '）';
                    slot.appendChild(option); count++;
                });
                slot.disabled = count === 0;
                message.textContent = count ? '提交时会再次检查名额。' : '当天暂无可预约时段，请更换日期或自提点。';
            } catch (err) {
                if (current !== revision) { return; }
                if (err.status === 401) { redirectLogin(); return; }
                message.textContent = err.status === 501 ? '自提预约正在开发，暂时无法选择时段。' : errorText(err);
            }
        }
        point.addEventListener('change', loadSlots);
        date.addEventListener('change', loadSlots);
        window.mallApi.request('/api/v1/pickup-points').then(function (rows) {
            clearSelect(point, '请选择自提点');
            rows.forEach(function (row) {
                var option = document.createElement('option');
                option.value = String(row.id); option.textContent = row.name + ' · ' + row.address;
                point.appendChild(option);
            });
            message.textContent = rows.length ? '' : '暂无可用自提点。';
        }).catch(function (err) {
            clearSelect(point, '暂不可预约'); point.disabled = true;
            if (err.status === 401) { redirectLogin(); return; }
            message.textContent = err.status === 501 ? '自提预约正在开发，暂时无法选择时段。' : errorText(err);
        });
    }

    async function logout() {
        try {
            await window.mallApi.request('/api/v1/auth/logout', { method: 'POST' });
        } catch (err) {
            if (err.status === 401) { redirectLogin(); return; }
            showAlert(el('list-alert'), '退出未成功：' + errorText(err));
            setBusy(el('logout-btn'), false);
            return;
        }
        redirectLogin();
    }

    function initList() {
        var userEl = el('current-user');
        var alertEl = el('list-alert');
        var loadingEl = el('list-loading');
        var emptyEl = el('list-empty');
        var listEl = el('order-list');
        var statusFilter = el('status-filter');
        var prevBtn = el('prev-page');
        var nextBtn = el('next-page');
        var pageInfo = el('page-info');
        var logoutBtn = el('logout-btn');

        var state = { page: 1, size: 12, status: '', total: 0 };

        if (logoutBtn) {
            logoutBtn.addEventListener('click', function () {
                setBusy(logoutBtn, true, '退出中…');
                logout();
            });
        }

        async function loadUser() {
            try {
                var me = await window.mallApi.request('/api/v1/auth/me', { method: 'GET' });
                if (userEl) {
                    userEl.textContent = me && me.displayName ? me.displayName : '未知用户';
                }
            } catch (err) {
                if (err.status === 401) { redirectLogin(); return; }
                if (userEl) { userEl.textContent = '加载失败'; }
            }
        }

        function renderItems(items) {
            listEl.textContent = '';
            items.forEach(function (item) {
                var li = document.createElement('li');
                var row = document.createElement('div');
                row.className = 'order-row';

                var left = document.createElement('div');
                var link = document.createElement('a');
                link.href = '/orders/' + encodeURIComponent(item.orderNo);
                link.textContent = item.orderNo;
                left.appendChild(link);

                var statusSpan = document.createElement('span');
                statusSpan.textContent = ' · ' + window.mallApi.statusLabel(item.status);
                left.appendChild(statusSpan);

                var right = document.createElement('div');
                var amount = document.createElement('span');
                amount.textContent = item.totalAmount + ' · ' + (item.paymentMode || '');
                right.appendChild(amount);

                row.appendChild(left);
                row.appendChild(right);
                li.appendChild(row);
                listEl.appendChild(li);
            });
        }

        async function load() {
            hideAlert(alertEl);
            if (loadingEl) { loadingEl.hidden = false; }
            if (emptyEl) { emptyEl.hidden = true; }
            listEl.textContent = '';
            var params = '?page=' + state.page + '&size=' + state.size;
            if (state.status) { params += '&status=' + encodeURIComponent(state.status); }
            try {
                var data = await window.mallApi.request('/api/v1/orders' + params, { method: 'GET' });
                var items = (data && data.items) || [];
                state.total = (data && data.total) || 0;
                if (items.length === 0) {
                    if (emptyEl) { emptyEl.hidden = false; }
                } else {
                    renderItems(items);
                }
                if (pageInfo) { pageInfo.textContent = '第 ' + state.page + ' 页'; }
                if (prevBtn) { prevBtn.disabled = state.page <= 1; }
                if (nextBtn) { nextBtn.disabled = state.page * state.size >= state.total; }
            } catch (err) {
                if (err.status === 401) { redirectLogin(); return; }
                showAlert(alertEl, errorText(err));
            } finally {
                if (loadingEl) { loadingEl.hidden = true; }
            }
        }

        if (statusFilter) {
            statusFilter.addEventListener('change', function () {
                state.status = statusFilter.value;
                state.page = 1;
                load();
            });
        }
        if (prevBtn) {
            prevBtn.addEventListener('click', function () {
                if (state.page > 1) { state.page -= 1; load(); }
            });
        }
        if (nextBtn) {
            nextBtn.addEventListener('click', function () {
                state.page += 1; load();
            });
        }

        loadUser();
        load();
    }

    function initDetail() {
        var orderNo = document.body.getAttribute('data-order-no') || '';
        var alertEl = el('detail-alert');
        var loadingEl = el('detail-loading');
        var contentEl = el('detail-content');
        var actionsCard = el('actions-card');
        var actionAlert = el('action-alert');
        var cancelForm = el('cancel-form');
        var rescheduleForm = el('reschedule-form');
        initPickupPicker(rescheduleForm);

        function setText(id, value) {
            var node = el(id);
            if (node) { node.textContent = value == null ? '' : String(value); }
        }

        function renderItems(items) {
            var list = el('order-items');
            list.textContent = '';
            (items || []).forEach(function (item) {
                var li = document.createElement('li');
                var name = document.createElement('div');
                name.textContent = item.productName + (item.spec ? '（' + item.spec + '）' : '');
                var detail = document.createElement('div');
                detail.className = 'hint';
                detail.textContent = '单价 ' + item.unitPrice + ' × ' + item.quantity +
                    (item.lineAmount ? ' = ' + item.lineAmount : '');
                li.appendChild(name);
                li.appendChild(detail);
                list.appendChild(li);
            });
        }

        function renderEvents(events) {
            var list = el('order-events');
            list.textContent = '';
            (events || []).forEach(function (ev) {
                var li = document.createElement('li');
                var line = ev.eventType || '';
                if (ev.fromStatus || ev.toStatus) {
                    line += '：' + (ev.fromStatus || '') + ' → ' + (ev.toStatus || '');
                }
                if (ev.reason) { line += '（' + ev.reason + '）'; }
                var time = document.createElement('div');
                time.className = 'hint';
                time.textContent = window.mallApi.formatDate(ev.createdAt);
                li.textContent = line;
                li.appendChild(time);
                list.appendChild(li);
            });
        }

        function render(detail) {
            var order = detail.order || {};
            setText('order-no', order.orderNo);
            setText('order-status', window.mallApi.statusLabel(order.status));
            setText('order-amount', order.totalAmount);
            setText('order-payment', order.paymentMode);
            setText('order-created', window.mallApi.formatDate(detail.createdAt));
            setText('contact-name', detail.contactName);
            setText('contact-phone', detail.contactPhone);
            setText('order-note', detail.note);
            setText('pickup-code', detail.pickupCode);

            var res = detail.reservation;
            if (res) {
                setText('pickup-point', res.pointName);
                setText('pickup-address', res.pointAddress);
                setText('pickup-time', window.mallApi.formatDate(res.startsAt) + ' - ' +
                    window.mallApi.formatDate(res.endsAt));
            }

            renderItems(detail.items);
            renderEvents(detail.events);

            var actions = detail.allowedActions || [];
            var canCancel = actions.indexOf('CANCEL') >= 0;
            var canReschedule = actions.indexOf('RESCHEDULE') >= 0;
            if (cancelForm) { cancelForm.hidden = !canCancel; }
            if (rescheduleForm) { rescheduleForm.hidden = !canReschedule; }
            if (actionsCard) { actionsCard.hidden = !(canCancel || canReschedule); }
        }

        async function load() {
            hideAlert(alertEl);
            if (loadingEl) { loadingEl.hidden = false; }
            if (contentEl) { contentEl.hidden = true; }
            try {
                var detail = await window.mallApi.request('/api/v1/orders/' + encodeURIComponent(orderNo), { method: 'GET' });
                render(detail);
                if (contentEl) { contentEl.hidden = false; }
            } catch (err) {
                if (err.status === 401) { redirectLogin(); return; }
                showAlert(alertEl, errorText(err));
            } finally {
                if (loadingEl) { loadingEl.hidden = true; }
            }
        }

        if (cancelForm) {
            cancelForm.addEventListener('submit', async function (ev) {
                ev.preventDefault();
                hideAlert(actionAlert);
                var reason = cancelForm.reason.value.trim();
                if (!reason) {
                    showAlert(actionAlert, '请填写取消原因');
                    return;
                }
                var btn = cancelForm.querySelector('button[type="submit"]');
                setBusy(btn, true, '提交中…');
                try {
                    await window.mallApi.request('/api/v1/orders/' + encodeURIComponent(orderNo) + '/cancel', {
                        method: 'POST',
                        body: { reason: reason }
                    });
                    load();
                } catch (err) {
                    if (err.status === 401) { redirectLogin(); return; }
                    showAlert(actionAlert, errorText(err));
                } finally {
                    setBusy(btn, false);
                }
            });
        }

        if (rescheduleForm) {
            rescheduleForm.addEventListener('submit', async function (ev) {
                ev.preventDefault();
                hideAlert(actionAlert);
                var slotId = Number(rescheduleForm.slotId.value);
                if (!Number.isSafeInteger(slotId) || slotId <= 0) {
                    showAlert(actionAlert, '请输入有效的时段 ID');
                    return;
                }
                var btn = rescheduleForm.querySelector('button[type="submit"]');
                setBusy(btn, true, '提交中…');
                try {
                    await window.mallApi.request('/api/v1/orders/' + encodeURIComponent(orderNo) + '/reservation', {
                        method: 'PUT',
                        body: { slotId: slotId }
                    });
                    load();
                } catch (err) {
                    if (err.status === 401) { redirectLogin(); return; }
                    showAlert(actionAlert, errorText(err));
                } finally {
                    setBusy(btn, false);
                }
            });
        }

        load();
    }

    function initCheckout() {
        var alertEl = el('checkout-alert');
        var loadingEl = el('checkout-loading');
        var cartList = el('cart-list');
        var form = el('checkout-form');
        var submitBtn = el('submit-btn');
        var retryBtn = el('retry-btn');
        var resetBtn = el('reset-btn');

        var idempotencyKey = null;
        var frozenBody = null;
        var submittedSignature = null;
        var cartReady = false;
        initPickupPicker(form);

        function newKey() {
            if (window.crypto && typeof window.crypto.randomUUID === 'function') {
                return window.crypto.randomUUID();
            }
            return null;
        }

        function renderCart(items) {
            cartList.textContent = '';
            var anyAvailable = false;
            (items || []).forEach(function (item) {
                var li = document.createElement('li');
                var row = document.createElement('div');
                row.className = 'cart-row';

                var label = document.createElement('label');
                var cb = document.createElement('input');
                cb.type = 'checkbox';
                cb.value = String(item.id);
                cb.disabled = !item.available;
                if (item.available) { anyAvailable = true; }
                label.appendChild(cb);
                label.appendChild(document.createTextNode(' ' + item.productName +
                    (item.spec ? '（' + item.spec + '）' : '')));

                var info = document.createElement('span');
                info.className = 'hint';
                info.textContent = '单价 ' + item.unitPrice + ' × ' + item.quantity +
                    (item.available ? '' : ' · 不可购买');

                row.appendChild(label);
                row.appendChild(info);
                li.appendChild(row);
                cartList.appendChild(li);
            });
            return anyAvailable;
        }

        async function loadCart() {
            hideAlert(alertEl);
            if (loadingEl) { loadingEl.hidden = false; }
            try {
                var items = await window.mallApi.request('/api/v1/cart', { method: 'GET' });
                var anyAvailable = renderCart(items);
                cartReady = anyAvailable;
                if (submitBtn) { submitBtn.disabled = !anyAvailable; }
                if (!anyAvailable) {
                    showAlert(alertEl, '购物车中没有可购买的商品。');
                }
            } catch (err) {
                cartReady = false;
                if (submitBtn) { submitBtn.disabled = true; }
                if (err.status === 401) { redirectLogin(); return; }
                if (err.status === 501) {
                    showAlert(alertEl, '购物车接口尚未实现（501）：需要启用 mysql 配置档或等待购物车模块完成，暂无法结算。');
                } else {
                    showAlert(alertEl, errorText(err));
                }
            } finally {
                if (loadingEl) { loadingEl.hidden = true; }
            }
        }

        function collectBody() {
            var ids = [];
            cartList.querySelectorAll('input[type="checkbox"]:checked').forEach(function (cb) {
                ids.push(Number(cb.value));
            });
            var slotId = Number(form.slotId.value);
            return {
                cartItemIds: ids,
                slotId: slotId,
                contactName: form.contactName.value.trim(),
                contactPhone: form.contactPhone.value.trim(),
                note: form.note.value.trim()
            };
        }

        function validate(body) {
            if (!body.cartItemIds.length) { return '请选择至少一件商品'; }
            if (!Number.isSafeInteger(body.slotId) || body.slotId <= 0) { return '请输入有效的取货时段 ID'; }
            if (!body.contactName) { return '请填写联系人'; }
            if (!body.contactPhone) { return '请填写联系电话'; }
            return null;
        }

        async function submit(body, key) {
            hideAlert(alertEl);
            setBusy(submitBtn, true, '提交中…');
            try {
                var result = await window.mallApi.request('/api/v1/orders', {
                    method: 'POST',
                    body: body,
                    headers: { 'Idempotency-Key': key }
                });
                var orderNo = result && result.orderNo ? result.orderNo : (result && result.order && result.order.orderNo);
                if (orderNo) {
                    window.location.assign('/orders/' + encodeURIComponent(orderNo));
                } else {
                    showAlert(alertEl, '下单成功，但未返回订单号，请前往订单列表查看。');
                }
            } catch (err) {
                if (err.status === 401) { redirectLogin(); return; }
                if (err.outcomeUnknown) {
                    frozenBody = body;
                    if (retryBtn) { retryBtn.hidden = false; }
                    if (resetBtn) { resetBtn.hidden = false; }
                    showAlert(alertEl, '提交结果未知，请使用相同请求重试；如需修改，请先到“我的订单”核查，确认未生成订单后再重新编辑。');
                } else {
                    showAlert(alertEl, errorText(err));
                }
            } finally {
                setBusy(submitBtn, false);
            }
        }

        if (form) {
            form.addEventListener('submit', async function (ev) {
                ev.preventDefault();
                if (!cartReady) {
                    showAlert(alertEl, '购物车不可用，无法提交订单。');
                    return;
                }
                if (frozenBody) {
                    showAlert(alertEl, '存在未确认的提交，请先重试或放弃后重新下单。');
                    return;
                }
                var body = collectBody();
                var problem = validate(body);
                if (problem) {
                    showAlert(alertEl, problem);
                    return;
                }
                var signature = JSON.stringify(body);
                if (!idempotencyKey || submittedSignature !== signature) {
                    idempotencyKey = newKey();
                    submittedSignature = signature;
                    if (!idempotencyKey) {
                        showAlert(alertEl, '浏览器不支持安全随机数，无法安全下单。');
                        return;
                    }
                }
                await submit(body, idempotencyKey);
            });
        }

        if (retryBtn) {
            retryBtn.addEventListener('click', async function () {
                if (!frozenBody || !idempotencyKey) { return; }
                await submit(frozenBody, idempotencyKey);
            });
        }

        if (resetBtn) {
            resetBtn.addEventListener('click', function () {
                frozenBody = null;
                idempotencyKey = null;
                submittedSignature = null;
                if (retryBtn) { retryBtn.hidden = true; }
                if (resetBtn) { resetBtn.hidden = true; }
                hideAlert(alertEl);
                loadCart();
            });
        }

        loadCart();
    }

    document.addEventListener('DOMContentLoaded', function () {
        if (!window.mallApi) { return; }
        var page = document.body.getAttribute('data-page');
        if (page === 'list') { initList(); }
        if (page === 'detail') { initDetail(); }
        if (page === 'checkout') { initCheckout(); }
    });
})();
