package ai.antop.gunpla.manual.repository

import ai.antop.gunpla.manual.entity.JapaneseCharUsage
import org.springframework.data.jpa.repository.JpaRepository

interface JapaneseCharUsageRepository : JpaRepository<JapaneseCharUsage, String> {
    fun findByCharacter(character: String): JapaneseCharUsage?

    fun findTop20ByCountGreaterThanOrderByCountDesc(count: Int): List<JapaneseCharUsage>
}
