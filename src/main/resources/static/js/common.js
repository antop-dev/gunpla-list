// 화면 문구 — 서버가 화면 언어에 맞춰 렌더링한 /js/i18n/{lang}.js (I18nMessageController) 가 window.I18N_MESSAGES 를 채운다
// 문구는 서버의 messages*.properties 에서만 관리하고, JS 는 키로만 꺼내 쓴다 — common.js 보다 먼저 불러와야 한다
// 문구 안의 {0}, {1} … 자리에는 args 를 순서대로 넣는다 — 예: t('onSale.selected', 3). 없는 키는 키를 그대로 보여준다
function t(key, ...args) {
    const message = window.I18N_MESSAGES?.[key] ?? key;
    return args.length ? message.replace(/\{(\d+)\}/g, (m, i) => (args[i] ?? m)) : message;
}

// 화면에 보여줄 제품명 — 서버가 화면 언어에 맞춰 고른 displayName (없으면 한국어 제품명)
function productDisplayName(p) {
    return p?.displayName || p?.name || '';
}

// 제품명 검색 대상 — 어느 언어로 검색해도 찾을 수 있게 한국어/영어/일본어 제품명을 모두 합친다
function productNamesText(p) {
    return [p?.name, p?.nameEn, p?.nameJa].filter(Boolean).join(' ');
}

// 화면에 보여줄 등급명 — 풀 메카닉스(FM)와 무등급(OTHER)만 화면 언어에 맞는 문구로 바꾸고, 나머지는 등급값을 그대로 쓴다
function gradeLabel(grade) {
    if (grade === 'FM') return t('grade.fm');
    return grade === 'OTHER' ? t('grade.other') : (grade || '');
}

const GRADE_COLORS = {
    EG:   '#0891B2',
    SD:   '#DB2777',
    HG:   '#2563EB',
    RE:   '#EA580C',
    RG:   '#4B5563',
    MG:   '#059669',
    MGSD: '#7C3AED',
    MGEX: '#D4AF37',
    PG:   '#991B1B',
    FM:   '#65A30D',
};

// 팝업(모달/라이트박스/확인창)을 브라우저 뒤로가기 또는 ESC 키로 닫을 수 있게 해주는 공용 히스토리 스택
// - 팝업을 열 때: PopupNav.open(closeFn) 호출 — 히스토리를 한 칸 쌓고 뒤로가기/ESC 시 실행할 closeFn 을 등록
// - 팝업을 (뒤로가기/ESC 가 아닌) 버튼/배경클릭 등으로 직접 닫을 때: 그 close 함수 안에서 PopupNav.close() 호출
//   — 쌓아둔 히스토리를 정리한다(popstate 를 한 번 더 발생시키지만 closingViaPopstate 플래그로 무시됨)
// 팝업 위에 팝업이 겹쳐 뜬 경우 뒤로가기/ESC 를 누르면 가장 위에 있는 팝업부터 순서대로 닫힌다
const PopupNav = (function () {
    const stack = [];
    // popstate 로 인해 이미 브라우저가 히스토리를 정리한 상태에서 closeFn 이 실행 중임을 표시
    // — 이 동안에는 close() 가 다시 history.back() 을 호출하지 않아야 한다(이중 이동 방지)
    let closingViaPopstate = false;
    // close() 자신이 history.back() 을 호출해 발생시킨 popstate 인지 표시
    // — 이미 close() 쪽에서 스택 정리와 closeFn 실행을 마쳤으므로, 뒤따라오는 이 popstate 는
    //   또 한 번 스택을 pop 해 그 아래 팝업까지 닫아버리지 않도록 그냥 소비만 하고 무시해야 한다
    let skipNextPopstate = false;

    window.addEventListener('popstate', () => {
        if (skipNextPopstate) {
            skipNextPopstate = false;
            return;
        }
        const closeFn = stack.pop();
        if (!closeFn) return;
        closingViaPopstate = true;
        closeFn();
        closingViaPopstate = false;
    });

    // ESC 는 가장 위 팝업의 close 버튼을 누른 것과 동일하게 동작한다 (그 closeFn 이 알아서 PopupNav.close() 를 호출한다)
    window.addEventListener('keydown', (e) => {
        if (e.key !== 'Escape' || stack.length === 0) return;
        stack[stack.length - 1]();
    });

    return {
        open(closeFn) {
            stack.push(closeFn);
            history.pushState({ popup: true }, '');
        },
        close() {
            if (closingViaPopstate) return;
            if (stack.length === 0) return;
            stack.pop();
            skipNextPopstate = true;
            history.back();
        },
    };
})();

// Toast notifications
const Toast = {
    show(message, type = 'success') {
        let container = document.getElementById('toast-container');
        if (!container) {
            container = document.createElement('div');
            container.id = 'toast-container';
            container.className = 'toast-container';
            document.body.appendChild(container);
        }
        const toast = document.createElement('div');
        toast.className = `toast toast-${type}`;
        toast.textContent = message;
        container.appendChild(toast);
        setTimeout(() => toast.remove(), 3500);
    },
    success(msg) { this.show(msg, 'success'); },
    error(msg) { this.show(msg, 'error'); },
    info(msg) { this.show(msg, 'info'); }
};

// Confirm dialog
const Confirm = {
    show(message) {
        return new Promise(resolve => {
            let overlay = document.getElementById('confirm-overlay');
            if (!overlay) {
                overlay = document.createElement('div');
                overlay.id = 'confirm-overlay';
                overlay.className = 'confirm-overlay';
                overlay.innerHTML = `
                    <div class="confirm-box">
                        <p class="confirm-text" id="confirm-text"></p>
                        <div class="confirm-actions">
                            <button class="btn btn-danger" id="confirm-ok">${t('common.ok')}</button>
                            <button class="btn btn-secondary" id="confirm-cancel">${t('common.cancel')}</button>
                        </div>
                    </div>`;
                document.body.appendChild(overlay);
            }
            document.getElementById('confirm-text').textContent = message;
            overlay.classList.add('active');
            const ok = document.getElementById('confirm-ok');
            const cancel = document.getElementById('confirm-cancel');
            const cleanup = (result) => {
                overlay.classList.remove('active');
                ok.onclick = null;
                cancel.onclick = null;
                PopupNav.close();
                resolve(result);
            };
            // 뒤로가기를 누르면 취소로 간주
            PopupNav.open(() => cleanup(false));
            ok.onclick = () => cleanup(true);
            cancel.onclick = () => cleanup(false);
        });
    }
};

// API helper
// nginx 하위 경로(context-path) 배포 지원: Thymeleaf 에서 window.CONTEXT_PATH 에 주입된 값을 사용
const _ctxPath = (window.CONTEXT_PATH || '/').replace(/\/$/, '');
function _url(path) { return path.startsWith('/') ? _ctxPath + path : path; }

// Spring Security CSRF — 서버가 내려준 XSRF-TOKEN 쿠키 값을 X-XSRF-TOKEN 헤더로 돌려보낸다
function csrfHeaders() {
    const m = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
    return m ? { 'X-XSRF-TOKEN': decodeURIComponent(m[1]) } : {};
}

const Api = {
    async request(url, options = {}) {
        const resp = await fetch(_url(url), {
            headers: { 'Content-Type': 'application/json', ...csrfHeaders(), ...options.headers },
            ...options
        });
        if (!resp.ok) {
            const err = await resp.json().catch(() => ({ message: 'Error' }));
            throw new Error(err.message || `HTTP ${resp.status}`);
        }
        if (resp.status === 204) return null;
        return resp.json();
    },
    get(url) { return this.request(url); },
    post(url, body) { return this.request(url, { method: 'POST', body: JSON.stringify(body) }); },
    put(url, body) { return this.request(url, { method: 'PUT', body: JSON.stringify(body) }); },
    delete(url) { return this.request(url, { method: 'DELETE' }); },
    async upload(url, file) {
        const fd = new FormData();
        fd.append('file', file);
        const resp = await fetch(_url(url), { method: 'POST', body: fd, headers: csrfHeaders() });
        if (!resp.ok) {
            const err = await resp.json().catch(() => ({ message: 'Error' }));
            throw new Error(err.message || `HTTP ${resp.status}`);
        }
        return resp.json();
    }
};

// ---- 관리자 검색 콤보박스 (Tom Select 단일 선택) ----
// 브라우저 기본 select 는 펼친 목록을 OS 가 그려 사이트 스타일과 맞지 않으므로 Tom Select 로 바꾼다
// 값 읽기(select.value)와 change 이벤트는 Tom Select 가 원본 select 에 반영하므로 기존 코드 그대로 동작한다
function initSearchSelect(el) {
    if (!el || el.tomselect || typeof TomSelect === 'undefined') return null;
    return new TomSelect(el, {
        controlInput: null,      // 검색 입력칸 없이 목록에서 고르기만 한다
        allowEmptyOption: true,  // "등급 전체" 같은 빈 값 옵션도 항목으로 유지
        maxOptions: null,
    });
}

// 코드에서 값을 바꿀 때 사용 — Tom Select 가 붙어 있으면 화면 표시도 함께 바꾼다 (change 이벤트는 발생시키지 않음)
function setSelectValue(el, value) {
    if (el?.tomselect) el.tomselect.setValue(value, true);
    else if (el) el.value = value;
}

// select 의 option 을 innerHTML 로 다시 그린 뒤 호출 — Tom Select 의 목록과 선택값을 원본 select 에 맞춘다
function syncSelectOptions(el) {
    el?.tomselect?.sync();
}

document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('.admin-main .toolbar select.search-select').forEach(initSearchSelect);
});

// 출시년도 FROM-TO 처럼 입력칸 두 개를 하나로 묶은 .search-range 입력창 동작
// 숫자만 4자리까지 받고, FROM 을 4자리 채우면 TO 로, 빈 TO 에서 Backspace 를 누르면 FROM 으로 이동한다
document.addEventListener('input', e => {
    const input = e.target;
    if (!input.classList?.contains('search-range-input')) return;
    const digits = input.value.replace(/\D/g, '').slice(0, 4);
    if (input.value !== digits) {
        input.value = digits;
        input.dispatchEvent(new Event('input', { bubbles: true }));
        return;
    }
    const inputs = [...input.closest('.search-range').querySelectorAll('.search-range-input')];
    if (digits.length === 4 && input === inputs[0] && e.inputType?.startsWith('insert')) inputs[1].focus();
});
document.addEventListener('keydown', e => {
    const input = e.target;
    if (e.key !== 'Backspace' || !input.classList?.contains('search-range-input') || input.value) return;
    const inputs = [...input.closest('.search-range').querySelectorAll('.search-range-input')];
    if (input === inputs[1]) {
        e.preventDefault();
        inputs[0].focus();
    }
});

function debounce(fn, delay) {
    let timer;
    return (...args) => {
        clearTimeout(timer);
        timer = setTimeout(() => fn(...args), delay);
    };
}

// 서버 조회 중 그리드에 띄우는 로딩 오버레이 — 그리드 옵션 overlayLoadingTemplate 에 넣는다
const GRID_LOADING_OVERLAY =
    '<span style="color:var(--text-secondary)"><i class="fa-solid fa-spinner fa-spin"></i> ' + t('common.loading') + '</span>';

// 서버 조회 중 표시 — 검색 버튼 아이콘을 스피너로 바꾸고 그리드에 로딩 오버레이를 띄운다
// lockButtons 는 아이콘은 그대로 두고 조회가 끝날 때까지 누르지 못하게만 한다 (새로고침 버튼 등)
// 반환된 함수를 호출하면 원래대로 돌아온다 (조회가 겹치면 마지막 조회가 끝날 때 호출할 것)
function startGridLoading(gridApi, button, lockButtons = []) {
    const icon = button?.querySelector('i');
    if (icon) {
        // 겹친 조회에서 스피너를 원래 아이콘으로 기억하지 않도록 처음 한 번만 저장한다
        button.dataset.icon ??= icon.className;
        icon.className = 'fa-solid fa-spinner fa-spin';
        button.disabled = true;
    }
    lockButtons.forEach(b => { if (b) b.disabled = true; });
    gridApi.setGridOption('loading', true);
    return () => {
        if (icon) {
            icon.className = button.dataset.icon;
            button.disabled = false;
        }
        lockButtons.forEach(b => { if (b) b.disabled = false; });
        // loading 을 끄면 행이 없을 때 '데이터 없음' 오버레이는 그리드가 알아서 보여준다
        gridApi.setGridOption('loading', false);
    };
}

// async 함수가 끝나기 전에 들어오는 호출은 무시한다
// 서버사이드 검색에서 Enter 를 누르고 있거나 연타해도, 이전 검색이 끝날 때까지 검색 API 를 다시 호출하지 않도록 할 때 쓴다
function ignoreWhileRunning(fn) {
    let running = false;
    return async (...args) => {
        if (running) return;
        running = true;
        try {
            return await fn(...args);
        } finally {
            running = false;
        }
    };
}

function hexToRgba(hex, alpha) {
    const r = parseInt(hex.slice(1, 3), 16);
    const g = parseInt(hex.slice(3, 5), 16);
    const b = parseInt(hex.slice(5, 7), 16);
    return `rgba(${r},${g},${b},${alpha})`;
}

function escHtml(str) {
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

// href 에 넣을 외부 URL — http(s) 가 아니면(javascript: 등) '#' 으로 바꾼다. 결과는 escHtml 을 한 번 더 거쳐 출력할 것
function safeUrl(url) {
    const s = String(url ?? '').trim();
    return /^https?:\/\//i.test(s) ? s : '#';
}

// 그리드 박스아트 셀에 덧붙이는 장수 표시 — 박스아트가 두 장 이상일 때만 보여준다 (.cell-boxart 안에 넣는다)
function boxArtCountHtml(product) {
    const count = product?.boxArts?.length || 0;
    return count > 1
        ? `<span class="cell-boxart-count" title="${t('boxArt.count', count)}"><i class="fa-regular fa-images"></i>${count}</span>`
        : '';
}

// 검색어를 공백 기준으로 토큰화 (다중 단어 AND 매칭에 사용)
function tokenizeSearchQuery(query) {
    return String(query || '').trim().toLowerCase().split(/\s+/).filter(Boolean);
}

// text 안에 query 의 모든 토큰이 (순서 무관) 부분 문자열로 포함되면 true
function matchesAllTokens(text, query) {
    const tokens = tokenizeSearchQuery(query);
    if (tokens.length === 0) return true;
    const lowerText = String(text || '').toLowerCase();
    return tokens.every(t => lowerText.includes(t));
}

function highlightText(text, keyword) {
    const esc = s => String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
    if (!text) return '';
    const str = String(text);
    const tokens = tokenizeSearchQuery(keyword);
    if (tokens.length === 0) return esc(str);
    const lowerStr = str.toLowerCase();
    // 여러 토큰을 하이라이트할 때 겹치는 구간은 가장 긴 매칭을 우선 적용
    let result = '', i = 0;
    while (i < str.length) {
        let bestLen = 0;
        for (const t of tokens) {
            if (t.length > bestLen && lowerStr.startsWith(t, i)) bestLen = t.length;
        }
        if (bestLen > 0) {
            result += `<mark class="search-highlight">${esc(str.slice(i, i + bestLen))}</mark>`;
            i += bestLen;
        } else {
            result += esc(str[i]);
            i += 1;
        }
    }
    return result;
}

// 가격 표시는 JPY/KRW 만 지원 — CNY/USD 는 DB 에 저장은 되지만 화면에 표시하지 않음
function formatPrice(currency, price) {
    if (!currency || price == null || price === '') return '';
    const n = Number(price).toLocaleString();
    if (currency === 'JPY') return `¥ ${n}`;
    if (currency === 'KRW') return `₩ ${n}`;
    return '';
}

// Release date formatter: yyyy.MM
function formatReleaseDate(year, month) {
    if (!year) return '';
    if (!month) return String(year);
    return `${year}.${String(month).padStart(2, '0')}`;
}

// 년월 선택 팝업 피커
// options.months: 12개 월 레이블 배열 (기본값 영문 약어, 한국어는 KO_MONTHS 전달)
function createMonthYearPicker(inputEl, options = {}) {
    let popup = null;
    let currentYear = new Date().getFullYear();

    const MONTHS = options.months || ['Jan','Feb','Mar','Apr','May','Jun','Jul','Aug','Sep','Oct','Nov','Dec'];

    function parseValue() {
        const v = inputEl.value;
        if (!v) return { year: null, month: null };
        // Support both "YYYY-MM" and "YYYY.MM"
        const m = v.match(/^(\d{4})[-.](\d{1,2})$/);
        if (m) return { year: parseInt(m[1]), month: parseInt(m[2]) };
        return { year: null, month: null };
    }

    function openPicker() {
        if (popup) popup.remove();
        const { year } = parseValue();
        currentYear = year || new Date().getFullYear();
        popup = document.createElement('div');
        popup.className = 'date-picker-popup';
        renderPicker();
        const rect = inputEl.getBoundingClientRect();
        popup.style.top = (rect.bottom + window.scrollY + 4) + 'px';
        popup.style.left = rect.left + 'px';
        document.body.appendChild(popup);
    }

    function renderPicker() {
        const { year: selYear, month: selMonth } = parseValue();
        popup.innerHTML = `
            <div class="date-picker-header">
                <button class="date-picker-nav" data-action="prev">&#8249;</button>
                <span class="date-picker-year">${currentYear}</span>
                <button class="date-picker-nav" data-action="next">&#8250;</button>
            </div>
            <div class="date-picker-months">
                ${MONTHS.map((m, i) => {
                    const mo = i + 1;
                    const sel = selYear === currentYear && selMonth === mo ? ' selected' : '';
                    return `<button class="date-picker-month${sel}" data-month="${mo}">${m}</button>`;
                }).join('')}
            </div>
        `;
        popup.querySelectorAll('[data-action]').forEach(btn => {
            btn.addEventListener('click', e => {
                e.stopPropagation();
                if (btn.dataset.action === 'prev') currentYear--;
                else currentYear++;
                renderPicker();
            });
        });
        popup.querySelectorAll('[data-month]').forEach(btn => {
            btn.addEventListener('click', e => {
                e.stopPropagation();
                const month = parseInt(btn.dataset.month);
                inputEl.value = `${currentYear}.${String(month).padStart(2, '0')}`;
                closePicker();
                inputEl.dispatchEvent(new Event('change'));
            });
        });
    }

    function closePicker() {
        if (popup) { popup.remove(); popup = null; }
    }

    inputEl.addEventListener('click', e => { e.stopPropagation(); openPicker(); });
    document.addEventListener('click', e => {
        if (popup && !popup.contains(e.target)) closePicker();
    });
}

// Full date picker (YYYY-MM-DD)
function createDatePicker(inputEl) {
    inputEl.setAttribute('placeholder', 'YYYY-MM-DD');
    inputEl.addEventListener('blur', () => {
        const v = inputEl.value;
        if (!v) return;
        const m = v.match(/^(\d{4})-(\d{1,2})-(\d{1,2})$/);
        if (!m) inputEl.setCustomValidity('Format: YYYY-MM-DD');
        else inputEl.setCustomValidity('');
    });
}

// 그리드 컬럼 표시/숨김 체크박스 드롭다운 — 관리자 목록 화면 공용 (마크업은 .check-dropdown, 스타일은 admin.css)
// 헤더 이름이 있는 컬럼만 대상 — 여백 채우기용 빈 컬럼이나 고정한 작업 버튼 열은 늘 보여야 한다
function createColumnDropdown(root, gridApi) {
    const toggle = root.querySelector('.check-dropdown-toggle');
    const menu = root.querySelector('.check-dropdown-menu');

    menu.innerHTML = gridApi.getColumns()
        .filter(c => c.getColDef().headerName)
        .map(c => `<label class="check-dropdown-item">
            <input type="checkbox" value="${c.getColId()}" checked>${escHtml(c.getColDef().headerName)}
        </label>`)
        .join('');
    const boxes = [...menu.querySelectorAll('input')];

    function applyColumns() {
        gridApi.setColumnsVisible(boxes.filter(b => b.checked).map(b => b.value), true);
        gridApi.setColumnsVisible(boxes.filter(b => !b.checked).map(b => b.value), false);
    }

    function setOpen(open) {
        menu.hidden = !open;
        toggle.setAttribute('aria-expanded', String(open));
    }

    toggle.addEventListener('click', () => setOpen(menu.hidden));
    menu.addEventListener('change', applyColumns);
    // 바깥을 클릭하거나 ESC 를 누르면 닫는다
    document.addEventListener('click', e => { if (!root.contains(e.target)) setOpen(false); });
    document.addEventListener('keydown', e => { if (e.key === 'Escape') setOpen(false); });
}

// 그리드 매뉴얼 컬럼 — 앞의 2개까지만 아이콘으로 보여준다 (나머지는 상세/수정 팝업에서 확인, admin/user 공용)
const MANUAL_LIMIT = 2;

// 출처 링크 아이콘 — 2개까지는 아이콘을 나란히 걸고(번호 아래첨자), 3개부터는 첫 번째 링크 아이콘 하나에 오른쪽 아래 전체 개수를 붙인다
// attrs 는 <a> 에 그대로 붙일 추가 속성 문자열 (GTM 클래스 등)
const SOURCE_ICON_LIMIT = 2;

function sourceLinksHtml(urls, attrs = '') {
    if (!urls || !urls.length) return '';
    const link = (url, inner) => `<a href="${escHtml(safeUrl(url))}" target="_blank" rel="noopener noreferrer"
              ${attrs}
              style="color:var(--accent);font-size:14px"
              onclick="event.stopPropagation()">${inner}</a>`;
    if (urls.length > SOURCE_ICON_LIMIT) {
        return link(urls[0],
            `<span class="source-icon-count"><i class="fa-solid fa-link"></i><span class="source-count">${urls.length}</span></span>`);
    }
    return urls
        .map((url, i) => link(url, `<i class="fa-solid fa-link"></i>${manualIndexHtml(urls.length, i)}`))
        .join('');
}

// 2개를 나란히 보여줄 때만 아래첨자로 번호를 붙인다 — 1개뿐이면 번호로 구분할 대상이 없다
function manualIndexHtml(shown, index) {
    return shown > 1 ? `<sub class="manual-index">${index + 1}</sub>` : '';
}

// 모든 그리드 공통 — 마지막으로 클릭한 행의 배경을 바꿔 어느 행을 보고 있었는지 남긴다 (다른 행을 클릭하면 이전 행은 원래대로)
// common.js 는 ag-grid 다음에 로드되므로 agGrid.createGrid 를 감싸 각 페이지 옵션에 자동으로 합친다
// 페이지가 rowClassRules / onRowClicked 를 따로 지정해도 함께 동작한다
function lastClickedRowHighlight(options) {
    let markedId = null;
    const ownRowClicked = options.onRowClicked;
    return {
        // 스크롤로 행이 다시 그려질 때도 표시가 유지되도록 클래스 규칙으로 건다
        rowClassRules: {
            ...(options.rowClassRules || {}),
            'row-last-clicked': params => params.node.id === markedId,
        },
        onRowClicked: params => {
            if (params.node.id !== markedId) {
                const previous = markedId == null ? null : params.api.getRowNode(markedId);
                markedId = params.node.id;
                // 클래스 규칙은 행을 다시 그릴 때 평가되므로, 표시가 바뀌는 두 행만 다시 그린다
                params.api.redrawRows({ rowNodes: previous ? [previous, params.node] : [params.node] });
            }
            if (ownRowClicked) ownRowClicked(params);
        },
    };
}

// ag-grid 의 export 는 읽기 전용(getter)이라 직접 덮어쓸 수 없어, 복사한 객체로 교체한다
// 테마도 여기서 공통으로 지정한다 — 운영(AG Grid 31) 때와 같은 모양을 유지하려고 JS 테마(Theming API) 대신 레거시 CSS 테마를 쓴다
// 37 번들도 31 처럼 레거시 CSS 를 <head> 끝에 넣으므로, 그리드 div 의 ag-theme-alpine-dark 클래스로 31 때와 같은 색·여백이 나온다
// (37 에서 'legacy' 는 폐기 예정이라 콘솔에 경고만 남긴다)
if (window.agGrid?.createGrid) {
    const originalCreateGrid = window.agGrid.createGrid;
    const defaultTheme = 'legacy';
    window.agGrid = {
        ...window.agGrid,
        createGrid: (el, options = {}, ...rest) =>
            originalCreateGrid(el, { theme: defaultTheme, ...options, ...lastClickedRowHighlight(options) }, ...rest),
    };
}

// 라이트박스(이미지 확대 팝업)의 이미지 위 상단에 원본 이미지 정보를 오버레이로 표시 — 각 페이지의 openLightbox 구현은 그대로 두고
// #lightbox-img 의 로드/src 변경을 감지해 동작하므로, 라이트박스가 있는 모든 페이지에 자동 적용된다
// 브라우저 크기 때문에 축소되어 보여도 naturalWidth/Height 로 원본 크기를 보여주는 것이 핵심
(function () {
    function init() {
        const img = document.getElementById('lightbox-img');
        const overlay = document.getElementById('lightbox-overlay');
        if (!img || !overlay) return;

        const info = document.createElement('div');
        info.className = 'lightbox-info';
        info.hidden = true;
        overlay.appendChild(info);

        // 같은 출처 이미지만 용량을 알 수 있다 (외부 이미지는 Timing-Allow-Origin 이 없으면 0)
        function fileSize(src) {
            const entry = performance.getEntriesByName(src).pop();
            const bytes = entry?.encodedBodySize || entry?.transferSize || 0;
            if (!bytes) return '';
            return bytes >= 1024 * 1024 ? `${(bytes / 1024 / 1024).toFixed(1)} MB` : `${Math.round(bytes / 1024)} KB`;
        }

        function render() {
            if (!img.naturalWidth || !img.getAttribute('src')) {
                info.hidden = true;
                return;
            }
            const scale = img.clientWidth ? Math.round(img.clientWidth / img.naturalWidth * 100) : 100;
            const size = fileSize(img.currentSrc || img.src);
            info.innerHTML =
                `<strong>${t('lightbox.original', img.naturalWidth, img.naturalHeight)}</strong>` +
                (scale < 100 ? `<span>${t('lightbox.scale', scale)}</span>` : '') +
                (size ? `<span>${size}</span>` : '');
            info.hidden = false;
            // 오버레이(fixed, 화면 전체) 기준 좌표 = 화면 좌표이므로 이미지 표시 영역의 상단 가운데에 맞춘다
            const rect = img.getBoundingClientRect();
            info.style.top = `${rect.top + 8}px`;
            info.style.left = `${rect.left + rect.width / 2}px`;
            info.style.maxWidth = `${Math.max(rect.width - 16, 0)}px`;
        }

        // 페이지마다 load 시점에 이미지 표시(display)를 바꾸므로 다음 프레임에 표시 크기를 잰다
        img.addEventListener('load', () => requestAnimationFrame(render));
        img.addEventListener('error', () => { info.hidden = true; });
        // 닫기/다른 이미지로 교체 시 이전 정보가 남지 않도록 src 가 바뀌면 일단 숨긴다
        new MutationObserver(() => { info.hidden = true; }).observe(img, { attributes: true, attributeFilter: ['src'] });
        window.addEventListener('resize', debounce(() => { if (!info.hidden) render(); }, 100));
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }
})();
