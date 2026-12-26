/* 메뉴얼 검색·선택 팝업 (fragments/manual-picker.html) — common.js 다음에 로드한다
 * ManualPicker.open(selected, onApply)
 *   selected : 현재 선택된 메뉴얼 목록 [{ id, grade, modelNumber, productName, published }]
 *   onApply  : '선택 완료' 시 선택 순서대로 정리된 목록을 받는 콜백
 */
const ManualPicker = (function () {
    let selected = [];
    let onApply = null;
    let results = [];

    const el = id => document.getElementById(id);

    function manualLabel(m) {
        return [m.modelNumber, m.productName].filter(Boolean).join(' ');
    }

    function badgeHtml(m) {
        const unpublished = m.published ? '' : '<span class="manual-unpublished">미게시</span>';
        return `<span class="manual-grade">${escHtml(gradeLabel(m.grade))}</span>${unpublished}`;
    }

    function isSelected(id) {
        return selected.some(m => m.id === id);
    }

    function renderResults() {
        const box = el('manual-picker-results');
        if (!results.length) {
            box.innerHTML = '<div class="manual-picker-empty">검색 결과가 없습니다.</div>';
            return;
        }
        box.innerHTML = results.map(m => `
            <button type="button" class="manual-picker-row${isSelected(m.id) ? ' selected' : ''}" data-id="${escHtml(m.id)}"
                    role="option" aria-selected="${isSelected(m.id)}">
                <i class="fa-${isSelected(m.id) ? 'solid fa-square-check' : 'regular fa-square'}"></i>
                ${badgeHtml(m)}
                <span class="manual-picker-name">${escHtml(manualLabel(m))}</span>
                <span class="manual-picker-pages">${m.pageCount}p</span>
            </button>`).join('');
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
                ${badgeHtml(m)} ${escHtml(manualLabel(m))}
                <button type="button" class="manual-picker-chip-remove" data-id="${escHtml(m.id)}" aria-label="선택 해제">×</button>
            </span>`).join('');
    }

    function toggle(id) {
        if (isSelected(id)) {
            selected = selected.filter(m => m.id !== id);
        } else {
            const m = results.find(r => r.id === id);
            if (m) selected.push({ id: m.id, grade: m.grade, modelNumber: m.modelNumber, productName: m.productName, published: m.published });
        }
        renderResults();
        renderSelected();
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
        el('manual-picker-results').innerHTML = '<div class="manual-picker-empty"><i class="fa-solid fa-spinner fa-spin"></i></div>';
        try {
            results = await Api.get('/api/admin/manuals' + (qs ? '?' + qs : ''));
        } catch (e) {
            results = [];
            Toast.error(e.message);
        }
        renderResults();
    }

    function open(current, applyFn) {
        selected = (current || []).map(m => ({ ...m }));
        onApply = applyFn;
        el('manual-picker-search').reset();
        renderSelected();
        el('modal-manual-picker').classList.add('active');
        PopupNav.open(close);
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
        el('manual-picker-results').addEventListener('click', e => {
            const row = e.target.closest('.manual-picker-row');
            if (row) toggle(row.dataset.id);
        });
        el('manual-picker-selected').addEventListener('click', e => {
            const btn = e.target.closest('.manual-picker-chip-remove');
            if (!btn) return;
            selected = selected.filter(m => m.id !== btn.dataset.id);
            renderResults();
            renderSelected();
        });
        el('manual-picker-close').addEventListener('click', close);
        el('manual-picker-cancel').addEventListener('click', close);
        el('manual-picker-apply').addEventListener('click', apply);
    });

    return { open };
})();
