package ai.antop.gunpla.product.repository

import ai.antop.gunpla.product.entity.ProductManual
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query

interface ProductManualRepository : JpaRepository<ProductManual, String> {
    fun findAllByProductIdOrderBySortOrderAsc(productId: Long): List<ProductManual>

    fun findAllByOrderBySortOrderAsc(): List<ProductManual>

    fun findAllByProductIdInOrderBySortOrderAsc(productIds: Collection<Long>): List<ProductManual>

    // 연결을 통째로 갈아끼울 때 파생 delete 는 INSERT 뒤에 flush 되어 (product_id, manual_id) UNIQUE 와 충돌하므로 JPQL 로 즉시 삭제한다
    // 제품 요청 승인처럼 같은 트랜잭션에서 다른 엔티티를 이어서 수정하는 호출이 있으므로 영속성 컨텍스트는 비우지 않는다
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM ProductManual pm WHERE pm.productId = :productId")
    fun deleteAllByProductIdQuery(productId: Long)

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM ProductManual pm WHERE pm.manualId = :manualId")
    fun deleteAllByManualIdQuery(manualId: String)
}
