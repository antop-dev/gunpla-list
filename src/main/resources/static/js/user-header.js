/* 사용자 사이트 공통 헤더 동작 (fragments/user-header.html) — common.js 다음에 로드한다
 * 제품 목록(/)과 판매제품 모아보기(/on-sale)가 같이 쓴다
 * - 프로필 버튼: 로그아웃 확인
 * - 설정 팝업(닉네임 / 보유상품 공유 / 신규 판매제품 알림)과 설정 버튼 알림 배지
 * - 닉네임 설정 팝업 (닉네임을 정하지 않은 신규 사용자가 로그인하면 띄운다)
 * - 공유 버튼/공유 팝업 (설정에서 공유를 허용한 경우에만 활성화)
 * - 이용 안내 팝업 (로그인 여부와 상관없이 동작, "더 이상 보지 않기" 전까지 들어올 때마다 자동으로 띄운다)
 * 로그인하지 않았으면 헤더에 설정/공유 버튼과 팝업이 없으므로 그 부분은 아무 것도 하지 않는다
 */
(function () {
    // ---- Logout ----

    async function confirmLogout() {
        const ok = await Confirm.show(t('header.logout.confirm'));
        if (ok) document.getElementById('form-logout').submit();
    }

    // ---- Settings (닉네임 / 보유상품 공유 / 신규 판매제품 알림) ----

    // 공유를 허용한 경우의 공유 URL — 공유 버튼 활성화 여부와 공유 팝업에서 쓴다 (허용 안 하면 null)
    let shareUrl = null;

    // 헤더 공유 버튼 — 공유를 허용한 경우에만 활성화
    function updateShareButton(share) {
        shareUrl = share?.enabled ? share.shareUrl : null;
        const btn = document.getElementById('btn-share');
        if (!btn) return;
        btn.disabled = !shareUrl;
        btn.title = shareUrl ? t('header.share') : t('header.share.disabled');
    }

    // 설정 버튼 오른쪽 위 배지 — 신규 판매제품 알림 수신 동의 여부를 켜짐(초록)/꺼짐(빨강) 색으로 표시
    function updateNotifyBadge(notifyOnSale) {
        const badge = document.getElementById('notify-badge');
        if (!badge) return;
        const on = notifyOnSale === true;
        badge.classList.toggle('notify-badge-on', on);
        badge.classList.toggle('notify-badge-off', !on);
    }

    // 설정 상태를 헤더(공유 버튼, 알림 배지)에 반영
    function applySettingsToHeader(settings) {
        updateShareButton(settings.share);
        updateNotifyBadge(settings.notification.notifyOnSale);
    }

    // 페이지 진입 시 설정을 가져와 헤더에 반영 (팝업을 열지 않고 조용히 갱신)
    // 닉네임을 아직 정하지 않은 신규 사용자면 닉네임 설정 팝업을 띄운다
    async function refreshHeaderSettings() {
        try {
            const settings = await Api.get('/api/user/settings');
            applySettingsToHeader(settings);
            if (settings.profile.nicknameRequired) openNickname(settings.profile.nickname);
        } catch (e) {
            // 조회 실패 시 공유 버튼은 비활성, 배지는 꺼짐 표시인 기본 상태로 둔다
        }
    }

    // 설정 탭(일반/알림) 전환 — 탭만 바꿀 뿐 입력값은 유지되고, 저장은 모든 탭을 한 번에 한다
    function selectSettingsTab(name) {
        document.querySelectorAll('#modal-settings .settings-tab').forEach(tab => {
            const active = tab.dataset.settingsTab === name;
            tab.classList.toggle('active', active);
            tab.setAttribute('aria-selected', String(active));
        });
        document.querySelectorAll('#modal-settings .settings-panel').forEach(panel => {
            const active = panel.id === `settings-panel-${name}`;
            panel.classList.toggle('active', active);
            panel.hidden = !active;
        });
        notifySelects.forEach(ts => ts.close());
    }

    // 알림 받을 출처/등급 멀티 셀렉트(Tom Select) — 판매제품 페이지 필터처럼 체크박스 옵션에 입력칸은 없고,
    // 선택한 값은 회색 태그(× 로 제거 가능)로 보여준다
    // 팝업 본문(.modal-body)이 overflow 스크롤이라 드롭다운이 잘리지 않도록 body 에 붙인다
    const notifySelects = new Map();

    function getNotifySelect(id) {
        if (notifySelects.has(id)) return notifySelects.get(id);
        const el = document.getElementById(id);
        if (!el || typeof TomSelect === 'undefined') return null;
        const ts = new TomSelect(el, {
            plugins: ['checkbox_options', 'remove_button'],
            controlInput: null,
            closeAfterSelect: false,
            hideSelected: false,
            dropdownParent: 'body',
            render: {
                item: (data, escape) => `<div class="notify-grade-tag">${escape(data.text)}</div>`,
            },
            onChange: values => renderNotifySelectSummary(ts, values),
        });
        ts.dropdown.classList.add('notify-grades-dropdown');
        notifySelects.set(id, ts);
        return ts;
    }

    // 선택이 없을 때만 컨트롤에 안내 문구("출처 선택"/"등급 선택")를 표시 — 선택이 있으면 태그만 보인다(user.css)
    function renderNotifySelectSummary(ts, values) {
        const selected = Array.isArray(values) ? values : [values].filter(Boolean);
        ts.control.dataset.summary = ts.input.dataset.placeholder;
        ts.control.dataset.empty = String(selected.length === 0);
    }

    // 저장된 순서가 아닌 옵션 순서로 보이도록 정렬해서 채운다
    function setNotifySelectValues(id, values) {
        const ts = getNotifySelect(id);
        if (!ts) return;
        const order = Object.keys(ts.options);
        const sorted = (values || []).filter(v => order.includes(v))
            .sort((a, b) => order.indexOf(a) - order.indexOf(b));
        ts.setValue(sorted, true);
        renderNotifySelectSummary(ts, sorted);
    }

    function getNotifySelectValues(id) {
        const value = notifySelects.get(id)?.getValue() || [];
        return Array.isArray(value) ? value : [value].filter(Boolean);
    }

    async function openSettings() {
        try {
            const settings = await Api.get('/api/user/settings');
            const notification = settings.notification;
            document.getElementById('field-nickname').value = settings.profile.nickname;
            document.getElementById('field-share-enabled').checked = settings.share.enabled;
            document.getElementById('field-notify-on-sale').checked = notification.notifyOnSale;
            document.getElementById('field-notify-email').value = notification.notifyEmail || '';
            setNotifySelectValues('field-notify-sources', notification.notifySources);
            setNotifySelectValues('field-notify-grades', notification.notifyGrades);
            applySettingsToHeader(settings);
            selectSettingsTab('general');
            document.getElementById('modal-settings')?.classList.add('active');
            PopupNav.open(closeSettings);
        } catch (e) {
            Toast.error(t('settings.loadFailed'));
        }
    }

    function closeSettings() {
        notifySelects.forEach(ts => ts.close());
        document.getElementById('modal-settings')?.classList.remove('active');
        PopupNav.close();
    }

    // 입력 오류가 있는 탭으로 옮겨서 알려준다
    function settingsError(tab, message) {
        selectSettingsTab(tab);
        Toast.error(message);
    }

    async function saveSettings() {
        const nickname = document.getElementById('field-nickname').value.trim();
        const shareEnabled = document.getElementById('field-share-enabled').checked;
        const notifyOnSale = document.getElementById('field-notify-on-sale').checked;
        const notifyEmail = document.getElementById('field-notify-email').value.trim();
        const notifySources = getNotifySelectValues('field-notify-sources');
        const notifyGrades = getNotifySelectValues('field-notify-grades');
        if (!nickname) {
            settingsError('general', t('settings.nickname.required'));
            return;
        }
        if (notifyOnSale && !notifyEmail) {
            settingsError('notification', t('settings.notify.email.required'));
            return;
        }
        if (notifyOnSale && notifySources.length === 0) {
            settingsError('notification', t('settings.notify.sources.required'));
            return;
        }
        if (notifyOnSale && notifyGrades.length === 0) {
            settingsError('notification', t('settings.notify.grades.required'));
            return;
        }
        try {
            const settings = await Api.put('/api/user/settings', {
                profile: { nickname },
                share: { enabled: shareEnabled },
                notification: { notifyOnSale, notifyEmail, notifySources, notifyGrades },
            });
            applySettingsToHeader(settings);
            Toast.success(t('settings.saved'));
            closeSettings();
        } catch (e) {
            Toast.error(e.message || t('common.saveFailed'));
        }
    }

    // ---- Nickname (로그인 후 최초 닉네임 설정) ----

    // 기본값으로 구글 이름을 넣고 커서를 둔다 — 안내 팝업이 자동으로 떠 있어도 그 위(DOM 순서상 나중)에 뜬다
    function openNickname(defaultNickname) {
        const modal = document.getElementById('modal-nickname');
        if (!modal || modal.classList.contains('active')) return;
        const input = document.getElementById('field-first-nickname');
        input.value = defaultNickname || '';
        modal.classList.add('active');
        PopupNav.open(skipNickname);
        input.focus();
        input.select();
    }

    function closeNickname() {
        document.getElementById('modal-nickname')?.classList.remove('active');
        PopupNav.close();
    }

    async function saveNickname() {
        const nickname = document.getElementById('field-first-nickname').value.trim();
        if (!nickname) {
            Toast.error(t('settings.nickname.required'));
            return;
        }
        try {
            await Api.put('/api/user/settings/nickname', { nickname });
            Toast.success(t('nickname.saved'));
            closeNickname();
        } catch (e) {
            Toast.error(e.message || t('common.saveFailed'));
        }
    }

    // 건너뛰기(뒤로가기/ESC 포함) — 구글 이름을 그대로 닉네임으로 쓴다
    async function skipNickname() {
        closeNickname();
        try {
            await Api.post('/api/user/settings/nickname/skip');
        } catch (e) {
            // 실패하면 다음 페이지 진입 때 다시 묻는다
        }
    }

    // ---- Share ----

    function openShare() {
        if (!shareUrl) return;
        const link = document.getElementById('share-url-link');
        link.href = shareUrl;
        link.textContent = shareUrl;
        renderShareQr(shareUrl);
        document.getElementById('modal-share')?.classList.add('active');
        PopupNav.open(closeShare);
    }

    // 공유 URL QR 코드 — qr-code-styling 으로 RX-78-2 컬러를 입힌다
    // 흰 장갑(배경) + 가슴 파랑 → 허리 빨강 그라데이션(도트) + 파랑 모서리 + 빨강 모서리 눈
    // 노랑(V안테나/덕트)은 흰 배경과 명도 차이가 작아 인식률이 떨어지므로 QR 에는 쓰지 않고 틀(CSS)에만 쓴다
    // 복사한 이미지가 선명하도록 크게 그리고 화면에서는 CSS 로 줄여 보여준다
    const QR_SIZE = 600;
    let shareQr = null;

    function renderShareQr(url) {
        if (shareQr) {
            shareQr.update({ data: url });
            return;
        }
        shareQr = new QRCodeStyling({
            width: QR_SIZE,
            height: QR_SIZE,
            type: 'canvas',
            data: url,
            margin: 24,
            qrOptions: { errorCorrectionLevel: 'M' },
            dotsOptions: {
                type: 'square',
                gradient: {
                    type: 'linear',
                    rotation: Math.PI / 2,
                    colorStops: [{ offset: 0, color: '#2f45b5' }, { offset: 1, color: '#d42a30' }],
                },
            },
            cornersSquareOptions: { type: 'square', color: '#2f45b5' },
            cornersDotOptions: { type: 'square', color: '#d42a30' },
            backgroundOptions: { color: '#f7f7f5' },
        });
        shareQr.append(document.getElementById('share-qr-canvas'));
    }

    // QR 이미지(PNG)를 클립보드에 복사 — Safari 는 사용자 동작 안에서 바로 ClipboardItem 을 만들어야 해서 Promise 를 그대로 넘긴다
    async function copyShareQr() {
        if (!shareQr) return;
        try {
            const png = shareQr.getRawData('png');
            await navigator.clipboard.write([new ClipboardItem({ 'image/png': png })]);
            Toast.success(t('share.modal.qr.copied'));
        } catch (e) {
            Toast.error(t('share.modal.qr.copyFailed'));
        }
    }

    function closeShare() {
        document.getElementById('modal-share')?.classList.remove('active');
        PopupNav.close();
    }

    // 클립보드 API 를 못 쓰는 환경(비보안 컨텍스트 등)에서는 링크 글자를 선택해 두어 직접 복사할 수 있게 한다
    async function copyShareUrl() {
        const link = document.getElementById('share-url-link');
        try {
            await navigator.clipboard.writeText(link.href);
            Toast.success(t('share.modal.copied'));
        } catch (e) {
            window.getSelection().selectAllChildren(link);
            Toast.error(t('share.modal.copyFailed'));
        }
    }

    // ---- Guide (이용 안내) ----

    // '더 이상 보지 않기'를 체크하지 않았으면 페이지에 들어올 때마다 자동으로 띄운다
    // 체크 상태는 바꾸는 즉시 브라우저에 저장한다 — 팝업을 닫지 않고 새로고침해도 그대로 반영되도록
    // 키에 hint: 접두사를 쓰지 않는다 — rainbow-hint.js 가 hint: 키를 무지개 안내 이름으로 읽는다
    const GUIDE_HIDDEN_KEY = 'guide:hidden';

    function isGuideHidden() {
        try { return localStorage.getItem(GUIDE_HIDDEN_KEY) === '1'; } catch (e) { return false; }
    }

    function setGuideHidden(hidden) {
        try {
            if (hidden) localStorage.setItem(GUIDE_HIDDEN_KEY, '1');
            else localStorage.removeItem(GUIDE_HIDDEN_KEY);
        } catch (e) {
            // 저장소를 못 쓰는 환경(사생활 보호 모드 등)이면 다음에 또 뜰 뿐이다
        }
    }

    function openGuide() {
        const modal = document.getElementById('modal-guide');
        if (!modal || modal.classList.contains('active')) return;
        document.getElementById('field-guide-hide').checked = isGuideHidden();
        document.getElementById('guide-body').scrollTop = 0;
        modal.classList.add('active');
        PopupNav.open(closeGuide);
    }

    function closeGuide() {
        document.getElementById('modal-guide')?.classList.remove('active');
        PopupNav.close();
    }

    // 목차 — 팝업 본문 안에서만 스크롤한다 (앵커 해시 이동은 popstate 를 일으켜 팝업이 닫힌다)
    function scrollGuideTo(e) {
        const btn = e.target.closest('[data-guide-target]');
        if (!btn) return;
        document.getElementById(btn.dataset.guideTarget)?.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }

    document.addEventListener('DOMContentLoaded', () => {
        if (!document.getElementById('modal-guide')) return;

        document.getElementById('btn-guide')?.addEventListener('click', (e) => {
            e.preventDefault();
            openGuide();
        });
        document.getElementById('modal-guide-close').addEventListener('click', closeGuide);
        document.getElementById('btn-guide-close').addEventListener('click', closeGuide);
        document.getElementById('modal-guide').addEventListener('click', (e) => {
            if (e.target === e.currentTarget) closeGuide();
        });
        document.getElementById('field-guide-hide').addEventListener('change', (e) => setGuideHidden(e.target.checked));
        document.querySelector('#modal-guide .guide-toc').addEventListener('click', scrollGuideTo);
        if (!isGuideHidden()) openGuide();
    });

    // ---- Init ----

    document.addEventListener('DOMContentLoaded', () => {
        if (!document.getElementById('btn-profile')) return;

        document.getElementById('btn-profile').addEventListener('click', confirmLogout);
        document.getElementById('btn-settings')?.addEventListener('click', openSettings);
        refreshHeaderSettings();
        document.getElementById('modal-settings-close')?.addEventListener('click', closeSettings);
        document.getElementById('btn-settings-cancel')?.addEventListener('click', closeSettings);
        document.getElementById('btn-settings-save')?.addEventListener('click', saveSettings);
        document.getElementById('modal-settings')?.addEventListener('click', (e) => {
            if (e.target === e.currentTarget) closeSettings();
        });
        document.querySelectorAll('#modal-settings .settings-tab').forEach(tab => {
            tab.addEventListener('click', () => selectSettingsTab(tab.dataset.settingsTab));
        });

        document.getElementById('btn-nickname-save')?.addEventListener('click', saveNickname);
        document.getElementById('btn-nickname-skip')?.addEventListener('click', skipNickname);
        document.getElementById('field-first-nickname')?.addEventListener('keydown', (e) => {
            if (e.key === 'Enter' && !e.isComposing) saveNickname();
        });

        document.getElementById('btn-share')?.addEventListener('click', openShare);
        document.getElementById('modal-share-close')?.addEventListener('click', closeShare);
        document.getElementById('btn-share-copy')?.addEventListener('click', copyShareUrl);
        document.getElementById('share-qr')?.addEventListener('click', copyShareQr);
        document.getElementById('modal-share')?.addEventListener('click', (e) => {
            if (e.target === e.currentTarget) closeShare();
        });
    });
})();
