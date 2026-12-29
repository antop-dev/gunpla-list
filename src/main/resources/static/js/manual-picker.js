/* 메뉴얼 검색·선택 팝업 (fragments/manual-picker.html) — AG Grid Community 사용, common.js 다음에 로드한다
 * ManualPicker.open(selected, onApply, product)
 *   selected : 현재 선택된 메뉴얼 목록 [{ id, grade, modelNumber, productName, published }]
 *   onApply  : '선택 완료' 시 선택 순서대로 정리된 목록을 받는 콜백
 *   product  : 수정 중인 제품 { grade, modelNumber, names: [한글, 영어, 일본어] }
 *              — grade 는 등급 검색 조건으로 미리 골라 두고(없으면 등급 전체),
 *                형식번호·제품명은 검색 결과의 형식번호·제품명에서 일치하는 부분을 하이라이트한다
 */
const ManualPicker = (function () {
    let selected = [];
    let onApply = null;
    let results = [];
    let gridApi = null;
    let searchSeq = 0; // 늦게 도착한 이전 응답이 최신 결과를 덮지 않도록 하는 요청 번호
    let modelKeyword = ''; // 형식번호 칸 하이라이트 기준 — 수정 중인 제품의 형식번호
    let nameKeyword = '';  // 제품명 칸 하이라이트 기준 — 제품 형식번호 + 제품명(한글/영어/일본어)의 단어들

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

    // 제품 정보에서 하이라이트할 단어를 뽑는다 — highlightText(common.js)가 공백으로 나눠 쓰는 키워드 문자열로 만든다
    // 단어 앞뒤의 괄호·기호는 떼고, 한 글자짜리와 등급 이름(HG, MG …)은 거의 모든 메뉴얼에 걸리므로 뺀다
    function keywordOf(texts) {
        const grades = new Set(Object.keys(GRADE_COLORS).map(g => g.toLowerCase()));
        const words = texts
            .flatMap(text => String(text || '').split(/\s+/))
            .map(w => w.replace(/^[^\p{L}\p{N}]+|[^\p{L}\p{N}]+$/gu, ''))
            .filter(w => w.length >= 2 && !grades.has(w.toLowerCase()));
        return [...new Set(words)].join(' ');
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
                {
                    field: 'modelNumber', headerName: '형식번호', width: 150, cellStyle: leftStyle,
                    cellRenderer: p => highlightText(p.value, modelKeyword),
                },
                {
                    field: 'productName', headerName: '제품명', flex: 1, minWidth: 150, tooltipField: 'productName',
                    cellRenderer: p => `<div class="manual-picker-name">${unpublishedHtml(p.data)}<span>${highlightText(p.value, nameKeyword)}</span></div>`,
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
            // 행을 누르면 선택/해제된다 — 체크박스 열은 두지 않는다 (선택한 행은 강조 색으로 구분)
            rowSelection: {
                mode: 'multiRow',
                checkboxes: false,
                headerCheckbox: false,
                enableClickSelection: true,
                enableSelectionWithoutKeys: true,
            },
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

    function open(current, applyFn, product = {}) {
        selected = (current || []).map(m => ({ ...m }));
        onApply = applyFn;
        modelKeyword = keywordOf([product.modelNumber]);
        nameKeyword = keywordOf([product.modelNumber, ...(product.names || [])]);
        el('manual-picker-search').reset();
        // 목록에 없는 등급이면 '등급 전체'로 둔다
        const gradeSelect = el('manual-picker-grade');
        const hasGrade = [...gradeSelect.options].some(o => o.value === product.grade);
        setSelectValue(gradeSelect, hasGrade ? product.grade : '');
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
