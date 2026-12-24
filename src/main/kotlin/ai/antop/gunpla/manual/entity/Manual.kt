package ai.antop.gunpla.manual.entity

import com.github.f4b6a3.ulid.UlidCreator
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.LocalDateTime

// 건담프라 메뉴얼 — PDF 파일 1개와 기본 정보. 썸네일 파일명은 PDF 파일명과 페이지 번호로 유도하므로 따로 저장하지 않는다
@Entity
@Table(name = "manual")
class Manual(
    // PK 는 AUTOINCREMENT 대신 ULID — 객체를 만들 때 바로 발급한다
    @Id
    var id: String = UlidCreator.getMonotonicUlid().toString(),
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var grade: ManualGrade,
    // 형식번호 (예: RX-78-2)
    @Column(name = "model_number", nullable = false)
    var modelNumber: String,
    // 제품명 (예: 1/144 RX-78-2 건담)
    @Column(name = "product_name", nullable = false)
    var productName: String,
    // 업로드 디렉터리(app.manual.upload-dir) 기준 PDF 파일명
    @Column(name = "pdf_path", nullable = false)
    var pdfPath: String,
    // PDF 페이지 수 — 썸네일 파일 경로를 유도하는 데 사용한다
    @Column(name = "page_count", nullable = false)
    var pageCount: Int = 0,
    // PDF 파일 크기(바이트) — PDF 가 저장되거나 페이지 삭제로 다시 쓰인 뒤 갱신한다
    @Column(name = "file_size", nullable = false)
    var fileSize: Long = 0,
    // 외부 링크 (선택, https:// 로 시작) — Shorty 짧은 URL 로 저장한다
    @Column
    var link: String? = null,
    // 공개 여부
    @Column(nullable = false)
    var published: Boolean = false,
    // PDF·썸네일 파일 버전 — 파일 내용이 실제로 바뀔 때만 증가시켜 브라우저 캐시를 무효화한다
    @Column(name = "resource_version", nullable = false)
    var resourceVersion: Int = 0,
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime = LocalDateTime.now(),
    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime = LocalDateTime.now(),
) {
    @PreUpdate
    fun onUpdate() {
        updatedAt = LocalDateTime.now()
    }
}
