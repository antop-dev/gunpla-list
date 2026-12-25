package ai.antop.gunpla.manual.repository

import ai.antop.gunpla.manual.entity.Decal
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface DecalRepository : JpaRepository<Decal, String> {
    fun findByManualIdOrderByDecalNumber(manualId: String): List<Decal>

    @Modifying
    @Query("DELETE FROM Decal d WHERE d.manualId = :manualId")
    fun deleteAllByManualIdQuery(manualId: String)
}
