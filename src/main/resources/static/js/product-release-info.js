/* 제품 출시 정보 — gunpla.fyi + 반다이 하비 글로벌 발매 스케줄 + 건담베이스 등급별 리스트와 DB를 비교한 후보 목록을 보여주고,
 * 각 행에서 바로 제품 추가 팝업(product-modal.js)을 프리필로 띄우거나 박스아트를 구글 이미지에서 검색할 수 있게 함
 * 페이지 진입 시 자동으로 목록을 조회하며, 등급/제품명/확인여부 검색은 콤보 변경 시 즉시,
 * 텍스트 입력은 300ms 디바운스 후 이미 가져온 결과 내에서 필터링됨(재조회 없음, isExternalFilterPresent/doesExternalFilterPass 패턴)
 * "새로고침" 버튼을 누르면 서버에서 목록을 다시 가져옴
 */
(function () {
    let gridApi = null;
    let rowSeq = 0;

    // ---- AG Grid cell renderers ----

    // 첫번째 열 — 제품 추가 / 박스아트 찾기 버튼을 가로로 나란히
    function ActionRenderer() {}
    ActionRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('div');
        this.eGui.style.cssText = 'display:flex;align-items:center;justify-content:center;gap:4px;height:100%';

        const addBtn = document.createElement('button');
        addBtn.type = 'button';
        addBtn.className = 'btn btn-sm btn-primary';
        addBtn.title = '추가';
        addBtn.innerHTML = '<i class="fa-solid fa-plus"></i>';
        addBtn.addEventListener('click', () => openAddForRow(params.data));
        this.eGui.appendChild(addBtn);

        const boxArtBtn = document.createElement('button');
        boxArtBtn.type = 'button';
        boxArtBtn.className = 'btn btn-sm btn-secondary';
        boxArtBtn.title = '박스아트 찾기';
        boxArtBtn.innerHTML = '<i class="fa-solid fa-image"></i>';
        boxArtBtn.addEventListener('click', () => openBoxArtSearch(params.data));
        this.eGui.appendChild(boxArtBtn);
    };
    ActionRenderer.prototype.getGui = function () { return this.eGui; };
    ActionRenderer.prototype.refresh = function () { return false; };

    function CheckRenderer() {}
    CheckRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('span');
        this.eGui.title = '클릭해서 확인/미확인 전환';
        this.eGui.addEventListener('click', () => toggleChecked(this.params));
        this.refresh(params);
    };
    CheckRenderer.prototype.getGui = function () { return this.eGui; };
    CheckRenderer.prototype.refresh = function (params) {
        this.params = params;
        const checked = params.data.checked;
        this.eGui.className = checked ? 'cell-checked-yes' : 'cell-checked-no';
        this.eGui.textContent = checked ? '확인' : '미확인';
        return true;
    };

    function ImageRenderer() {}
    ImageRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('div');
        this.eGui.className = 'cell-boxart';
        const url = params.data.imageUrl;
        if (url) {
            const img = document.createElement('img');
            img.src = url;
            img.alt = 'thumb';
            img.style.cursor = 'zoom-in';
            img.addEventListener('error', () => {
                params.data.imageUrl = null;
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

    // 제품명 — 영문 / 일본어 / 한글(번역) 순으로 최대 3줄, 값이 없는 언어는 줄 자체를 생략
    function NameRenderer() {}
    NameRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('div');
        this.eGui.style.cssText = 'width:100%;line-height:1.35;overflow:hidden';
        const d = params.data;
        this.eGui.innerHTML = [
            [d.nameEn, 'color:var(--text-primary);font-size:13px'],
            [d.nameJp, 'color:var(--text-secondary);font-size:12px'],
            [d.nameKo, 'color:var(--text-secondary);font-size:12px'],
        ]
            .filter(([value]) => value)
            .map(([value, style]) =>
                `<div style="${style};white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${escHtml(value)}</div>`)
            .join('');
    };
    NameRenderer.prototype.getGui = function () { return this.eGui; };
    NameRenderer.prototype.refresh = function () { return false; };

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

    // 출처(스크래핑 사이트) 이름 → 홈/스케줄 링크. 반다이 하비 글로벌은 한국어 사이트로 연결
    const SOURCE_LINKS = {
        'gunpla.fyi': 'https://gunpla.fyi/?grade=HG%2HGUC%2CRG%2CPG%2CMG%2CMGSD%2CMGEX',
        '반다이 하비 글로벌': 'https://global.bandai-hobby.net/kr/schedule/',
        '건담베이스': 'https://www.gundam-base.net/products/index.php',
    };

    function SourceRenderer() {}
    SourceRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('div');
        this.eGui.style.cssText = 'display:flex;align-items:center;height:100%;overflow:hidden';
        this.refresh(params);
    };
    SourceRenderer.prototype.getGui = function () { return this.eGui; };
    SourceRenderer.prototype.refresh = function (params) {
        const source = params.data.source;
        const url = SOURCE_LINKS[source];
        this.eGui.innerHTML = url
            ? `<a href="${escHtml(url)}" target="_blank" rel="noopener noreferrer"
                  style="color:var(--accent);font-size:13px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${escHtml(source)}</a>`
            : escHtml(source || '');
        return true;
    };

    const LINK_STYLE = 'color:var(--accent);font-size:14px;cursor:pointer;text-decoration:none';

    // 사이트 — URL 을 새 창으로 여는 링크 아이콘과 URL 을 클립보드로 복사하는 아이콘
    function SiteRenderer() {}
    SiteRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('div');
        this.eGui.style.cssText = 'display:flex;align-items:center;justify-content:center;gap:6px;height:100%';
        this.refresh(params);
    };
    SiteRenderer.prototype.getGui = function () { return this.eGui; };
    SiteRenderer.prototype.refresh = function (params) {
        const url = params.data.sourceUrl;
        this.eGui.innerHTML = '';
        if (!url) return true;

        const link = document.createElement('a');
        link.style.cssText = LINK_STYLE;
        link.href = url;
        link.target = '_blank';
        link.rel = 'noopener noreferrer';
        link.innerHTML = '<i class="fa-solid fa-link"></i>';
        this.eGui.appendChild(link);

        const copyLink = document.createElement('a');
        copyLink.style.cssText = LINK_STYLE;
        copyLink.href = '#';
        copyLink.title = 'URL 복사';
        copyLink.innerHTML = '<i class="fa-solid fa-copy"></i>';
        copyLink.addEventListener('click', e => {
            e.preventDefault();
            copyUrl(url);
        });
        this.eGui.appendChild(copyLink);
        return true;
    };

    async function copyUrl(url) {
        try {
            await navigator.clipboard.writeText(url);
            Toast.success('URL 을 복사했습니다.');
        } catch (e) {
            Toast.error('URL 복사에 실패했습니다.');
        }
    }

    // 반다이 메뉴얼 URL(https://manual.bandai-hobby.net/menus/detail/{번호})에서 메뉴얼 번호만 추출
    const MANUAL_URL_PATTERN = /^https?:\/\/manual\.bandai-hobby\.net\/menus\/detail\/([^/?#]+)/i;

    function manualNumber(url) {
        const matched = url && url.match(MANUAL_URL_PATTERN);
        return matched ? matched[1] : '';
    }

    // 번호를 누르면 메뉴얼 상세 페이지를 새 창으로 열고, 옆 아이콘으로 URL 을 복사한다
    // 한 제품에 메뉴얼이 2개인 경우가 있어(조립설명서 + 씰 부착 지시/보충 설명서 등) 돋보기 버튼으로
    // 상세 페이지를 파싱하는 서버 API 를 호출하면, 실제 매뉴얼 PDF 링크를 개수만큼 펼쳐서 보여준다
    // 조회 결과는 행 데이터(_manuals)에 캐시해 필터/재렌더 후에도 유지되고, 새로고침하면 다시 비워진다
    function ManualRenderer() {}
    ManualRenderer.prototype.init = function (params) {
        this.eGui = document.createElement('div');
        this.eGui.style.cssText = 'display:flex;align-items:center;justify-content:center;gap:8px;height:100%';
        this.refresh(params);
    };
    ManualRenderer.prototype.getGui = function () { return this.eGui; };
    ManualRenderer.prototype.refresh = function (params) {
        const url = params.data.sourceUrl;
        const number = manualNumber(url);
        this.eGui.innerHTML = '';
        if (!number) return true;

        const manuals = params.data._manuals;
        if (!manuals) {
            this.eGui.appendChild(manualItem({ number, label: '메뉴얼 보기', pdfUrl: url }));
            this.eGui.appendChild(this.lookupButton(params));
        } else if (manuals.length) {
            manuals.forEach(manual => this.eGui.appendChild(manualItem(manual)));
        } else {
            const none = document.createElement('span');
            none.style.cssText = 'color:var(--text-muted);font-size:12px';
            none.textContent = '없음';
            this.eGui.appendChild(none);
        }
        return true;
    };

    // 메뉴얼 1건 — 새 창 링크(툴팁은 반다이 사이트의 매뉴얼 라벨) + URL 복사 아이콘
    function manualItem(manual) {
        const wrap = document.createElement('span');
        wrap.style.cssText = 'display:inline-flex;align-items:center;gap:4px';

        const link = document.createElement('a');
        link.style.cssText = LINK_STYLE + ';font-size:13px';
        link.href = manual.pdfUrl;
        link.target = '_blank';
        link.rel = 'noopener noreferrer';
        link.title = manual.label || '메뉴얼 보기';
        link.textContent = manual.number;
        wrap.appendChild(link);

        const copyLink = document.createElement('a');
        copyLink.style.cssText = LINK_STYLE;
        copyLink.href = '#';
        copyLink.title = '메뉴얼 링크 복사';
        copyLink.innerHTML = '<i class="fa-solid fa-copy"></i>';
        copyLink.addEventListener('click', e => {
            e.preventDefault();
            copyUrl(manual.pdfUrl);
        });
        wrap.appendChild(copyLink);
        return wrap;
    }

    ManualRenderer.prototype.lookupButton = function (params) {
        const btn = document.createElement('a');
        btn.style.cssText = LINK_STYLE;
        btn.href = '#';
        btn.title = '메뉴얼 조회';
        btn.innerHTML = '<i class="fa-solid fa-magnifying-glass"></i>';
        btn.addEventListener('click', async e => {
            e.preventDefault();
            btn.innerHTML = '<i class="fa-solid fa-spinner fa-spin"></i>';
            try {
                const query = '?url=' + encodeURIComponent(params.data.sourceUrl);
                const manuals = await Api.get('/api/admin/product-release-info/manuals' + query);
                params.data._manuals = manuals;
                this.refresh(params);
                if (!manuals.length) Toast.error('메뉴얼을 찾지 못했습니다.');
            } catch (err) {
                btn.innerHTML = '<i class="fa-solid fa-magnifying-glass"></i>';
                Toast.error(err.message);
            }
        });
        return btn;
    };

    // ---- Grid init ----

    function initGrid() {
        const gridEl = document.getElementById('product-release-info-grid');
        const centerStyle = { display: 'flex', alignItems: 'center', justifyContent: 'center' };
        const leftStyle   = { display: 'flex', alignItems: 'center', overflow: 'hidden' };
        const rightStyle  = { display: 'flex', alignItems: 'center', justifyContent: 'flex-end' };

        const colDefs = [
            {
                headerName: '', pinned: 'left', width: 84,
                resizable: false, sortable: false, filter: false,
                cellRenderer: ActionRenderer, cellStyle: centerStyle,
            },
            {
                headerName: '확인여부', width: 90, filter: false,
                headerClass: 'header-center',
                cellRenderer: CheckRenderer, cellStyle: centerStyle,
            },
            {
                headerName: '이미지', width: 100,
                resizable: false, sortable: false, filter: false,
                headerClass: 'header-center',
                cellRenderer: ImageRenderer, cellStyle: centerStyle,
            },
            {
                field: 'grade', headerName: '등급', width: 90, filter: false,
                headerClass: 'header-center',
                cellRenderer: GradeRenderer, cellStyle: centerStyle,
            },
            {
                field: 'source', headerName: '출처', width: 160, minWidth: 100, filter: false,
                cellRenderer: SourceRenderer, cellStyle: leftStyle,
            },
            {
                headerName: '제품명', flex: 1, minWidth: 260, filter: false,
                cellRenderer: NameRenderer, cellStyle: leftStyle,
            },
            {
                headerName: '발매년월', width: 110, filter: false,
                headerClass: 'header-center',
                cellStyle: centerStyle,
                valueGetter: p => formatReleaseDate(p.data.releaseYear, p.data.releaseMonth),
            },
            {
                field: 'price', headerName: '출시가격', width: 110, filter: false,
                headerClass: 'header-right',
                cellStyle: rightStyle,
                valueFormatter: p => p.value != null ? '¥ ' + p.value.toLocaleString() : '',
            },
            {
                field: 'sourceUrl', headerName: '사이트', width: 100, filter: false,
                resizable: false,
                cellRenderer: SiteRenderer, cellStyle: centerStyle,
            },
            {
                headerName: '메뉴얼 번호', width: 180, minWidth: 120, filter: false,
                headerClass: 'header-center',
                cellRenderer: ManualRenderer, cellStyle: centerStyle,
                valueGetter: p => manualNumber(p.data.sourceUrl),
            },
        ];

        gridApi = agGrid.createGrid(gridEl, {
            columnDefs: colDefs,
            rowData: [],
            rowHeight: 68,
            headerHeight: 40,
            defaultColDef: { resizable: true, sortable: false },
            animateRows: false,
            enableCellTextSelection: true,
            getRowId: params => String(params.data._rowId),
            overlayLoadingTemplate: '<span style="color:var(--text-muted)"><i class="fa-solid fa-spinner fa-spin"></i> 불러오는 중...</span>',
            overlayNoRowsTemplate: '<span style="color:var(--text-muted)">누락된 제품이 없습니다.</span>',
            isExternalFilterPresent: isFilterActive,
            doesExternalFilterPass: filterPass,
        });
    }

    // ---- Filter (서버에서 가져온 결과 내에서 등급/출처/제품명/확인여부로 클라이언트 사이드 필터링) ----

    function isFilterActive() {
        return !!(
            document.getElementById('search-grade')?.value ||
            document.getElementById('search-source')?.value ||
            document.getElementById('search-name')?.value.trim() ||
            document.getElementById('search-release-from')?.value ||
            document.getElementById('search-release-to')?.value ||
            document.getElementById('search-checked')?.value
        );
    }

    function filterPass(node) {
        const grade = document.getElementById('search-grade')?.value;
        const source = document.getElementById('search-source')?.value;
        const name = document.getElementById('search-name')?.value.trim().toLowerCase();
        const checkedFilter = document.getElementById('search-checked')?.value;
        const yearFrom = parseInt(document.getElementById('search-release-from')?.value, 10);
        const yearTo = parseInt(document.getElementById('search-release-to')?.value, 10);
        if (grade && node.data.grade !== grade) return false;
        if (source && node.data.source !== source) return false;
        if (checkedFilter !== '' && String(node.data.checked) !== checkedFilter) return false;
        // 출시년도 범위를 지정하면 출시년도가 없는 행은 제외한다
        if (!Number.isNaN(yearFrom) && !(node.data.releaseYear >= yearFrom)) return false;
        if (!Number.isNaN(yearTo) && !(node.data.releaseYear <= yearTo)) return false;
        if (name) {
            const hit = [node.data.nameKo, node.data.nameEn, node.data.nameJp]
                .some(v => v && v.toLowerCase().includes(name));
            if (!hit) return false;
        }
        return true;
    }

    // 출처 콤보박스를 조회 결과에 있는 출처로 채운다 — 새로고침 후에도 선택값이 남아 있으면 유지
    function renderSourceOptions(rows) {
        const select = document.getElementById('search-source');
        const selected = select.value;
        const sources = [...new Set(rows.map(r => r.source).filter(Boolean))].sort();
        select.innerHTML = '<option value="">출처 전체</option>' +
            sources.map(s => `<option value="${escHtml(s)}">${escHtml(s)}</option>`).join('');
        select.value = sources.includes(selected) ? selected : '';
        syncSelectOptions(select);
    }

    // ---- Search ----

    // 발매년월 내림차순(최신이 위) — 값이 없는 항목은 가장 아래로
    function compareReleaseDateDesc(a, b) {
        const ay = a.releaseYear ?? -Infinity;
        const by = b.releaseYear ?? -Infinity;
        if (ay !== by) return by - ay;
        const am = a.releaseMonth ?? -Infinity;
        const bm = b.releaseMonth ?? -Infinity;
        return bm - am;
    }

    async function search() {
        setSearching(true);
        gridApi.setGridOption('loading', true);
        try {
            const rows = await Api.get('/api/admin/product-release-info');
            rows.sort(compareReleaseDateDesc);
            rows.forEach(r => { r._rowId = ++rowSeq; });
            renderSourceOptions(rows);
            gridApi.setGridOption('rowData', rows);
            Toast.success(`${rows.length}건의 제품 출시 정보를 조회했습니다.`);
        } catch (e) {
            Toast.error(e.message);
        } finally {
            gridApi.setGridOption('loading', false);
            setSearching(false);
        }
    }

    function setSearching(loading) {
        const btn = document.getElementById('btn-refresh');
        btn.disabled = loading;
        btn.innerHTML = loading
            ? '<i class="fa-solid fa-spinner fa-spin"></i>'
            : '<i class="fa-solid fa-rotate"></i>';
    }

    // ---- Add / Box art search ----

    // 제품을 등록해도 확인여부는 바꾸지 않는다 — 확인/미확인은 관리자가 셀을 눌러 직접 전환한다
    function openAddForRow(row) {
        ProductModal.openAdd({
            grade: row.grade,
            modelNumber: row.modelNumber,
            name: row.nameKo || row.nameEn || row.nameJp,
            releaseYear: row.releaseYear,
            releaseMonth: row.releaseMonth,
            price: row.price,
            series: row.series,
            sourceUrls: row.sourceUrl ? [row.sourceUrl] : [],
            imageUrl: row.imageUrl,
        });
    }

    async function toggleChecked(params) {
        const row = params.data;
        const next = !row.checked;
        try {
            if (next) {
                await Api.put(`/api/admin/product-release-info/check/${encodeURIComponent(row.hash)}`);
            } else {
                await Api.delete(`/api/admin/product-release-info/check/${encodeURIComponent(row.hash)}`);
            }
            row.checked = next;
            gridApi.applyTransaction({ update: [row] });
            gridApi.onFilterChanged();
        } catch (e) {
            Toast.error(e.message);
        }
    }

    function openBoxArtSearch(row) {
        const name = row.nameEn || row.nameJp || row.nameKo;
        const parts = ['gunpla', row.grade, row.releaseYear, name, 'boxart'];
        const query = parts.filter(Boolean).join(' ');
        window.open('https://www.google.com/search?tbm=isch&q=' + encodeURIComponent(query), '_blank', 'noopener');
    }

    // ---- Lightbox ----

    function openLightbox(url) {
        if (!url) return;
        document.getElementById('lightbox-img').src = _url('/api/admin/product-release-info/image?url=' + encodeURIComponent(url));
        document.getElementById('lightbox-overlay').classList.add('active');
        PopupNav.open(closeLightbox);
    }

    function closeLightbox() {
        document.getElementById('lightbox-img').removeAttribute('src');
        document.getElementById('lightbox-overlay').classList.remove('active');
        PopupNav.close();
    }

    /** 서버가 내려주는 이미지는 JPEG 이지만 클립보드는 PNG 만 허용하므로 캔버스로 변환한다.
     *  (이미지는 같은 출처의 프록시 API 로 받으므로 캔버스가 오염되지 않는다) */
    function toPngBlob(img) {
        const canvas = document.createElement('canvas');
        canvas.width = img.naturalWidth;
        canvas.height = img.naturalHeight;
        canvas.getContext('2d').drawImage(img, 0, 0);
        return new Promise((resolve, reject) => {
            canvas.toBlob(blob => (blob ? resolve(blob) : reject(new Error('이미지 변환 실패'))), 'image/png');
        });
    }

    async function copyLightboxImage() {
        const img = document.getElementById('lightbox-img');
        if (!img.src || !img.naturalWidth) {
            Toast.error('이미지를 아직 불러오지 못했습니다.');
            return;
        }
        try {
            const blob = await toPngBlob(img);
            await navigator.clipboard.write([new ClipboardItem({ 'image/png': blob })]);
            Toast.success('이미지를 복사했습니다.');
            closeLightbox();
        } catch (e) {
            Toast.error('이미지 복사에 실패했습니다.');
        }
    }

    // ---- Init ----

    document.addEventListener('DOMContentLoaded', async () => {
        initGrid();
        createColumnDropdown(document.getElementById('column-visibility'), gridApi);
        document.getElementById('btn-refresh').addEventListener('click', search);
        const applyFilter = () => gridApi.onFilterChanged();
        document.getElementById('search-name').addEventListener('input', debounce(applyFilter, 300));
        document.getElementById('search-name').addEventListener('keypress', e => { if (e.key === 'Enter') applyFilter(); });
        ['search-grade', 'search-source', 'search-checked'].forEach(id => {
            document.getElementById(id).addEventListener('change', applyFilter);
        });
        ['search-release-from', 'search-release-to'].forEach(id => {
            document.getElementById(id).addEventListener('input', debounce(applyFilter, 300));
        });
        document.getElementById('lightbox-overlay').addEventListener('click', closeLightbox);
        document.getElementById('lightbox-copy').addEventListener('click', e => {
            e.stopPropagation(); // 오버레이 클릭(닫기)으로 전파되지 않게 함 — 복사 성공 후에만 닫는다
            copyLightboxImage();
        });
        const categories = await Api.get('/api/admin/categories');
        ProductModal.init({ categories });
        search();
    });
})();
