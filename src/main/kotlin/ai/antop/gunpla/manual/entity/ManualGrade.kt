package ai.antop.gunpla.manual.entity

// 메뉴얼 등급 (EG·SD·HG·RE·RG·MG·MGEX·MGSD·PG·풀 메카닉스·무등급)
enum class ManualGrade {
    EG,
    SD,
    HG,
    RE,
    RG,
    MG,
    MGEX,
    MGSD,
    PG,
    FM,
    OTHER,
    ;

    // 피드·PDF 파일명처럼 한국어로 고정된 곳에 보여줄 등급명
    val label: String
        get() =
            when (this) {
                FM -> "풀 메카닉스"
                OTHER -> "무등급"
                else -> name
            }
}
