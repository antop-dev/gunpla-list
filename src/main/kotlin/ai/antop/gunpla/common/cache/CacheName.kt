package ai.antop.gunpla.common.cache

object CacheName {
    // 메뉴얼 단건 조회 (데칼 포함) — key: manualId
    const val MANUAL = "gunpla:manual"

    // 메뉴얼 PDF 파일 리소스 — key: manualId
    const val MANUAL_RESOURCE = "gunpla:manual:resource"

    // 메뉴얼 페이지 썸네일 리소스 — key: "manualId:pageNumber"
    const val THUMBNAIL_RESOURCE = "gunpla:thumbnail:resource"
}
