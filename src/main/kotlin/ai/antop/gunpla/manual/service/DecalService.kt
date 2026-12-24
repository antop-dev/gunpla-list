package ai.antop.gunpla.manual.service

import ai.antop.gunpla.common.exception.NotFoundException
import ai.antop.gunpla.manual.dto.DecalCreateRequestDto
import ai.antop.gunpla.manual.dto.DecalItemDto
import ai.antop.gunpla.manual.dto.DecalUpdateRequestDto
import ai.antop.gunpla.manual.entity.Decal
import ai.antop.gunpla.manual.entity.JapaneseCharUsage
import ai.antop.gunpla.manual.repository.DecalRepository
import ai.antop.gunpla.manual.repository.JapaneseCharUsageRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

// 데칼 CRUD — 일본어 한 글자 데칼 번호는 사용 횟수(japanese_char_usage)를 함께 갱신한다
@Service
class DecalService(
    private val decalRepository: DecalRepository,
    private val japaneseCharUsageRepository: JapaneseCharUsageRepository,
) {
    // 메뉴얼에 속한 데칼 목록 (데칼 번호 오름차순)
    @Transactional(readOnly = true)
    fun getDecalsByManualId(manualId: String): List<DecalItemDto> =
        decalRepository.findByManualIdOrderByDecalNumber(manualId).map { it.toDto() }

    // 데칼 여러 개 등록 — 하나라도 실패하면 모두 롤백된다
    @Transactional
    fun addDecals(
        manualId: String,
        requests: List<DecalCreateRequestDto>,
    ): List<DecalItemDto> =
        requests.map { request ->
            val decal =
                Decal(
                    manualId = manualId,
                    pageNumber = request.pageNumber,
                    decalNumber = request.decalNumber,
                    x = request.x,
                    y = request.y,
                    color = request.color,
                    shape = request.shape,
                )
            if (request.decalNumber.isJapanese()) {
                incrementCount(request.decalNumber)
            }
            decalRepository.save(decal).toDto()
        }

    // 데칼 여러 개 수정 (페이지·번호·색상·도형) — 없는 데칼이 있으면 404 로 모두 롤백된다
    @Transactional
    fun updateDecals(requests: List<DecalUpdateRequestDto>): List<DecalItemDto> =
        requests.map { request ->
            val decal = getDecalEntity(request.id)
            val oldNumber = decal.decalNumber
            val newNumber = request.decalNumber
            if (oldNumber != newNumber) {
                if (oldNumber.isJapanese()) {
                    decrementCount(oldNumber)
                }
                if (newNumber.isJapanese()) {
                    incrementCount(newNumber)
                }
            }
            decal.pageNumber = request.page
            decal.decalNumber = newNumber
            decal.color = request.color
            decal.shape = request.shape
            decal.toDto()
        }

    @Transactional
    fun deleteDecal(decalId: String) {
        val decal = getDecalEntity(decalId)
        if (decal.decalNumber.isJapanese()) {
            decrementCount(decal.decalNumber)
        }
        decalRepository.delete(decal)
    }

    // 메뉴얼에 속한 데칼 전체 삭제 (메뉴얼 삭제 시 호출)
    @Transactional
    fun deleteDecals(manualId: String) {
        decalRepository
            .findByManualIdOrderByDecalNumber(manualId)
            .filter { it.decalNumber.isJapanese() }
            .groupingBy { it.decalNumber }
            .eachCount()
            .forEach { (char, cnt) -> decrementCount(char, cnt) }
        decalRepository.deleteAllByManualIdQuery(manualId)
    }

    // 지정한 페이지들의 데칼을 삭제하고, 남은 데칼의 페이지 번호를 삭제된 페이지 수만큼 앞당긴다 (메뉴얼 페이지 삭제 시 호출)
    @Transactional
    fun deleteDecalsByPages(
        manualId: String,
        pages: List<Int>,
    ) {
        val deleted = pages.toSet()
        val (removed, remaining) =
            decalRepository
                .findByManualIdOrderByDecalNumber(manualId)
                .partition { it.pageNumber in deleted }
        removed
            .filter { it.decalNumber.isJapanese() }
            .groupingBy { it.decalNumber }
            .eachCount()
            .forEach { (char, cnt) -> decrementCount(char, cnt) }
        decalRepository.deleteAll(removed)
        remaining.forEach { decal ->
            decal.pageNumber -= deleted.count { it < decal.pageNumber }
        }
    }

    // 많이 사용된 일본어 문자 상위 20개 (사용 횟수 내림차순)
    @Transactional(readOnly = true)
    fun getJapaneseTop20(): List<String> =
        japaneseCharUsageRepository
            .findTop20ByCountGreaterThanOrderByCountDesc(0)
            .map { it.character }

    private fun getDecalEntity(decalId: String): Decal =
        decalRepository.findById(decalId).orElseThrow { NotFoundException("데칼을 찾을 수 없습니다: $decalId") }

    private fun incrementCount(character: String) {
        val usage = japaneseCharUsageRepository.findByCharacter(character) ?: JapaneseCharUsage(character = character)
        usage.count++
        japaneseCharUsageRepository.save(usage)
    }

    private fun decrementCount(
        character: String,
        by: Int = 1,
    ) {
        val usage = japaneseCharUsageRepository.findByCharacter(character) ?: return
        usage.count = maxOf(0, usage.count - by)
        japaneseCharUsageRepository.save(usage)
    }

    // 히라가나·가타카나 한 글자
    private fun String.isJapanese() = length == 1 && this[0].code in 0x3040..0x30FF

    private fun Decal.toDto() = DecalItemDto(id, pageNumber, decalNumber, x, y, color, shape)
}
