package ai.antop.gunpla.product.entity

import com.github.f4b6a3.ulid.UlidCreator
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

// 제품 ↔ 메뉴얼 N:M 연결 ((product_id, manual_id) UNIQUE) — sort_order 는 제품 화면에 보여줄 메뉴얼 순서
@Entity
@Table(name = "product_manual")
class ProductManual(
    // PK 는 AUTOINCREMENT 대신 ULID — 객체를 만들 때 바로 발급한다
    @Id
    var id: String = UlidCreator.getMonotonicUlid().toString(),
    @Column(name = "product_id", nullable = false)
    var productId: Long,
    @Column(name = "manual_id", nullable = false)
    var manualId: String,
    @Column(name = "sort_order", nullable = false)
    var sortOrder: Int = 0,
)
