package ai.antop.gunpla.manual.entity

// 메뉴얼 등급 (EG·SD·HG·RE·RG·MG·MGEX·MGSD·PG·무등급)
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
    OTHER,
    ;

    // 피드·PDF 파일명처럼 한국어로 고정된 곳에 보여줄 등급명
    val label: String get() = if (this == OTHER) "무등급" else name
}
