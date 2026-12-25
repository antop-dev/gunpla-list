package ai.antop.gunpla.common.config

import org.springframework.boot.context.event.ApplicationEnvironmentPreparedEvent
import org.springframework.context.ApplicationListener
import java.nio.file.Files
import java.nio.file.Path

/**
 * SQLite 는 DB 파일은 만들어 주지만 상위 디렉터리는 만들지 않는다.
 * 새로 클론한 환경처럼 `./data` 가 없으면 SQLITE_CANTOPEN 으로 기동이 실패하므로,
 * DataSource/Flyway 가 뜨기 전(환경 준비 직후)에 `app.db-path` 의 상위 디렉터리를 미리 만든다.
 */
class DatabaseDirectoryInitializer : ApplicationListener<ApplicationEnvironmentPreparedEvent> {
    override fun onApplicationEvent(event: ApplicationEnvironmentPreparedEvent) {
        val dbPath = event.environment.getProperty("app.db-path")?.takeIf { it.isNotBlank() } ?: return
        // 인메모리 DB(:memory:) 나 URI 형식(file:...)은 경로로 다루지 않는다
        if (dbPath.startsWith(":") || dbPath.startsWith("file:")) return
        val parent = Path.of(dbPath).toAbsolutePath().parent ?: return
        Files.createDirectories(parent)
    }
}
