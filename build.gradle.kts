plugins {
    kotlin("jvm") version "2.3.21"
    kotlin("plugin.spring") version "2.3.21"
    id("org.springframework.boot") version "4.1.0"
    id("io.spring.dependency-management") version "1.1.7"
    kotlin("plugin.jpa") version "2.3.21"
    id("org.jlleitschuh.gradle.ktlint") version "12.1.2"
    kotlin("kapt") version "2.3.21"
}

ktlint {
    version.set("1.5.0")
}

group = "ai.antop"
version = "0.0.1-SNAPSHOT"
description = "gunpla-list"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()
}

// Spring Cloud 릴리즈 트레인 — OpenFeign(선언적 HTTP 클라이언트) 버전 관리용
extra["springCloudVersion"] = "2025.1.2"

dependencyManagement {
    imports {
        mavenBom("org.springframework.cloud:spring-cloud-dependencies:${property("springCloudVersion")}")
    }
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-aspectj")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-mail")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-client")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.cloud:spring-cloud-starter-openfeign")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("org.thymeleaf.extras:thymeleaf-extras-springsecurity6")
    implementation("tools.jackson.module:jackson-module-kotlin")
    implementation("com.twelvemonkeys.imageio:imageio-webp:3.12.0")
    implementation("org.imgscalr:imgscalr-lib:4.2")
    // 어드민 로그인 캡챠 — 더하기 문제 이미지 (javax 서블릿 API 는 쓰지 않으므로 제외)
    implementation("com.pig4cloud.plugin:captcha-core:2.2.5") { exclude(group = "javax.servlet", module = "javax.servlet-api") }
    // 메뉴얼 조회 캐시
    implementation("org.springframework.boot:spring-boot-starter-cache")
    implementation("com.github.ben-manes.caffeine:caffeine")
    // 메뉴얼 PDF 처리 (썸네일 렌더링·페이지 삭제·병합) 와 PDF 안의 JPEG2000 이미지 디코딩
    implementation("org.apache.pdfbox:pdfbox:3.0.3") { exclude(group = "commons-logging", module = "commons-logging") }
    implementation("com.github.jai-imageio:jai-imageio-jpeg2000:1.3.0")
    // 데칼 번호·색상 AI 인식 (OpenAI GPT-4o mini)
    implementation("com.openai:openai-java:5.12.1")
    // 데칼 번호·위치 인식 ONNX 모델 추론
    implementation("com.microsoft.onnxruntime:onnxruntime:1.20.0")
    // 메뉴얼 RSS / Atom 피드
    implementation("com.rometools:rome:2.1.0")
    implementation("io.github.oshai:kotlin-logging-jvm:7.0.3")
    // 반다이 하비 사이트 누락 제품 스크래핑용 HTML 파서
    implementation("org.jsoup:jsoup:1.23.2")
    // 바리에이션 구성도 테이블 PK — 시간순 정렬되는 ULID 문자열
    implementation("com.github.f4b6a3:ulid-creator:5.2.3")
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    runtimeOnly("org.xerial:sqlite-jdbc")
    runtimeOnly("org.hibernate.orm:hibernate-community-dialects")
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
    kapt("org.springframework.boot:spring-boot-configuration-processor")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation(kotlin("test"))
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
    }
}

allOpen {
    annotation("jakarta.persistence.Entity")
    annotation("jakarta.persistence.MappedSuperclass")
    annotation("jakarta.persistence.Embeddable")
}

tasks.withType<Test> {
    useJUnitPlatform()
}
