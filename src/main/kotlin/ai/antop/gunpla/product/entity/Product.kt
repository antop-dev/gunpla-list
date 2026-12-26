package ai.antop.gunpla.product.entity

import ai.antop.gunpla.common.converter.NewlineSeparatedListConverter
import jakarta.persistence.*
import java.time.LocalDateTime
import java.time.ZoneOffset

// 건프라 제품 마스터 엔티티
// 박스아트는 여러 장을 등록할 수 있어 product_box_art 테이블(ProductBoxArt)로 분리되어 있다
@Entity
@Table(name = "product")
class Product(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,
    @Column(nullable = false)
    var grade: String,
    // 스케일 — 1/144, 1/100, 1/60 (스케일이 없거나 알 수 없으면 null)
    @Column
    var scale: String? = null,
    @Column(name = "model_number")
    var modelNumber: String? = null,
    // 한국어 제품명 — 영어/일본어 제품명이 없을 때 대신 보여주는 기본 제품명
    @Column(nullable = false)
    var name: String,
    // 영어 제품명 — 사용자 화면 언어가 영어/일본어일 때 보여준다 (일본어 제품명이 없으면 일본어 화면도 영어로 대신)
    @Column(name = "name_en")
    var nameEn: String? = null,
    // 일본어 제품명 — 사용자 화면 언어가 일본어일 때 보여준다
    @Column(name = "name_ja")
    var nameJa: String? = null,
    // 품번 — 반다이 제품 고유 번호 (7자리 관리 번호 또는 JAN 코드)
    @Column(name = "product_no")
    var productNo: String? = null,
    // JAN — 제품 바코드 코드 (13자리)
    @Column(name = "jan")
    var jan: String? = null,
    @Column(name = "release_year")
    var releaseYear: Int? = null,
    @Column(name = "release_month")
    var releaseMonth: Int? = null,
    @Column
    var currency: String? = null,
    @Column
    var price: Long? = null,
    // 제품 정보 원출처 링크 (공식 사이트, 뉴스 등) — 여러 개 등록 가능하고 순서대로 보여준다
    // DB 는 source_url 컬럼 하나에 개행으로 합쳐 저장하고, 코드에서는 항상 목록으로 다룬다 (변환은 컨버터가 전담)
    // 메뉴얼은 product_manual 테이블(ProductManual)로 연결한다 — product.manual_url 컬럼은 이관용으로만 남아 있다
    @Convert(converter = NewlineSeparatedListConverter::class)
    @Column(name = "source_url")
    var sourceUrls: List<String> = emptyList(),
    @Column
    var series: String? = null,
    // 카테고리 N:1 직접 참조 (V2 에서 product_category 중간 테이블에서 전환됨)
    @Column(name = "category_id")
    var categoryId: Long? = null,
    // 논리 삭제 플래그 — 물리 삭제 시 user_product 참조가 고아가 되므로 소프트 딜리트 사용
    @Column(nullable = false)
    var deleted: Boolean = false,
    @Column(name = "created_at", nullable = false)
    var createdAt: LocalDateTime = LocalDateTime.now(ZoneOffset.UTC),
    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime = LocalDateTime.now(ZoneOffset.UTC),
) {
    // JPA @PreUpdate 훅으로 updated_at 을 자동 갱신 (애플리케이션 코드에서 직접 설정 불필요)
    @PreUpdate
    fun onUpdate() {
        updatedAt = LocalDateTime.now(ZoneOffset.UTC)
    }
}
