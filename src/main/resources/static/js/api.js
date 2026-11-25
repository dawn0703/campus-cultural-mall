(function () {
    'use strict';

    var API_PREFIX = '/api/v1/';

    var statusLabels = {
        PLACED: '已下单',
        READY: '待取货',
        COMPLETED: '已完成',
        CANCELLED: '已取消'
    };

    function statusLabel(status) {
        return statusLabels[status] || status || '';
    }

    function formatDate(value) {
        if (!value) {
            return '';
        }
        var date = new Date(value);
        if (isNaN(date.getTime())) {
            return String(value);
        }
        try {
            return new Intl.DateTimeFormat('zh-CN', {
                timeZone: 'Asia/Shanghai',
                year: 'numeric', month: '2-digit', day: '2-digit',
                hour: '2-digit', minute: '2-digit'
            }).format(date);
        } catch (e) {
            return date.toISOString();
        }
    }

    function sanitizeMessage(text) {
        if (typeof text !== 'string') {
            return '';
        }
        return text.replace(/[<>]/g, '').slice(0, 300);
    }

    function makeError(status, code, message) {
        var err = new Error(message || ('请求失败（' + status + '）'));
        err.status = status;
        err.code = code;
        return err;
    }

    async function fetchCsrf() {
        var res = await fetch('/api/v1/csrf', {
            method: 'GET',
            credentials: 'same-origin',
            headers: { 'Accept': 'application/json' }
        });
        if (!res.ok) {
            throw makeError(res.status, 'CSRF_FAILED', '无法获取安全令牌');
        }
        var json = await res.json();
        var data = json && json.data ? json.data : {};
        if (!data.token || !data.headerName) {
            throw makeError(res.status, 'CSRF_MISSING', '安全令牌缺失');
        }
        return data;
    }

    async function request(path, options) {
        options = options || {};
        if (typeof path !== 'string' || path.indexOf(API_PREFIX) !== 0) {
            throw makeError(0, 'BAD_PATH', '非法接口路径');
        }
        var method = (options.method || 'GET').toUpperCase();
        var headers = Object.assign({ 'Accept': 'application/json' }, options.headers || {});
        var body = options.body;

        if (method !== 'GET' && method !== 'HEAD') {
            var csrf = await fetchCsrf();
            headers[csrf.headerName] = csrf.token;
        }

        var fetchInit = {
            method: method,
            credentials: 'same-origin',
            headers: headers
        };

        if (body !== undefined && body !== null) {
            headers['Content-Type'] = 'application/json';
            fetchInit.body = typeof body === 'string' ? body : JSON.stringify(body);
        }

        var res;
        try {
            res = await fetch(path, fetchInit);
        } catch (netErr) {
            var unknown = makeError(0, 'NETWORK', '网络异常，结果未知');
            unknown.outcomeUnknown = true;
            throw unknown;
        }

        var json = null;
        try {
            json = await res.json();
        } catch (e) {
            var unreadable = makeError(res.status, 'UNREADABLE_RESPONSE', '无法确认服务器处理结果，请核查后重试');
            unreadable.outcomeUnknown = method !== 'GET' && method !== 'HEAD';
            throw unreadable;
        }

        if (!res.ok) {
            var code = json && json.code ? String(json.code) : '';
            var msg = json && json.message ? sanitizeMessage(json.message) : '';
            var failed = makeError(res.status, code, msg);
            failed.outcomeUnknown = (method !== 'GET' && method !== 'HEAD') &&
                ((res.status >= 500 && res.status !== 501) || code === 'IDEMPOTENCY_CONFLICT');
            throw failed;
        }

        if (!json || json.code !== 'OK' || json.data === undefined) {
            var invalid = makeError(res.status, 'UNREADABLE_RESPONSE', '服务器返回格式异常，请核查处理结果');
            invalid.outcomeUnknown = method !== 'GET' && method !== 'HEAD';
            throw invalid;
        }

        if (json && json.data !== undefined) {
            return json.data;
        }
        return json;
    }

    window.mallApi = {
        request: request,
        fetchCsrf: fetchCsrf,
        statusLabel: statusLabel,
        statusLabels: statusLabels,
        formatDate: formatDate
    };
})();
