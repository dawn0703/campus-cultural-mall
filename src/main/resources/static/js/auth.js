(function () {
    'use strict';

    function showAlert(el, message) {
        if (!el) { return; }
        el.textContent = message;
        el.hidden = false;
    }

    function hideAlert(el) {
        if (!el) { return; }
        el.hidden = true;
        el.textContent = '';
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
        if (err.status === 401) { return '用户名或密码错误'; }
        if (err.status === 409) { return '用户名已存在'; }
        if (err.status === 400) { return err.message || '输入不合法'; }
        if (err.status === 0) { return '网络异常，请稍后重试'; }
        return err.message || ('请求失败（' + err.status + '）');
    }

    function initLogin() {
        var form = document.getElementById('login-form');
        if (!form) { return; }
        var alertEl = document.getElementById('login-alert');
        var btn = form.querySelector('button[type="submit"]');

        form.addEventListener('submit', async function (ev) {
            ev.preventDefault();
            hideAlert(alertEl);
            var username = form.username.value.trim();
            var password = form.password.value;
            if (!username || !password) {
                showAlert(alertEl, '请填写用户名和密码');
                return;
            }
            setBusy(btn, true, '登录中…');
            try {
                await window.mallApi.request('/api/v1/auth/login', {
                    method: 'POST',
                    body: { username: username, password: password }
                });
                form.reset();
                window.location.assign('/orders');
            } catch (err) {
                showAlert(alertEl, errorText(err));
                setBusy(btn, false);
            }
        });
    }

    function initRegister() {
        var form = document.getElementById('register-form');
        if (!form) { return; }
        var alertEl = document.getElementById('register-alert');
        var successEl = document.getElementById('register-success');
        var btn = form.querySelector('button[type="submit"]');

        form.addEventListener('submit', async function (ev) {
            ev.preventDefault();
            hideAlert(alertEl);
            hideAlert(successEl);
            var username = form.username.value.trim();
            var displayName = form.displayName.value.trim();
            var password = form.password.value;
            var confirm = form.confirmPassword.value;

            if (!username || !displayName || !password) {
                showAlert(alertEl, '请完整填写注册信息');
                return;
            }
            if (password !== confirm) {
                showAlert(alertEl, '两次输入的密码不一致');
                return;
            }
            setBusy(btn, true, '注册中…');
            try {
                await window.mallApi.request('/api/v1/auth/register', {
                    method: 'POST',
                    body: { username: username, password: password, displayName: displayName }
                });
                form.reset();
                showAlert(successEl, '注册成功，请前往登录。');
            } catch (err) {
                showAlert(alertEl, errorText(err));
            } finally {
                setBusy(btn, false);
            }
        });
    }

    document.addEventListener('DOMContentLoaded', function () {
        if (!window.mallApi) { return; }
        var page = document.body.getAttribute('data-page');
        if (page === 'login') { initLogin(); }
        if (page === 'register') { initRegister(); }
    });
})();
