package ai.antop.gunpla.manual.repository

import ai.antop.gunpla.manual.entity.Manual
import org.springframework.data.jpa.repository.JpaRepository

interface ManualRepository : JpaRepository<Manual, String> {
    // ULID 는 시간순으로 정렬되므로 id 내림차순 = 최근 등록순
    fun findAllByOrderByIdDesc(): List<Manual>

    fun findAllByIdIn(ids: Collection<String>): List<Manual>
}
