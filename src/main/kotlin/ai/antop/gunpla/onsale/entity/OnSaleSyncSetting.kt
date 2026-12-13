package ai.antop.gunpla.onsale.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

// 판매제품 수집 배치 설정 — 단일 행(id=1)
@Entity
@Table(name = "on_sale_sync_setting")
class OnSaleSyncSetting(
    @Id
    var id: Long = OnSaleSyncSetting.SINGLETON_ID,
    /** 수집 배치 동작 여부 (SQLite INTEGER 0/1) */
    @Column(nullable = false)
    var enabled: Boolean = true,
    /** 수집 주기(분) */
    @Column(name = "interval_minutes", nullable = false)
    var intervalMinutes: Int = DEFAULT_INTERVAL_MINUTES,
) {
    companion object {
        const val SINGLETON_ID = 1L
        const val DEFAULT_INTERVAL_MINUTES = 1
    }
}
