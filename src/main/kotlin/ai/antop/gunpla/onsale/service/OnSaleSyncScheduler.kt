package ai.antop.gunpla.onsale.service

import ai.antop.gunpla.common.jitter.Jitter
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.annotation.Profile
import org.springframework.context.event.EventListener
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Instant

// 판매제품 수집 트리거 — 서버 기동 직후 1회 + 관리자 대시보드에서 설정한 주기(분)마다 OnSaleSyncService.sync() 를 호출한다
// 스케줄러는 매분 0초에 깨어나서, epoch 기준 분이 주기로 나누어떨어질 때만 수집한다
// (예: 5분이면 매시 0/5/10/.../55분 — 주기를 바꿔도 재시작 없이 다음 분부터 반영)
// 주기 실행은 @Jitter(최대 30초)로 랜덤 지연 후 수집한다 — 매분 tick 마다 지연이 먼저 걸리고 주기 체크는 그 뒤에 한다. 기동 직후 1회는 지연 없음
// 관리자 대시보드에서 수집을 끈 상태(OnSaleSyncSettingService)면 트리거를 건너뛴다
// 외부 사이트 스크래핑과 신규 판매 알림 메일 발송이 함께 일어나므로 prd 프로파일에서만 동작한다
@Component
@Profile("prd")
class OnSaleSyncScheduler(
    private val onSaleSyncService: OnSaleSyncService,
    private val onSaleSyncSettingService: OnSaleSyncSettingService,
) {
    @EventListener(ApplicationReadyEvent::class)
    fun onStartup() {
        if (!onSaleSyncSettingService.get().enabled) return
        onSaleSyncService.sync()
    }

    @Scheduled(cron = "0 * * * * *")
    @Jitter(maxSeconds = 30)
    fun onSchedule() {
        val setting = onSaleSyncSettingService.get()
        if (!setting.enabled) return
        val epochMinute = Instant.now().epochSecond / 60
        if (epochMinute % setting.intervalMinutes != 0L) return
        onSaleSyncService.sync()
    }
}
