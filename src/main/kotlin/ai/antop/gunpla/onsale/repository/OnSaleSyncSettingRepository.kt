package ai.antop.gunpla.onsale.repository

import ai.antop.gunpla.onsale.entity.OnSaleSyncSetting
import org.springframework.data.jpa.repository.JpaRepository

interface OnSaleSyncSettingRepository : JpaRepository<OnSaleSyncSetting, Long>
