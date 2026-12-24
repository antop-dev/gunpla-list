package ai.antop.gunpla.manual.dto

import ai.antop.gunpla.manual.entity.ManualGrade
import java.time.LocalDateTime

// 메뉴얼 목록 조회 응답
data class ManualSummaryDto(
    val id: String,
    val grade: ManualGrade,
    val modelNumber: String,
    val productName: String,
    val pageCount: Int = 0,
    val fileSize: Long = 0,
    val link: String? = null,
    val published: Boolean = false,
    // PDF·썸네일 URL 의 브라우저 캐시 무효화용 버전
    val resourceVersion: Int = 0,
    val createdAt: LocalDateTime,
    val updatedAt: LocalDateTime,
)
