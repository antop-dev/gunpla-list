package ai.antop.gunpla.onsale.service

import ai.antop.gunpla.common.exception.BadRequestException
import ai.antop.gunpla.onsale.dto.OnSaleSyncSettingDto
import ai.antop.gunpla.onsale.dto.OnSaleSyncSettingUpdateRequestDto
import ai.antop.gunpla.onsale.entity.OnSaleSyncSetting
import ai.antop.gunpla.onsale.repository.OnSaleSyncSettingRepository
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

private val log = KotlinLogging.logger {}

// 판매제품 수집 배치 설정(켜기/끄기, 주기) — DB(on_sale_sync_setting)에 저장해 서버 재시작 후에도 유지된다
// 행이 없으면(마이그레이션 이전 데이터 등) 기본값(켜짐, 1분)으로 본다
@Service
class OnSaleSyncSettingService(
    private val onSaleSyncSettingRepository: OnSaleSyncSettingRepository,
) {
    @Transactional(readOnly = true)
    fun get(): OnSaleSyncSettingDto = findOrDefault().toDto()

    @Transactional
    fun update(request: OnSaleSyncSettingUpdateRequestDto): OnSaleSyncSettingDto {
        val intervalMinutes = request.intervalMinutes
        if (intervalMinutes != null && intervalMinutes !in MIN_INTERVAL_MINUTES..MAX_INTERVAL_MINUTES) {
            throw BadRequestException("수집 주기는 $MIN_INTERVAL_MINUTES~${MAX_INTERVAL_MINUTES}분 사이로 입력해주세요.")
        }
        val setting = findOrDefault()
        request.enabled?.let { setting.enabled = it }
        intervalMinutes?.let { setting.intervalMinutes = it }
        onSaleSyncSettingRepository.save(setting)
        log.info { "on-sale sync setting: enabled=${setting.enabled}, intervalMinutes=${setting.intervalMinutes}" }
        return setting.toDto()
    }

    private fun findOrDefault(): OnSaleSyncSetting =
        onSaleSyncSettingRepository.findById(OnSaleSyncSetting.SINGLETON_ID).orElseGet { OnSaleSyncSetting() }

    private fun OnSaleSyncSetting.toDto() =
        OnSaleSyncSettingDto(
            enabled = enabled,
            intervalMinutes = intervalMinutes,
        )

    companion object {
        const val MIN_INTERVAL_MINUTES = 1

        // 하루
        const val MAX_INTERVAL_MINUTES = 1440
    }
}
