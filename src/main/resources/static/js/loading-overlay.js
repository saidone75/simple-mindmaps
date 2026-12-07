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

(function () {
    function loadingOverlay() {
        let el = document.getElementById('loading-overlay');
        if (!el) {
            el = document.createElement('div');
            el.id = 'loading-overlay';
            el.innerHTML = '<div class="loading-icon" aria-hidden="true">🐇</div><div class="loading-status"><p></p><progress class="loading-progress" data-loading-progress aria-label="" hidden></progress><small data-loading-detail aria-live="off"></small></div>';
            el.querySelector('progress').setAttribute('aria-label', globalThis.MindMapI18n.t('js.preparing.map'));
            document.body.appendChild(el);
        }
        return el;
    }

    function updateLoading(msg, detail = '', progressState = null) {
        const el = loadingOverlay();
        const message = el.querySelector('p');
        if (message.textContent !== msg) message.textContent = msg || globalThis.MindMapI18n.t('js.caricamento2');
        const bar = el.querySelector('[data-loading-progress]');
        if (bar) {
            bar.hidden = progressState === null;
            const total = Math.max(0, Number(progressState?.totalNodes) || 0);
            if (total > 0) {
                const completed = Math.max(0, Math.min(total, Number(progressState.completedNodes) || 0));
                bar.max = total;
                bar.value = completed;
                bar.setAttribute('aria-valuetext', globalThis.MindMapI18n.t('js.0.nodi.preparati.su.1', completed, total));
            } else {
                bar.removeAttribute('value');
                bar.removeAttribute('aria-valuetext');
            }
        }
        const details = el.querySelector('[data-loading-detail]');
        if (details) {
            details.textContent = detail;
            details.hidden = !detail;
        }
    }

    function showLoading(msg) {
        const el = loadingOverlay();
        updateLoading(msg);
        el.style.display = 'flex';
        el.setAttribute('aria-busy', 'true');
    }

    function hideLoading() {
        const el = document.getElementById('loading-overlay');
        if (!el) return;
        el.style.display = 'none';
        el.setAttribute('aria-busy', 'false');
    }

    globalThis.showLoading = showLoading;
    globalThis.updateLoading = updateLoading;
    globalThis.hideLoading = hideLoading;

    function resetLoadingOverlay() {
        hideLoading();
    }

    // Ensure overlays are hidden when a page is restored from browser history (bfcache)
    // or when the tab regains visibility after a navigation.
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', resetLoadingOverlay, { once: true });
    } else {
        resetLoadingOverlay();
    }

    window.addEventListener('pageshow', resetLoadingOverlay);
})();
