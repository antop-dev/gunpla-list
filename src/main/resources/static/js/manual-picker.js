/* 메뉴얼 검색·선택 팝업 (fragments/manual-picker.html) — AG Grid Community 사용, common.js 다음에 로드한다
 * ManualPicker.open(selected, onApply)
 *   selected : 현재 선택된 메뉴얼 목록 [{ id, grade, modelNumber, productName, published }]
 *   onApply  : '선택 완료' 시 선택 순서대로 정리된 목록을 받는 콜백
 */
const ManualPicker = (function () {
    let selected = [];
    let onApply = null;
    let results = [];
    let gridApi = null;
    let searchSeq = 0; // 늦게 도착한 이전 응답이 최신 결과를 덮지 않도록 하는 요청 번호

    const el = id => document.getElementById(id);

    function manualLabel(m) {
        return [m.modelNumber, m.productName].filter(Boolean).join(' ');
    }

    // 제품 관리 그리드의 등급 라벨과 같은 모양
    function gradeHtml(grade) {
        const color = GRADE_COLORS[grade] || '#6c7a8d';
        return `<span class="chip" style="background:${hexToRgba(color,0.15)};border-color:${color};color:${color}">${escHtml(gradeLabel(grade))}</span>`;
    }

    function unpublishedHtml(m) {
        return m.published ? '' : '<span class="manual-unpublished">미게시</span>';
    }

    function isSelected(id) {
        return selected.some(m => m.id === id);
    }

    // 등급은 알파벳순이 아니라 GRADE_COLORS(common.js)에 정의된 순서를 따르고, 목록에 없는 등급(무등급)은 뒤로 보낸다
    function compareGrade(a, b) {
        const order = Object.keys(GRADE_COLORS);
        const rank = grade => (order.includes(grade) ? order.indexOf(grade) : order.length);
        return rank(a) - rank(b);
    }

    function initGrid() {
        const centerStyle = { display: 'flex', alignItems: 'center', justifyContent: 'center' };
        const leftStyle   = { display: 'flex', alignItems: 'center', overflow: 'hidden' };

        gridApi = agGrid.createGrid(el('manual-picker-grid'), {
            columnDefs: [
                {
                    field: 'grade', headerName: '등급', width: 110, comparator: compareGrade,
                    cellRenderer: p => gradeHtml(p.value), headerClass: 'header-center', cellStyle: centerStyle,
                },
                { field: 'modelNumber', headerName: '형식번호', width: 150, cellStyle: leftStyle },
                {
                    field: 'productName', headerName: '제품명', flex: 1, minWidth: 150, tooltipField: 'productName',
                    cellRenderer: p => `<div class="manual-picker-name">${unpublishedHtml(p.data)}<span>${escHtml(p.value)}</span></div>`,
                    cellStyle: leftStyle,
                },
                { field: 'pageCount', headerName: '페이지수', width: 105, headerClass: 'header-center', cellStyle: centerStyle },
            ],
            rowData: [],
            rowHeight: 36,
            headerHeight: 36,
            defaultColDef: { resizable: true, sortable: true, filter: false },
            animateRows: false,
            getRowId: params => String(params.data.id),
            // 체크박스뿐 아니라 행을 눌러도 선택/해제된다
            rowSelection: {
                mode: 'multiRow',
                checkboxes: true,
                headerCheckbox: false,
                enableClickSelection: true,
                enableSelectionWithoutKeys: true,
            },
            selectionColumnDef: { width: 50, resizable: false, headerClass: 'col-checkbox', cellClass: 'col-checkbox' },
            onSelectionChanged: onGridSelectionChanged,
            overlayLoadingTemplate: GRID_LOADING_OVERLAY,
            overlayNoRowsTemplate: '<span style="color:var(--text-muted)">검색 결과가 없습니다.</span>',
            unSortIcon: true,
            icons: { sortUnSort: '<span style="color:var(--text-muted)">–</span>' },
        });
    }

    // 사용자가 그리드에서 선택을 바꾸면 selected 에 반영한다 — 검색 결과에 없는 기존 선택과 선택 순서는 그대로 둔다
    function onGridSelectionChanged(event) {
        // 코드로 바꾼 선택(syncGridSelection)과 목록 교체로 풀린 선택은 사용자의 조작이 아니다
        if (event.source === 'api' || event.source === 'rowDataChanged') return;
        const checked = gridApi.getSelectedNodes().map(node => node.data);
        const checkedIds = new Set(checked.map(m => m.id));
        const resultIds = new Set(results.map(m => m.id));
        selected = selected.filter(m => checkedIds.has(m.id) || !resultIds.has(m.id));
        checked.filter(m => !isSelected(m.id)).forEach(m => selected.push({
            id: m.id, grade: m.grade, modelNumber: m.modelNumber, productName: m.productName, published: m.published,
        }));
        renderSelected();
    }

    // selected 를 그리드의 체크 상태에 반영한다
    function syncGridSelection() {
        gridApi.forEachNode(node => node.setSelected(isSelected(node.data.id), false, 'api'));
    }

    function renderSelected() {
        el('manual-picker-count').textContent = selected.length;
        const box = el('manual-picker-selected');
        if (!selected.length) {
            box.innerHTML = '<div class="manual-picker-empty">선택한 메뉴얼이 없습니다.</div>';
            return;
        }
        box.innerHTML = selected.map(m => `
            <span class="manual-picker-chip" data-id="${escHtml(m.id)}">
                ${gradeHtml(m.grade)}${unpublishedHtml(m)} ${escHtml(manualLabel(m))}
                <button type="button" class="manual-picker-chip-remove" data-id="${escHtml(m.id)}" aria-label="선택 해제">×</button>
            </span>`).join('');
    }

    async function search() {
        const params = new URLSearchParams();
        const grade = el('manual-picker-grade').value;
        const modelNumber = el('manual-picker-model').value.trim();
        const productName = el('manual-picker-name').value.trim();
        if (grade) params.set('grade', grade);
        if (modelNumber) params.set('modelNumber', modelNumber);
        if (productName) params.set('productName', productName);
        const qs = params.toString();
        const seq = ++searchSeq;
        const stopLoading = startGridLoading(gridApi, el('manual-picker-search-btn'));
        let found = [];
        try {
            found = await Api.get('/api/admin/manuals' + (qs ? '?' + qs : ''));
        } catch (e) {
            if (seq === searchSeq) Toast.error(e.message);
        }
        if (seq !== searchSeq) return;
        results = found;
        gridApi.setGridOption('rowData', results);
        syncGridSelection();
        stopLoading();
    }

    function open(current, applyFn) {
        selected = (current || []).map(m => ({ ...m }));
        onApply = applyFn;
        el('manual-picker-search').reset();
        renderSelected();
        el('modal-manual-picker').classList.add('active');
        PopupNav.open(close);
        // 숨겨진 상태에서는 그리드 크기를 잴 수 없어 처음 열릴 때 만든다
        if (!gridApi) initGrid();
        // 이전에 열었을 때의 목록과 정렬을 비운다
        results = [];
        gridApi.setGridOption('rowData', results);
        gridApi.applyColumnState({ defaultState: { sort: null } });
        el('manual-picker-name').focus();
        search();
    }

    function close() {
        el('modal-manual-picker').classList.remove('active');
        PopupNav.close();
    }

    function apply() {
        const picked = selected.map(m => ({ ...m }));
        close();
        if (onApply) onApply(picked);
    }

    document.addEventListener('DOMContentLoaded', () => {
        if (!el('modal-manual-picker')) return;
        el('manual-picker-search').addEventListener('submit', search);
        el('manual-picker-grade').addEventListener('change', search);
        el('manual-picker-selected').addEventListener('click', e => {
            const btn = e.target.closest('.manual-picker-chip-remove');
            if (!btn) return;
            selected = selected.filter(m => m.id !== btn.dataset.id);
            syncGridSelection();
            renderSelected();
        });
        el('manual-picker-close').addEventListener('click', close);
        el('manual-picker-cancel').addEventListener('click', close);
        el('manual-picker-apply').addEventListener('click', apply);
    });

    return { open };
})();
