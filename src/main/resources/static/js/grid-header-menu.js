// 관리자 그리드 공통 — 컬럼 헤더 오른쪽 ⋮ 버튼 메뉴 (AG Grid 엔터프라이즈의 헤더 컬럼 메뉴를 Community 로 흉내낸다)
// 정렬(오름/내림/해제) · 고정(왼쪽/오른쪽/해제) · 컬럼 이동(왼쪽/오른쪽) · 보일 컬럼 선택
// 모양은 엔터프라이즈 메뉴와 같은 마크업(.ag-menu / .ag-menu-option / .ag-icon)을 그리드 테마 클래스 안에 그려
// 번들에 들어 있는 테마 CSS 를 그대로 쓴다 (위치·크기 보정만 admin.css)
// common.js 다음에 로드되어 agGrid.createGrid 를 한 번 더 감싸므로, 각 페이지 코드는 손대지 않아도 된다
(function () {
    if (!window.agGrid?.createGrid) return;

    // 열린 팝업들 — [0] 메인 메뉴, [1] 하위 메뉴(고정 · 보일 컬럼)
    let popups = [];
    let openColId = null;

    function closeMenu() {
        popups.forEach(p => p.remove());
        popups = [];
        openColId = null;
    }

    function closeSubmenu() {
        popups.slice(1).forEach(p => p.remove());
        popups = popups.slice(0, 1);
        popups[0]?.querySelectorAll('.ag-menu-option-active').forEach(o => o.classList.remove('ag-menu-option-active'));
    }

    function iconHtml(name) {
        return name ? `<span class="ag-icon ag-icon-${name}" role="presentation"></span>` : '';
    }

    function checkboxHtml(checked) {
        return `<div class="ag-checkbox ag-input-field" role="presentation">
            <div class="ag-wrapper ag-input-wrapper ag-checkbox-input-wrapper${checked ? ' ag-checked' : ''}" role="presentation">
                <input class="ag-input-field-input ag-checkbox-input" type="checkbox" tabindex="-1" ${checked ? 'checked' : ''}>
            </div>
        </div>`;
    }

    // 메뉴 항목 — 엔터프라이즈 메뉴와 같은 4칸(아이콘 · 이름 · 단축키 · 하위 메뉴 화살표) 구조
    // spec: { icon, iconHtml, label, action, disabled, submenu, keepOpen }
    function option(spec) {
        const el = document.createElement('div');
        el.className = 'ag-menu-option' + (spec.disabled ? ' ag-menu-option-disabled' : '');
        el.setAttribute('role', 'treeitem');
        el.setAttribute('aria-disabled', String(!!spec.disabled));
        el.innerHTML = `<span class="ag-menu-option-part ag-menu-option-icon" role="presentation">${spec.iconHtml ?? iconHtml(spec.icon)}</span>
            <span class="ag-menu-option-part ag-menu-option-text">${escHtml(spec.label)}</span>
            <span class="ag-menu-option-part ag-menu-option-shortcut"></span>
            <span class="ag-menu-option-part ag-menu-option-popup-pointer">${spec.submenu ? iconHtml('small-right') : ''}</span>`;
        if (spec.disabled) return el;

        el.addEventListener('mouseenter', () => {
            // 하위 메뉴에서 되돌아온 경우 — 이미 열린 하위 메뉴를 다시 만들지 않는다
            if (spec.submenu && popups.length > 1 && el.classList.contains('ag-menu-option-active')) return;
            el.parentElement.querySelectorAll('.ag-menu-option-active').forEach(o => o.classList.remove('ag-menu-option-active'));
            el.classList.add('ag-menu-option-active');
            // 메인 메뉴 항목에 올라가면 하위 메뉴를 바꾸거나 닫는다
            if (popups[0]?.contains(el)) {
                closeSubmenu();
                el.classList.add('ag-menu-option-active');
                if (spec.submenu) openSubmenu(el, spec.submenu());
            }
        });
        el.addEventListener('mouseleave', () => {
            // 하위 메뉴를 연 항목은 하위 메뉴로 옮겨 가는 동안에도 강조를 유지한다
            if (!spec.submenu) el.classList.remove('ag-menu-option-active');
        });
        el.addEventListener('click', () => {
            if (spec.submenu) return;
            spec.action(el);
            if (!spec.keepOpen) closeMenu();
        });
        return el;
    }

    function separator() {
        const el = document.createElement('div');
        el.className = 'ag-menu-separator';
        el.setAttribute('aria-hidden', 'true');
        el.innerHTML = '<div class="ag-menu-separator-part"></div>'.repeat(4);
        return el;
    }

    // 그리드와 같은 테마 클래스 안에 .ag-menu 를 그려야 테마 CSS(색·여백·아이콘 글꼴)가 적용된다
    function createPopup(themeClasses, items) {
        const popup = document.createElement('div');
        popup.className = ['grid-header-menu-popup', ...themeClasses].join(' ');
        const menu = document.createElement('div');
        menu.className = 'ag-menu ag-ltr ag-popup-child';
        menu.setAttribute('role', 'presentation');
        const list = document.createElement('div');
        list.className = 'ag-menu-list';
        list.setAttribute('role', 'tree');
        list.append(...items);
        menu.appendChild(list);
        popup.appendChild(menu);
        document.body.appendChild(popup);
        return popup;
    }

    function place(popup, left, top) {
        const rect = popup.getBoundingClientRect();
        popup.style.left = Math.max(4, Math.min(left, window.innerWidth - rect.width - 4)) + 'px';
        popup.style.top = Math.max(4, Math.min(top, window.innerHeight - rect.height - 4)) + 'px';
    }

    // 하위 메뉴는 메인 메뉴 오른쪽에 붙이고, 자리가 없으면 왼쪽에 붙인다
    function openSubmenu(ownerOption, items) {
        const sub = createPopup([...popups[0].classList].filter(c => c !== 'grid-header-menu-popup'), items);
        popups.push(sub);
        const main = popups[0].getBoundingClientRect();
        const owner = ownerOption.getBoundingClientRect();
        const width = sub.getBoundingClientRect().width;
        const left = main.right + width <= window.innerWidth - 4 ? main.right : main.left - width;
        place(sub, left, owner.top - 4);
    }

    // 같은 고정 구역(왼쪽/가운데/오른쪽) 안에서 보이는 컬럼끼리만 자리를 바꾼다
    function neighbor(gridApi, column, step) {
        const displayed = gridApi.getAllDisplayedColumns().filter(c => c.getPinned() === column.getPinned());
        const target = displayed[displayed.indexOf(column) + step];
        if (!target || target.getColDef().lockPosition || target.getColDef().suppressMovable) return null;
        return target;
    }

    function moveColumn(gridApi, column, step) {
        const target = neighbor(gridApi, column, step);
        if (!target) return;
        gridApi.moveColumns([column], gridApi.getAllGridColumns().indexOf(target));
    }

    // 고정 하위 메뉴 — 엔터프라이즈의 Pin Column 처럼 지금 상태에 체크 표시
    function pinItems(gridApi, column) {
        const pinned = column.getPinned();
        const setPinned = value => gridApi.setColumnsPinned([column], value);
        return [
            option({ icon: pinned === 'left' ? 'tick' : null, label: '왼쪽 고정', action: () => setPinned('left') }),
            option({ icon: pinned === 'right' ? 'tick' : null, label: '오른쪽 고정', action: () => setPinned('right') }),
            option({ icon: !pinned ? 'tick' : null, label: '고정 안 함', action: () => setPinned(null) }),
        ];
    }

    // 보일 컬럼 하위 메뉴 — 헤더 이름이 있는 컬럼만 대상 (여백 채우기·체크박스 열 제외), 체크해도 메뉴는 닫지 않는다
    function columnItems(gridApi) {
        const columns = gridApi.getAllGridColumns().filter(c => c.getColDef().headerName);
        return columns.map(c => option({
            iconHtml: checkboxHtml(c.isVisible()),
            label: c.getColDef().headerName,
            keepOpen: true,
            action: el => {
                const visible = !c.isVisible();
                // 전부 숨기면 헤더가 사라져 메뉴를 다시 열 수 없으므로 하나는 남긴다
                if (!visible && columns.filter(col => col.isVisible()).length <= 1) return;
                gridApi.setColumnsVisible([c], visible);
                el.querySelector('.ag-checkbox-input-wrapper').classList.toggle('ag-checked', visible);
                el.querySelector('input').checked = visible;
            },
        }));
    }

    function openMenu(gridApi, column, anchor, themeClasses) {
        closeMenu();
        const colDef = column.getColDef();
        const sort = column.getSort();
        const canPin = !colDef.lockPinned;
        const canMove = !colDef.lockPosition && !colDef.suppressMovable;
        const setSort = value => gridApi.applyColumnState({
            state: [{ colId: column.getColId(), sort: value }],
            defaultState: { sort: null },
        });

        const items = [];
        if (column.isSortable()) {
            items.push(
                option({ icon: 'asc', label: '오름차순 정렬', action: () => setSort('asc'), disabled: sort === 'asc' }),
                option({ icon: 'desc', label: '내림차순 정렬', action: () => setSort('desc'), disabled: sort === 'desc' }),
                option({ icon: 'none', label: '정렬 해제', action: () => setSort(null), disabled: !sort }),
                separator(),
            );
        }
        items.push(
            option({ icon: 'pin', label: '컬럼 고정', submenu: () => pinItems(gridApi, column), disabled: !canPin }),
            separator(),
            option({ icon: 'left', label: '왼쪽으로 이동', action: () => moveColumn(gridApi, column, -1),
                disabled: !canMove || !neighbor(gridApi, column, -1) }),
            option({ icon: 'right', label: '오른쪽으로 이동', action: () => moveColumn(gridApi, column, 1),
                disabled: !canMove || !neighbor(gridApi, column, 1) }),
            separator(),
            option({ icon: 'columns', label: '보일 컬럼', submenu: () => columnItems(gridApi) }),
        );

        popups = [createPopup(themeClasses, items)];
        openColId = column.getColId();
        // ⋮ 버튼 바로 아래, 버튼 오른쪽 끝에 맞춰 펼친다
        const btn = anchor.getBoundingClientRect();
        place(popups[0], btn.right - popups[0].getBoundingClientRect().width, btn.bottom + 2);
    }

    const insideMenu = target => popups.some(p => p.contains(target));
    document.addEventListener('mousedown', e => { if (popups.length && !insideMenu(e.target)) closeMenu(); });
    document.addEventListener('keydown', e => { if (e.key === 'Escape') closeMenu(); });
    window.addEventListener('resize', closeMenu);
    // 그리드·페이지가 스크롤되면 헤더 위치가 바뀌므로 닫는다 (메뉴 안 목록 스크롤은 제외)
    document.addEventListener('scroll', e => { if (popups.length && !insideMenu(e.target)) closeMenu(); }, true);

    // 헤더 셀마다 ⋮ 버튼을 붙인다 — 헤더 이름이 없는 컬럼(여백 채우기·체크박스 열)은 제외
    // 엔터프라이즈 헤더 메뉴 버튼과 같은 클래스·아이콘(menu-alt)을 써서 모양을 맞춘다
    // 라벨 뒤(comp-wrapper 끝)에 두어 오른쪽 정렬 헤더에서도 늘 오른쪽 끝에 온다
    function addMenuButtons(el, gridApi, themeClasses) {
        el.querySelectorAll('.ag-header-cell[col-id] .ag-header-cell-comp-wrapper').forEach(wrapper => {
            if (wrapper.querySelector(':scope > .grid-header-menu-btn')) return;
            const column = gridApi.getColumn(wrapper.closest('.ag-header-cell').getAttribute('col-id'));
            if (!column?.getColDef().headerName) return;

            const btn = document.createElement('span');
            btn.className = 'grid-header-menu-btn ag-header-icon ag-header-cell-menu-button ag-header-menu-always-show';
            btn.setAttribute('role', 'button');
            btn.setAttribute('aria-label', '컬럼 메뉴');
            btn.innerHTML = iconHtml('menu-alt');
            // 헤더의 정렬 클릭·컬럼 드래그가 같이 일어나지 않게 막는다 (문서의 바깥 클릭 닫기도 여기선 건너뛴다)
            ['mousedown', 'touchstart', 'pointerdown'].forEach(type => btn.addEventListener(type, e => e.stopPropagation()));
            btn.addEventListener('click', e => {
                e.stopPropagation();
                if (openColId === column.getColId()) closeMenu();
                else openMenu(gridApi, column, btn, themeClasses);
            });
            wrapper.appendChild(btn);
        });
    }

    const originalCreateGrid = window.agGrid.createGrid;
    window.agGrid = {
        ...window.agGrid,
        createGrid: (el, options = {}, ...rest) => {
            const gridApi = originalCreateGrid(el, options, ...rest);
            const themeClasses = [...el.classList].filter(c => c.startsWith('ag-theme-'));
            if (!themeClasses.length) themeClasses.push('ag-theme-alpine-dark');
            // 컬럼 이동·표시 변경·가로 스크롤로 헤더 셀이 다시 그려지면 버튼을 다시 붙인다
            const header = el.querySelector('.ag-header') || el;
            new MutationObserver(() => addMenuButtons(el, gridApi, themeClasses)).observe(header, { childList: true, subtree: true });
            addMenuButtons(el, gridApi, themeClasses);
            return gridApi;
        },
    };
})();
