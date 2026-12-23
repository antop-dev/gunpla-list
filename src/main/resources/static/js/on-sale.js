/* 판매제품 모아보기 — 서버가 배치로 스크래핑해 DB에 적재해둔 판매 제품 목록(출처/등급/제품명/상태/판매가격/링크)을 조회만 함
 * (요청마다 대상 사이트를 직접 스크래핑하지 않음 — OnSaleSyncService 참고)
 * 페이지 진입 시 자동으로 목록을 조회하며, 등급/상태 검색은 콤보 변경 시 즉시,
 * 제품명 검색은 300ms 디바운스 후 이미 가져온 결과 내에서 필터링됨(재조회 없음, isExternalFilterPresent/doesExternalFilterPass 패턴)
 * "새로고침" 버튼을 누르면 DB에서 목록을 다시 가져옴(재스크래핑은 아님)
 * 로그인한 사용자(window.LOGGED_IN)에게는 제품별 알림 기능을 보여준다 — 맨 앞 체크박스 열로 여러 제품을 골라
 * 툴바 왼쪽 '알림 받기/알림 해제' 로 일괄 변경하거나, 알림 열의 종 아이콘으로 한 제품씩 토글한다
 * 제품별 알림은 기본 켬(사용자가 끈 제품만 서버에 저장 — offHashes)
 * 알림이 켜진 제품이 새로 판매중이 되면 서버가 이메일로 알린다 — 설정의 알림 수신 동의/등급을 통과한 경우만(OnSaleNotificationService)
 */
(function () {
    const LOGGED_IN = !!window.LOGGED_IN;
    let gridApi = null;
    let rowSeq = 0;
    // 사용자가 알림을 끈 제품 해시 — 여기에 없으면 알림 켬
    let offHashes = new Set();

    const STATUS_COLORS = {
        '판매중': '#6fcf97',
        '품절': '#6c7a8d',
    };

    // 출처/상태 값은 서버 데이터(한국어) 그대로 두고, 화면에는 아래 문구 키로 바꿔 보여준다 (모르는 값은 그대로)
    const SOURCE_LABEL_KEYS = {
        '반다이남코코리아몰': 'source.bnkrmall',
        '네이버+ 스토어': 'source.naver',
        'PREMIUM BANDAI': 'source.pbandai',
    };
    const STATUS_LABEL_KEYS = {
        '판매중': 'onSale.status.onSale',
        '품절': 'onSale.status.soldOut',
    };

    function labelOf(keys, value) {
        return keys[value] ? t(keys[value]) : value;
    }

    // 출처 표시 순서(반다이남코코리아몰 → 네이버+ 스토어 → PREMIUM BANDAI) — 목록 정렬에 사용
    const SOURCE_ORDER = ['반다이남코코리아몰', '네이버+ 스토어', 'PREMIUM BANDAI'];

    // 목록 기본 정렬: 출처(SOURCE_ORDER) → 판매중 우선 → 최근 갱신순(newSince 내림차순) → 등급 → 제품명
    // newSince 는 최초 등록/품절→판매중 전환 시각(NEW 라벨 기준과 동일)이라 새로 뜬 제품이 각 출처 위쪽에 모임
    function sortRows(rows) {
        const statusRank = row => (row.status === '판매중' ? 0 : 1);
        const newSinceTime = row => (row.newSince ? Date.parse(row.newSince) : 0);
        return rows.slice().sort((a, b) => {
            const sa = SOURCE_ORDER.indexOf(a.source);
            const sb = SOURCE_ORDER.indexOf(b.source);
            if (sa !== sb) return sa - sb;
            if (statusRank(a) !== statusRank(b)) return statusRank(a) - statusRank(b);
            if (newSinceTime(a) !== newSinceTime(b)) return newSinceTime(b) - newSinceTime(a);
            if (a.grade !== b.grade) return a.grade.localeCompare(b.grade);
            return a.name.localeCompare(b.name);
        });
    }

    // ---- AG Grid cell renderers ----

    function SourceRenderer() {}
    SourceRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('span');
        this.eGui.textContent = labelOf(SOURCE_LABEL_KEYS, params.data.source || '');
    };
    SourceRenderer.prototype.getGui = function () { return this.eGui; };
    SourceRenderer.prototype.refresh = function () { return false; };

    function GradeRenderer() {}
    GradeRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('span');
        const grade = params.data.grade || '';
        const color = GRADE_COLORS[grade] || '#6c7a8d';
        this.eGui.className = 'chip';
        this.eGui.style.cssText = `background:${hexToRgba(color,0.15)};border-color:${color};color:${color}`;
        this.eGui.textContent = grade;
    };
    GradeRenderer.prototype.getGui = function () { return this.eGui; };
    GradeRenderer.prototype.refresh = function () { return false; };

    function StatusRenderer() {}
    StatusRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('span');
        const status = params.data.status || '';
        const color = STATUS_COLORS[status] || '#6c7a8d';
        this.eGui.style.cssText = `color:${color};font-weight:600`;
        this.eGui.textContent = labelOf(STATUS_LABEL_KEYS, status);
    };
    StatusRenderer.prototype.getGui = function () { return this.eGui; };
    StatusRenderer.prototype.refresh = function () { return false; };

    const RESERVATION_COLOR = '#D4AF37';

    function NameRenderer() {}
    NameRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('span');
        this.eGui.appendChild(document.createTextNode(params.value || ''));
        if (params.data.isNew) {
            const badge = document.createElement('span');
            badge.className = 'chip';
            badge.style.cssText = `background:${hexToRgba('#eb5757',0.15)};border-color:#eb5757;color:#eb5757;margin-left:6px`;
            badge.textContent = 'NEW';
            this.eGui.appendChild(badge);
        }
        if (params.data.isReservation) {
            const badge = document.createElement('span');
            badge.className = 'chip';
            badge.style.cssText = `background:${hexToRgba(RESERVATION_COLOR,0.15)};border-color:${RESERVATION_COLOR};color:${RESERVATION_COLOR};margin-left:6px`;
            badge.textContent = params.data.status === '품절' ? t('onSale.reservation.closed') : t('onSale.reservation');
            this.eGui.appendChild(badge);
        }
    };
    NameRenderer.prototype.getGui = function () { return this.eGui; };
    NameRenderer.prototype.refresh = function () { return false; };

    function LinkRenderer() {}
    LinkRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('div');
        const url = params.data.url;
        this.eGui.innerHTML = url
            ? `<a href="${escHtml(safeUrl(url))}" target="_blank" rel="noopener noreferrer"
                  class="gtm-on-sale-grid-link" data-gtm-source="${escHtml(params.data.source || '')}" data-gtm-product-name="${escHtml(params.data.name || '')}"
                  style="color:var(--accent);font-size:13px">${t('onSale.link.open')} <i class="fa-solid fa-arrow-up-right-from-square" style="font-size:11px"></i></a>`
            : '';
    };
    LinkRenderer.prototype.getGui = function () { return this.eGui; };
    LinkRenderer.prototype.refresh = function () { return false; };

    function ImageRenderer() {}
    ImageRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('div');
        this.eGui.className = 'cell-boxart';
        const url = params.data.imageUrl;
        if (url) {
            const img = document.createElement('img');
            img.src = url;
            img.alt = 'thumb';
            img.className = 'gtm-on-sale-grid-boxart';
            img.dataset.gtmProductName = params.data.name || '';
            img.style.cursor = 'zoom-in';
            img.addEventListener('error', () => {
                this.eGui.innerHTML = '<div class="cell-boxart-placeholder">NO IMAGE</div>';
            }, { once: true });
            img.addEventListener('click', () => openLightbox(url));
            this.eGui.appendChild(img);
        } else {
            this.eGui.innerHTML = '<div class="cell-boxart-placeholder">NO IMAGE</div>';
        }
    };
    ImageRenderer.prototype.getGui = function () { return this.eGui; };
    ImageRenderer.prototype.refresh = function () { return false; };

    function AlertRenderer() {}
    AlertRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('button');
        this.eGui.type = 'button';
        this.eGui.addEventListener('click', () => updateAlerts([params.data.hash], !params.data.alert));
        this.refresh(params);
    };
    AlertRenderer.prototype.getGui = function () { return this.eGui; };
    AlertRenderer.prototype.refresh = function (params) {
        const on = !!params.data.alert;
        this.eGui.className = 'cell-alert-toggle gtm-on-sale-grid-alert' + (on ? ' on' : '');
        this.eGui.dataset.gtmProductName = params.data.name || '';
        this.eGui.dataset.gtmAlert = String(on);
        this.eGui.title = on ? t('onSale.alertOff') : t('onSale.alertOn');
        this.eGui.setAttribute('aria-label', this.eGui.title);
        this.eGui.innerHTML = `<i class="${on ? 'fa-solid' : 'fa-regular'} fa-bell"></i>`;
        return true;
    };

    // ---- Grid init ----

    function initGrid() {
        const gridEl = document.getElementById('on-sale-grid');
        const centerStyle = { display: 'flex', alignItems: 'center', justifyContent: 'center' };
        const leftStyle   = { display: 'flex', alignItems: 'center', overflow: 'hidden' };
        const rightStyle  = { display: 'flex', alignItems: 'center', justifyContent: 'flex-end' };

        // 번호 이외의 기준으로 정렬할 때, 동점(같은 값)인 행끼리는 항상 번호 내림차순으로 정렬되도록 하는 보조 비교자.
        // AG Grid는 컬럼이 내림차순일 때 comparator의 반환값 부호를 자동으로 뒤집으므로,
        // isDescending일 때 부호를 미리 반대로 만들어둬야 최종 결과가 항상 "번호 내림차순"으로 유지됨
        function withNoTiebreak(primaryCompare) {
            return (valueA, valueB, nodeA, nodeB, isDescending) => {
                const primary = primaryCompare(valueA, valueB, nodeA, nodeB);
                if (primary !== 0) return primary;
                const noA = nodeA?.data?.no ?? 0;
                const noB = nodeB?.data?.no ?? 0;
                return isDescending ? (noA - noB) : (noB - noA);
            };
        }
        const compareText = (a, b) => String(a ?? '').localeCompare(String(b ?? ''));
        // 등급은 알파벳순이 아니라 GRADE_COLORS(common.js)에 정의된 순서(HG < RE < RG < MG < MGSD < MGEX < PG)를 따름
        const GRADE_ORDER = Object.keys(GRADE_COLORS);
        const compareGrade = (a, b) => GRADE_ORDER.indexOf(a) - GRADE_ORDER.indexOf(b);

        // 로그인 사용자만: 맨 앞 체크박스 열(헤더 체크박스는 현재 필터에 보이는 행만 전체 선택) + 알림 열
        const alertColDefs = LOGGED_IN ? [
            {
                colId: 'select', headerName: '', width: 50, resizable: false, sortable: false, filter: false,
                checkboxSelection: true, headerCheckboxSelection: true, headerCheckboxSelectionFilteredOnly: true,
                headerClass: 'col-checkbox', cellClass: 'col-checkbox',
            },
        ] : [];
        const alertColumn = LOGGED_IN ? [
            {
                field: 'alert', headerName: t('onSale.col.alert'), width: 70, resizable: false, sortable: true, filter: false,
                headerClass: 'header-center',
                cellRenderer: AlertRenderer, cellStyle: centerStyle,
                comparator: withNoTiebreak((a, b) => Number(!!a) - Number(!!b)),
            },
        ] : [];

        const colDefs = [
            ...alertColDefs,
            {
                field: 'no', headerName: t('onSale.col.no'), width: 90, filter: false, sortable: true, sort: 'desc', resizable: false,
                headerClass: 'header-right',
                cellStyle: rightStyle,
                // 표시값은 화면에 보이는(필터링된) 행 기준으로 매번 다시 계산 — 빈틈없이 항상 N~1
                valueGetter: params => params.api.getDisplayedRowCount() - (params.node.rowIndex ?? 0),
                // 정렬은 표시값이 아니라 고정된 no 필드로 판단(표시값은 rowIndex 의존이라 정렬 기준으로 쓰면 자기참조가 됨)
                comparator: (valueA, valueB, nodeA, nodeB) => (nodeA?.data?.no ?? 0) - (nodeB?.data?.no ?? 0),
            },
            {
                field: 'imageUrl', headerName: t('onSale.col.image'), width: 100, filter: false,
                resizable: false, sortable: false,
                headerClass: 'header-center',
                cellRenderer: ImageRenderer, cellStyle: centerStyle,
            },
            {
                field: 'grade', headerName: t('field.grade'), width: 90, filter: false, sortable: true,
                headerClass: 'header-center',
                cellRenderer: GradeRenderer, cellStyle: centerStyle,
                comparator: withNoTiebreak(compareGrade),
            },
            {
                field: 'name', headerName: t('field.name'), flex: 1, minWidth: 260, filter: false, sortable: true,
                cellRenderer: NameRenderer, cellStyle: leftStyle,
                comparator: withNoTiebreak(compareText),
            },
            {
                field: 'status', headerName: t('field.status'), width: 100, filter: false, sortable: true,
                headerClass: 'header-center',
                cellRenderer: StatusRenderer, cellStyle: centerStyle,
                comparator: withNoTiebreak(compareText),
            },
            {
                field: 'price', headerName: t('onSale.col.price'), width: 120, filter: false, sortable: true,
                headerClass: 'header-right',
                cellStyle: rightStyle,
                // 달러는 원화 환산(*1500) 기준으로 정렬
                comparator: withNoTiebreak((valueA, valueB, nodeA, nodeB) => {
                    const toKrw = data => (data?.currency === 'USD' ? (data.price ?? 0) * 1500 : (data?.price ?? 0));
                    return toKrw(nodeA?.data) - toKrw(nodeB?.data);
                }),
                valueFormatter: p => {
                    if (p.value == null) return '';
                    const currency = p.data?.currency || 'KRW';
                    return currency === 'USD'
                        ? '$ ' + Number(p.value).toFixed(2)
                        : '₩ ' + Number(p.value).toLocaleString();
                },
            },
            {
                field: 'source', headerName: t('field.source'), width: 150, filter: false, sortable: true,
                cellRenderer: SourceRenderer, cellStyle: leftStyle,
                comparator: withNoTiebreak(compareText),
            },
            {
                field: 'url', headerName: t('onSale.col.link'), width: 120, filter: false,
                headerClass: 'header-center',
                cellRenderer: LinkRenderer, cellStyle: centerStyle,
            },
            ...alertColumn,
            {
                headerName: '', flex: 1, resizable: false, sortable: false, filter: false,
            },
        ];

        gridApi = agGrid.createGrid(gridEl, {
            columnDefs: colDefs,
            rowData: [],
            rowHeight: 42,
            headerHeight: 40,
            defaultColDef: { resizable: true, sortable: false },
            animateRows: false,
            enableCellTextSelection: true,
            getRowId: params => String(params.data._rowId),
            rowSelection: 'multiple',
            // 행 클릭으로는 선택하지 않음 — 링크/이미지 클릭, 텍스트 복사와 겹치지 않도록 체크박스로만 선택
            suppressRowClickSelection: true,
            onSelectionChanged: updateSelectionUi,
            overlayLoadingTemplate: '<span style="color:var(--text-muted)"><i class="fa-solid fa-spinner fa-spin"></i> ' + t('common.loading') + '</span>',
            overlayNoRowsTemplate: '<span style="color:var(--text-muted)">' + t('onSale.empty') + '</span>',
            isExternalFilterPresent: isFilterActive,
            doesExternalFilterPass: filterPass,
            // '번호' 컬럼의 valueGetter는 rowIndex/표시행수에 의존하는데 AG Grid는 이를 자동으로 알지 못해
            // 필터/정렬이 바뀌어도 이미 렌더된 행의 값을 캐시된 채로 남겨둠 → 매번 강제로 다시 계산시킴
            onSortChanged: () => gridApi.refreshCells({ columns: ['no'], force: true }),
            onFilterChanged: () => {
                gridApi.refreshCells({ columns: ['no'], force: true });
                // 필터로 가려진 행이 선택된 채 남아 있으면 보이지 않는 제품까지 일괄 변경되므로 선택을 푼다
                const hidden = gridApi.getSelectedNodes().filter(node => !node.displayed);
                if (hidden.length) gridApi.setNodesSelected({ nodes: hidden, newValue: false });
            },
        });
    }

    // ---- Filter (서버에서 가져온 결과 내에서 출처/등급/제품명/상태로 클라이언트 사이드 필터링) ----
    // 출처/등급은 다중 선택(Tom Select) — 아무것도 고르지 않은 상태가 "전체"이고, 고른 값이 있으면 그 중 하나와 일치해야 통과
    // 상태는 단일 선택 콤보 그대로(빈 값이 "전체")

    // Tom Select 는 원본 select 의 selected 상태를 그대로 동기화해주므로 DOM 을 그대로 값의 출처로 사용
    function selectedValues(id) {
        const el = document.getElementById(id);
        return el ? Array.from(el.selectedOptions, opt => opt.value) : [];
    }

    function isFilterActive() {
        return !!(
            selectedValues('search-source').length ||
            selectedValues('search-grade').length ||
            document.getElementById('search-name')?.value.trim() ||
            document.getElementById('search-status')?.value
        );
    }

    function filterPass(node) {
        const sources = selectedValues('search-source');
        const grades = selectedValues('search-grade');
        const name = document.getElementById('search-name')?.value.trim().toLowerCase();
        const status = document.getElementById('search-status')?.value;
        if (sources.length && !sources.includes(node.data.source)) return false;
        if (grades.length && !grades.includes(node.data.grade)) return false;
        if (status && node.data.status !== status) return false;
        return !(name && !node.data.name.toLowerCase().includes(name));

    }

    // 출처/등급 콤보를 체크박스 드롭다운으로 변환
    // 선택해도 드롭다운을 닫지 않아(closeAfterSelect: false) 여러 항목을 연달아 체크할 수 있고,
    // 선택한 항목도 목록에 남겨(hideSelected: false) 체크 해제가 가능하다
    function initMultiSelects(onChange) {
        ['search-source', 'search-grade'].forEach(id => {
            const el = document.getElementById(id);
            const ts = new TomSelect(el, {
                plugins: ['checkbox_options'],
                // 검색 입력칸을 두지 않음 — 옵션이 3~5개로 고정이라 검색이 필요 없고,
                // 입력칸이 있으면 요약 문구와 줄바꿈이 생겨 콤보가 두 줄로 늘어난다
                controlInput: null,
                closeAfterSelect: false,
                hideSelected: false,
                onChange: values => {
                    renderSummary(ts, el, values);
                    onChange();
                },
            });
            renderSummary(ts, el, ts.getValue());
        });
    }

    // 선택 항목을 태그 칩으로 쌓으면 콤보 폭이 계속 늘어나 툴바가 밀리므로, 칩은 CSS 로 감추고(common.css)
    // 컨트롤에는 요약 문구 하나만 표시 — 선택 없으면 "등급 전체", 1개면 그 값, 2개 이상이면 "HG 외 1개"
    // (기준이 되는 첫 항목은 체크한 순서 기준 — Tom Select 가 선택 순서대로 값을 돌려줌)
    function renderSummary(ts, el, values) {
        const selected = Array.isArray(values) ? values : [values].filter(Boolean);
        const firstText = selected.length ? ts.options[selected[0]].text : '';
        ts.control.dataset.summary =
            selected.length === 0 ? el.dataset.placeholder
                : selected.length === 1 ? firstText
                    : t('filter.summary.more', firstText, selected.length - 1);
        ts.control.dataset.empty = String(selected.length === 0);
    }

    // ---- Search ----

    async function search() {
        setSearching(true);
        gridApi.showLoadingOverlay();
        try {
            const [products, alerts] = await Promise.all([
                Api.get('/api/on-sale-products'),
                // 알림 목록을 못 가져와도(세션 만료 등) 제품 목록은 보여준다
                LOGGED_IN
                    ? Api.get('/api/user/on-sale-alerts').catch(() => ({ offHashes: [] }))
                    : Promise.resolve({ offHashes: [] }),
            ]);
            offHashes = new Set(alerts.offHashes);
            const rows = sortRows(products);
            // 기본 정렬(출처/판매중/최근갱신/등급/제품명순) 기준 역순 번호 — 맨 위 항목이 가장 큰 번호
            rows.forEach((r, i) => {
                r._rowId = ++rowSeq;
                r.no = rows.length - i;
                r.alert = !offHashes.has(r.hash);
            });
            gridApi.setGridOption('rowData', rows);
            Toast.success(t('onSale.loaded', rows.length));
        } catch (e) {
            gridApi.hideOverlay();
            Toast.error(e.message);
        } finally {
            setSearching(false);
        }
    }

    // ---- Lightbox ----

    function openLightbox(url) {
        if (!url) return;
        document.getElementById('lightbox-img').src = url;
        document.getElementById('lightbox-overlay').classList.add('active');
        PopupNav.open(closeLightbox);
    }

    function closeLightbox() {
        document.getElementById('lightbox-img').removeAttribute('src');
        document.getElementById('lightbox-overlay').classList.remove('active');
        PopupNav.close();
    }

    // ---- 제품별 알림 ----

    function selectedHashes() {
        return gridApi.getSelectedNodes().map(node => node.data.hash).filter(Boolean);
    }

    function updateSelectionUi() {
        if (!LOGGED_IN) return;
        const count = selectedHashes().length;
        document.getElementById('btn-alert-on').disabled = count === 0;
        document.getElementById('btn-alert-off').disabled = count === 0;
        document.getElementById('selected-count').textContent = count ? t('onSale.selected', count) : '';
    }

    // 서버가 돌려준 최신 알림 목록으로 행의 알림 표시를 다시 맞춘다
    async function updateAlerts(hashes, enabled) {
        if (!hashes.length) return;
        try {
            const result = await Api.put('/api/user/on-sale-alerts', { hashes, enabled });
            offHashes = new Set(result.offHashes);
            const changed = [];
            gridApi.forEachNode(node => {
                const alert = !offHashes.has(node.data.hash);
                if (node.data.alert !== alert) {
                    node.data.alert = alert;
                    changed.push(node);
                }
            });
            gridApi.refreshCells({ rowNodes: changed, columns: ['alert'], force: true });
            return true;
        } catch (e) {
            Toast.error(e.message);
            return false;
        }
    }

    async function bulkUpdateAlerts(enabled) {
        const hashes = selectedHashes();
        const ok = await updateAlerts(hashes, enabled);
        if (!ok) return;
        gridApi.deselectAll();
        Toast.success(enabled
            ? t('onSale.alertOn.done', hashes.length)
            : t('onSale.alertOff.done', hashes.length));
    }

    function setSearching(loading) {
        const btn = document.getElementById('btn-refresh');
        btn.disabled = loading;
        btn.innerHTML = loading
            ? '<i class="fa-solid fa-spinner fa-spin"></i>'
            : '<i class="fa-solid fa-rotate"></i>';
    }

    // ---- Init ----

    document.addEventListener('DOMContentLoaded', () => {
        initGrid();
        document.getElementById('btn-refresh').addEventListener('click', search);
        if (LOGGED_IN) {
            document.getElementById('btn-alert-on').addEventListener('click', () => bulkUpdateAlerts(true));
            document.getElementById('btn-alert-off').addEventListener('click', () => bulkUpdateAlerts(false));
        }
        const applyFilter = () => gridApi.onFilterChanged();
        document.getElementById('search-name').addEventListener('input', debounce(applyFilter, 300));
        document.getElementById('search-name').addEventListener('keypress', e => { if (e.key === 'Enter') applyFilter(); });
        initMultiSelects(applyFilter);
        document.getElementById('search-status').addEventListener('change', applyFilter);
        document.getElementById('lightbox-overlay').addEventListener('click', closeLightbox);
        search();
    });
})();
