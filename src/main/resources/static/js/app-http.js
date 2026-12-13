/*
 * Alice's Simple Mind Maps
 * Copyright (C) 2026 Miss Alice & Saidone
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

(() => {
    function httpError(message, status) {
        const error = new Error(message);
        error.status = status;
        return error;
    }

    async function request(url, options = {}, {
        format = 'json', messages = {}, sessionStatuses = [401], serverMessages = false,
        sessionMessage = globalThis.MindMapI18n.t('js.session.expired'),
        httpErrorMessage
    } = {}) {
        const response = await fetchResponse(url, options);
        if (response.redirected || sessionStatuses.includes(response.status)) throw httpError(sessionMessage, 401);
        if (!response.ok) {
            const body = serverMessages ? await response.json().catch(() => ({})) : {};
            throw httpError(messages[response.status] || body?.detail || body?.message || httpErrorMessage
                || globalThis.MindMapI18n.t('js.http.failed', response.status), response.status);
        }
        return readResponse(response, format);
    }

    async function fetchResponse(url, options) {
        try {
            const headers = new Headers(options.headers);
            const method = (options.method || 'GET').toUpperCase();
            const target = new URL(url, location.href);
            if (!['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(method) && target.origin === location.origin) {
                const token = document.querySelector('meta[name="_csrf"]')?.content;
                const header = document.querySelector('meta[name="_csrf_header"]')?.content;
                if (token && header) headers.set(header, token);
            }
            return await fetch(url, { ...options, headers });
        } catch (error) {
            if (error.name === 'AbortError') throw error;
            throw new Error(globalThis.MindMapI18n.t('js.connection.failed'));
        }
    }

    async function readResponse(response, format) {
        const contentType = response.headers.get('Content-Type') || '';
        if (format === 'empty') {
            if (contentType.includes('text/html')) throw new Error(globalThis.MindMapI18n.t('js.response.unexpected'));
            return undefined;
        }
        let expected;
        switch (format) {
            case 'json':
            case 'json-file':
                expected = /application\/(?:[\w.-]+\+)?json/i;
                break;
            case 'image':
                expected = /image\//i;
                break;
            case 'png':
                expected = /image\/png/i;
                break;
            case 'zip':
                expected = /application\/zip/i;
                break;
            default:
                expected = /application\/pdf/i;
        }
        if (!expected.test(contentType)) throw new Error(globalThis.MindMapI18n.t('js.response.unexpected'));
        try {
            const result = format === 'json' ? await response.json() : await response.blob();
            if (format === 'json' && (!result || typeof result !== 'object' || Array.isArray(result))) throw new Error('Invalid response');
            return result;
        } catch {
            throw new Error(globalThis.MindMapI18n.t('js.response.incomplete'));
        }
    }

    globalThis.MindMapHttp = { request };
})();
