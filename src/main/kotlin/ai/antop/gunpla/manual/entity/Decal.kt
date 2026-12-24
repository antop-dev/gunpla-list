package ai.antop.gunpla.manual.entity

import com.github.f4b6a3.ulid.UlidCreator
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDateTime

// 메뉴얼 페이지 위의 데칼 위치 — 좌표는 페이지 기준 백분율(0~100)
@Entity
@Table(name = "decal")
class Decal(
    // PK 는 AUTOINCREMENT 대신 ULID — 객체를 만들 때 바로 발급한다
    @Id
    var id: String = UlidCreator.getMonotonicUlid().toString(),
    @Column(name = "manual_id", nullable = false)
    var manualId: String,
    // PDF 페이지 번호 (1-based)
    @Column(name = "page_number", nullable = false)
    var pageNumber: Int,
    // 데칼 식별 번호 문자열 (예: 1, A, ア)
    @Column(name = "decal_number", nullable = false)
    var decalNumber: String,
    @Column(nullable = false)
    var x: Double,
    @Column(nullable = false)
    var y: Double,
    // 데칼 배경색 (RGB hex, 예: #ffffff)
    @Column(nullable = false)
    var color: String = "#ffffff",
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var shape: DecalShape = DecalShape.CIRCLE,
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime = LocalDateTime.now(),
)
