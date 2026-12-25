package ai.antop.gunpla.manual.entity

import com.github.f4b6a3.ulid.UlidCreator
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table

// 데칼 번호로 사용된 일본어(히라가나·가타카나) 한 글자별 사용 횟수
@Entity
@Table(name = "japanese_char_usage")
class JapaneseCharUsage(
    // PK 는 AUTOINCREMENT 대신 ULID — 객체를 만들 때 바로 발급한다
    @Id
    var id: String = UlidCreator.getMonotonicUlid().toString(),
    @Column(nullable = false, unique = true)
    var character: String,
    @Column(nullable = false)
    var count: Int = 0,
)
