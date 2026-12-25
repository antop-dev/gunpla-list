package ai.antop.gunpla.manual.service

import ai.antop.gunpla.common.config.AppProperties
import ai.antop.gunpla.common.exception.NotFoundException
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.PDFRenderer
import org.slf4j.LoggerFactory
import org.springframework.core.io.FileSystemResource
import org.springframework.core.io.Resource
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import javax.imageio.ImageIO

// 메뉴얼 페이지 썸네일 생성·조회·삭제
// 썸네일 파일명은 "{PDF파일명}.{페이지2자리}.png" 규칙으로 유도하므로 DB 에 경로를 보관하지 않는다
@Service
class ThumbnailService(
    private val manualService: ManualService,
    private val appProperties: AppProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    private val uploadDir get() = appProperties.manual.uploadDir

    // PDF 각 페이지를 높이 68px PNG 로 렌더링하고 렌더링한 페이지 수를 반환
    fun renderThumbnailFiles(pdfPath: String): Int {
        val pdfFilePath = Paths.get(pdfPath)
        if (!Files.exists(pdfFilePath)) {
            log.warn("PDF 파일 없음, 썸네일 생성 건너뜀. path={}", pdfPath)
            return 0
        }
        val pdfFileName = pdfFilePath.fileName.toString()

        return Loader.loadPDF(pdfFilePath.toFile()).use { doc ->
            val totalPages = doc.numberOfPages
            log.info("썸네일 렌더링 시작. totalPages={}, pdf={}", totalPages, pdfPath)
            val renderer = PDFRenderer(doc).apply { isSubsamplingAllowed = true }
            (0 until totalPages).forEach { pageIndex ->
                val page = doc.getPage(pageIndex)
                // 페이지 회전(90/270)을 반영하면 렌더 이미지 높이는 cropBox.width 기준이므로 유효 높이로 scale 계산
                val effectiveHeight =
                    if (page.rotation == 90 || page.rotation == 270) page.cropBox.width else page.cropBox.height
                val scale = THUMB_HEIGHT.toFloat() / effectiveHeight
                val image = toRgb(renderer.renderImage(pageIndex, scale))
                val filePath = Paths.get(uploadDir, thumbnailFileName(pdfFileName, pageIndex + 1))
                Files.newOutputStream(filePath).use { ImageIO.write(image, "png", it) }
                log.info("썸네일 렌더링. page={}/{}, file={}", pageIndex + 1, totalPages, filePath.fileName)
            }
            totalPages
        }
    }

    // 특정 페이지 썸네일 리소스 — 페이지 범위를 벗어나거나 파일이 없으면 404
    @Transactional(readOnly = true)
    fun getThumbnailResource(
        manualId: String,
        pageNumber: Int,
    ): Resource {
        val manual = manualService.getManualEntity(manualId)
        if (pageNumber !in 1..manual.pageCount) {
            throw NotFoundException("존재하지 않는 페이지입니다")
        }
        val path = Paths.get(uploadDir, thumbnailFileName(manual.pdfPath, pageNumber))
        if (!Files.exists(path)) {
            throw NotFoundException("썸네일 파일이 없습니다")
        }
        return FileSystemResource(path)
    }

    // 메뉴얼의 썸네일 파일들을 디스크에서 삭제
    @Transactional(readOnly = true)
    fun deleteThumbnails(manualId: String) {
        val manual = manualService.getManualEntity(manualId)
        (1..manual.pageCount).forEach { pageNumber ->
            Files.deleteIfExists(Paths.get(uploadDir, thumbnailFileName(manual.pdfPath, pageNumber)))
        }
    }

    // 지정한 페이지들의 썸네일을 삭제하고 남은 썸네일 번호를 1부터 다시 매긴다
    // pageCount 는 삭제 전 페이지 수 — 새 번호는 항상 기존 번호 이하이므로 이름 충돌이 없다
    fun deletePageThumbnails(
        pdfFileName: String,
        pageCount: Int,
        pages: List<Int>,
    ) {
        val deleted = pages.toSet()
        deleted.forEach { pageNumber ->
            Files.deleteIfExists(Paths.get(uploadDir, thumbnailFileName(pdfFileName, pageNumber)))
        }
        var newPageNumber = 1
        (1..pageCount).filterNot { it in deleted }.forEach { oldPageNumber ->
            if (oldPageNumber != newPageNumber) {
                Files.move(
                    Paths.get(uploadDir, thumbnailFileName(pdfFileName, oldPageNumber)),
                    Paths.get(uploadDir, thumbnailFileName(pdfFileName, newPageNumber)),
                    StandardCopyOption.REPLACE_EXISTING,
                )
            }
            newPageNumber++
        }
    }

    // 예: "abc.pdf" 3페이지 -> "abc.03.png"
    private fun thumbnailFileName(
        pdfFileName: String,
        pageNumber: Int,
    ): String = "${pdfFileName.removeSuffix(".pdf")}.${pageNumber.toString().padStart(2, '0')}.png"

    // RGBA·회색조 등 비RGB 이미지를 TYPE_INT_RGB 로 변환 (PNG 저장 전)
    private fun toRgb(image: BufferedImage): BufferedImage {
        if (image.type == BufferedImage.TYPE_INT_RGB) {
            return image
        }
        val rgb = BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_RGB)
        val g = rgb.createGraphics()
        g.drawImage(image, 0, 0, null)
        g.dispose()
        return rgb
    }

    companion object {
        private const val THUMB_HEIGHT = 68
    }
}
