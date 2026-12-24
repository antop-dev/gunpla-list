package ai.antop.gunpla.product.dto

// 제품에 연결된 메뉴얼 — url 은 사용자 메뉴얼 뷰어 페이지 주소 (context-path 포함)
data class ProductManualDto(
    val id: String,
    val grade: String,
    val modelNumber: String,
    val productName: String,
    val published: Boolean,
    val url: String,
)
