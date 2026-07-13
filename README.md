# Flowolf

Spring MVC, Thymeleaf, JPA, MyBatis, WebSocket을 사용한 협업 도구 토이 프로젝트입니다. 오래된 학습 코드를 복구한 뒤 Java 21과 Spring Boot 3.5로 마이그레이션하고, 저장소에 포함되어 있던 비밀값과 확인된 고위험 보안 코드를 제거했습니다.

## 현재 기술 스택

- Java 21
- Spring Boot 3.5.16
- Spring MVC, Thymeleaf, Spring Security 6
- Spring Data JPA, MyBatis 3
- MariaDB
- Gradle 8.14.5 Wrapper
- JUnit 5, Spring Security Test, H2(개발·테스트 전용)

## 주요 기능

- 일반 회원가입과 CSRF 보호 폼 로그인
- 프로젝트, 업무, 일정, 할 일, 투표, 게시글 관리
- 프로젝트 구성원과 채팅
- 파일 및 프로필 이미지 업로드

다음 기능은 안전하지 않거나 실제 연결이 끊어진 레거시 구현이어서 제거했습니다.

- 사용자 입력 IP로 외부 WebSocket에 연결하던 화상 채팅
- 저장소에 Gmail 계정과 비밀번호가 포함되어 있던 이메일 초대
- 호출되지 않으면서 동적 SQL/JPQL을 조립하던 검색 계층
- OAuth 자동 연결, 비인증 비밀번호 재설정, 이모티콘 반응 기능

## 요구사항

- JDK 21
- 운영 실행 시 MariaDB
- macOS/Linux: `./gradlew`
- Windows: `gradlew.bat`

별도의 시스템 Gradle 설치는 필요하지 않습니다.

## 환경 변수

저장소에 실제 비밀번호를 추가하지 마세요. 필요한 값은 환경 변수 또는 Git에서 제외된 로컬 설정으로 주입합니다.

| 변수 | 기본값 | 설명 |
| --- | --- | --- |
| `DB_URL` | `jdbc:mariadb://localhost:3306/flowolf?...` | MariaDB JDBC URL |
| `DB_USERNAME` | `flowolf` | DB 사용자 |
| `DB_PASSWORD` | 빈 값 | DB 비밀번호 |
| `JPA_DDL_AUTO` | `validate` | 운영 스키마 검증 방식 |
| `PROFILE_IMAGE_PATH` | `./data/profile-images/` | 프로필 이미지 저장 경로 |
| `UPLOAD_FILE_PATH` | `./data/uploads/` | 첨부파일 저장 경로 |
| `SERVER_PORT` | `8080` | HTTP 포트 |

TLS가 필요한 경우 `SERVER_SSL_ENABLED`, `SERVER_SSL_KEY_STORE`, `SERVER_SSL_KEY_STORE_PASSWORD`, `SERVER_SSL_KEY_ALIAS`를 외부 환경에서 설정합니다. 인증서와 키스토어는 저장소에 커밋하지 않습니다.

예제 변수 이름은 [`.env.example`](.env.example)에 있습니다. Spring Boot가 `.env`를 자동으로 읽지는 않으므로 셸, IDE 실행 설정 또는 비밀 관리 도구에서 주입해야 합니다.

## MariaDB 준비

로컬 MariaDB가 있는 경우 다음처럼 빈 데이터베이스와 전용 사용자를 준비합니다. 실제 비밀번호는 예시와 다르게 설정하세요.

```sql
CREATE DATABASE flowolf CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'flowolf'@'localhost' IDENTIFIED BY 'change-me';
GRANT ALL PRIVILEGES ON flowolf.* TO 'flowolf'@'localhost';
```

이 저장소에는 완전한 운영용 스키마 마이그레이션이 없습니다. 기존 스키마가 없다면 일회성 개발 환경에서만 `JPA_DDL_AUTO=update`를 사용할 수 있으며, 운영에서는 `validate`를 유지해야 합니다.

기존 MariaDB에 `todo_item`의 오래된 전역 유니크 인덱스가 있다면, 반복 담당자 할 일을 허용하기 전에 [수동 DDL](src/main/resources/db/migration-manual/V20260712__drop_todo_item_legacy_unique.sql)을 검토·백업한 뒤 적용하세요.

## 빌드와 테스트

테스트는 H2의 MariaDB 호환 모드를 사용하므로 MariaDB나 Docker가 필요하지 않습니다.

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)  # macOS 예시
./gradlew clean test
./gradlew bootJar
```

Windows에서는 Java 21이 `JAVA_HOME`에 설정된 상태에서 `gradlew.bat clean test`를 실행합니다.

## 실행

```bash
export DB_URL='jdbc:mariadb://localhost:3306/flowolf?serverTimezone=UTC&characterEncoding=UTF-8'
export DB_USERNAME='flowolf'
export DB_PASSWORD='your-local-password'
./gradlew bootRun
```

기본 주소는 `http://localhost:8080/login/view`입니다.

MariaDB를 준비하지 않은 개발·검증 환경에서는 아래처럼 H2를 메모리 모드로 실행할 수 있습니다. H2는 `developmentOnly` 의존성이므로 운영 패키지에는 포함되지 않습니다.

```bash
./gradlew bootRun --args='--spring.datasource.url=jdbc:h2:mem:flowolf;MODE=MariaDB;DB_CLOSE_DELAY=-1 --spring.datasource.username=sa --spring.datasource.password= --spring.datasource.driver-class-name=org.h2.Driver --spring.jpa.hibernate.ddl-auto=create-drop'
```

## 보안 관련 변경

- Spring Security 6의 `SecurityFilterChain` 방식으로 전환했습니다.
- OAuth 로그인은 외부 공급자 subject를 안전하게 연결할 스키마가 없어 제거했습니다.
- DB/TLS/메일 비밀값과 개발자 절대경로를 제거했습니다.
- MyBatis `${...}` 원시 SQL 치환과 문자열 조립 JPQL을 제거했습니다.
- 서버 응답을 HTML 문자열로 재조립하던 미사용 채팅 코드를 제거했습니다.
- 누락된 엔티티와 잘못된 입력은 내부 예외 내용을 노출하지 않는 Problem Detail 응답으로 변환합니다.
- 업로드 파일은 UUID 저장명·설정된 저장소 루트·실제 이미지 디코딩 및 픽셀 상한을 사용합니다.

## 검증 범위와 제한

- Java 21에서 컴파일, 테스트, `bootJar`를 검증합니다.
- 테스트 컨텍스트는 H2를 사용합니다.
- 실제 MariaDB 스키마, SMTP, 운영 TLS 인증서는 비밀값과 외부 서비스가 필요하므로 자동 검증 범위에 포함하지 않습니다.
- 이 프로젝트는 오래된 학습용 애플리케이션을 현대화한 결과물입니다. 공개 인터넷에 배포하기 전에는 전체 도메인별 권한 정책과 파일 업로드 정책을 추가로 점검해야 합니다.
- 이전 Git 이력에 노출된 자격 증명은 이 브랜치에서 복구되지 않습니다. 해당 자격 증명은 별도로 폐기·교체하고, 원격의 과거 참조 정리는 별도 승인 후 수행해야 합니다.
- 보안 강화 후 UUID가 아닌 과거 저장 파일명은 fail-closed로 읽히지 않습니다. 업그레이드 전 백업과 파일명 마이그레이션 계획을 준비하세요.
