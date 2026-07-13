# Spring Boot 3.5 Migration Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Migrate the recovered collaboration application to Java 21 and Spring Boot 3.5, remove committed secrets and obsolete code, and close the identified authorization, query-injection, and XSS risks.

**Architecture:** Preserve the existing Thymeleaf, Spring MVC, JPA, MyBatis, MariaDB, and WebSocket application boundaries while upgrading framework APIs in place. Security decisions move to authenticated server-side identities and allowlisted query fields; local secrets and TLS material leave Git history going forward and are represented only by environment-variable placeholders.

**Tech Stack:** Java 21, Spring Boot 3.5.x, Spring Security 6, Spring Data JPA, MyBatis Spring Boot Starter 3.x, Thymeleaf, MariaDB, Gradle Wrapper, JUnit 5, Spring Security Test

## Global Constraints

- Target Java 21 and the latest compatible Spring Boot 3.5 patch release.
- Keep MariaDB, Thymeleaf, Spring MVC, JPA, MyBatis, and WebSocket; do not redesign the UI or database schema.
- Never commit database, OAuth, mail, TLS, or filesystem secrets.
- Remove confirmed IDOR, SQL/JPQL injection, and stored/DOM XSS paths before publishing.
- Delete code only after proving it is unreferenced or replacing it with a safe implementation.
- Use constructor injection and current Spring Boot 3/Spring Security 6 conventions.
- Validate with `clean test`, `bootJar`, static security scans, JavaScript syntax checks, and a local smoke start.

---

### Task 1: Build Baseline and Secret Removal

**Files:**
- Modify: `build.gradle`
- Modify: `gradle/wrapper/gradle-wrapper.properties`
- Modify: `.gitignore`
- Modify: `src/main/resources/application.properties`
- Create: `src/test/resources/application-test.properties`
- Delete: `dev-keystore.p12`
- Delete: `devtrust.p12`
- Delete: `dev.cer`

**Interfaces:**
- Consumes: recovered Spring Boot 2.6/Java 11 project.
- Produces: Java 21/Spring Boot 3.5 build with environment-backed configuration and no repository TLS material.

- [ ] **Step 1: Pin the supported runtime and managed dependencies**

  Replace the build plugins and Java configuration with Spring Boot 3.5.x, dependency-management 1.1.x, and `java.toolchain.languageVersion = JavaLanguageVersion.of(21)`. Keep only Boot starters plus compatible MyBatis, MariaDB, Lombok, JSTL, Commons IO, and test dependencies. Remove Log4j 1.2, direct Spring 4 WebSocket, direct Javax Mail/Servlet, old `org.json`, duplicate JSTL, Java8Time extras, Jasper unless JSP files prove it is used, and p6spy unless a current development-only use is found.

- [ ] **Step 2: Externalize configuration**

  Use placeholders such as `${DB_URL:jdbc:mariadb://localhost:3306/flowolf}`, `${DB_USERNAME:flowolf}`, `${DB_PASSWORD:}`, `${PROFILE_IMAGE_PATH:./data/profile-images}`, and `${UPLOAD_FILE_PATH:./data/uploads}`. Disable SSL by default; document optional server SSL environment variables instead of storing passwords or files.

- [ ] **Step 3: Add an isolated test profile**

  Configure an in-memory database only for tests if the domain mappings support it; otherwise use repository and security slice tests that do not require MariaDB. Set `spring.jpa.hibernate.ddl-auto=create-drop` only in the test profile and disable OAuth client auto-configuration when client registrations are absent.

- [ ] **Step 4: Upgrade the wrapper and verify dependency resolution**

  Run: `./gradlew wrapper --gradle-version <Java-21-compatible-version>`

  Run: `./gradlew dependencies --configuration runtimeClasspath`

  Expected: exit 0 and no Log4j 1.x, Spring Framework 4.x, or `javax.servlet` runtime dependency.

- [ ] **Step 5: Commit**

  ```bash
  git add build.gradle gradle/wrapper gradlew gradlew.bat .gitignore src/main/resources/application.properties src/test/resources/application-test.properties
  git add -u dev-keystore.p12 devtrust.p12 dev.cer
  git commit -m "Java 21과 Spring Boot 3.5 빌드 기반 전환"
  ```

### Task 2: Jakarta and Spring Security 6 Migration

**Files:**
- Modify: every Java file importing `javax.persistence`, `javax.validation`, `javax.servlet`, or `javax.annotation`
- Modify: `src/main/java/kr/or/dev/config/SecurityConfig.java`
- Modify: `src/main/java/kr/or/dev/config/LoginSuccessHandler.java`
- Modify: `src/main/java/kr/or/dev/config/auth/UserDetailsServiceImpl.java`
- Modify: `src/main/java/kr/or/dev/config/oauth/Oauth2DetailsService.java`
- Test: `src/test/java/kr/or/dev/config/SecurityConfigTest.java`
- Test: `src/test/java/kr/or/dev/config/oauth/Oauth2DetailsServiceTest.java`

**Interfaces:**
- Consumes: Java 21/Spring Boot 3.5 build from Task 1.
- Produces: `SecurityFilterChain`, `PasswordEncoder`, and `AuthenticationManager` beans compatible with Spring Security 6; reliable first-login OAuth behavior.

- [ ] **Step 1: Add failing security tests**

  Verify `/login/view` and static assets are public, an application route redirects anonymous users, and `/adm/**` rejects non-admin users. In the OAuth test, mock `MemberRepository.findByMemId(email)` as `Optional.empty()` and assert that a new member is saved and returned without `NoSuchElementException`.

- [ ] **Step 2: Run tests to establish failures**

  Run: `./gradlew test --tests '*SecurityConfigTest' --tests '*Oauth2DetailsServiceTest'`

  Expected: compilation or behavior failure against the legacy APIs.

- [ ] **Step 3: Convert Javax imports and security configuration**

  Replace applicable `javax.*` imports with `jakarta.*`. Implement beans with signatures equivalent to:

  ```java
  @Bean
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception

  @Bean
  PasswordEncoder passwordEncoder()

  @Bean
  AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception
  ```

  Use `requestMatchers`, `authorizeHttpRequests`, explicit form/OAuth login configuration, and a narrowly justified CSRF policy. Do not instantiate `LoginSuccessHandler` or `BCryptPasswordEncoder` inside business methods.

- [ ] **Step 4: Fix OAuth identity parsing and first-login flow**

  Extract Kakao and Google fields with checked map access, reject unsupported providers or missing email, and use `memberRepository.findByMemId(email).orElseGet(() -> memberRepository.save(...))`. Store only a classpath-relative default profile image name, never an absolute developer path.

- [ ] **Step 5: Verify and commit**

  Run: `./gradlew test --tests '*SecurityConfigTest' --tests '*Oauth2DetailsServiceTest'`

  Expected: PASS.

  ```bash
  git add src/main/java src/test/java/kr/or/dev/config
  git commit -m "Spring Security 6와 Jakarta API로 전환"
  ```

### Task 3: Safe Search Queries

**Files:**
- Modify: `src/main/java/kr/or/dev/repository/PostSearch.java`
- Modify: `src/main/java/kr/or/dev/repository/custom/BasicRepositoryCustomImpl.java`
- Modify: `src/main/java/kr/or/dev/repository/custom/FilesRepositoryCustomImpl.java`
- Modify: `src/main/java/kr/or/dev/repository/custom/PostRepositoryCustomImpl.java`
- Modify: mapper repository interfaces receiving `searchField`
- Modify: all mapper XML files containing `${searchField}`
- Test: `src/test/java/kr/or/dev/repository/custom/PostRepositoryCustomImplTest.java`
- Test: `src/test/java/kr/or/dev/repository/mapper/SearchMapperSafetyTest.java`

**Interfaces:**
- Consumes: existing search DTOs and paging arguments.
- Produces: allowlisted search enum/field mapping and parameter-bound SQL/JPQL with no user-controlled syntax interpolation.

- [ ] **Step 1: Add failing search safety tests**

  Test each supported field and an invalid field. The invalid value must fail before mapper execution. Test post search with `PostSearch.searchData` and assert the query uses alias `p` and binds the search string rather than `PostStatus`.

- [ ] **Step 2: Replace dynamic syntax with fixed branches**

  Map external field names to a closed enum. In MyBatis use `<choose><when test="searchField == 'TITLE'">post_title LIKE CONCAT('%', #{searchData}, '%')</when>...</choose>` or equivalent fixed column branches. Never use `${...}`. In JPA choose one fixed JPQL/Criteria path per enum member and bind `:searchData`.

- [ ] **Step 3: Verify no unsafe patterns remain**

  Run: `rg -n '\$\{[^}]+\}' src/main/resources/mybatis src/main/java/kr/or/dev/repository`

  Expected: no SQL/JPQL identifier interpolation hits.

  Run: `./gradlew test --tests '*PostRepositoryCustomImplTest' --tests '*SearchMapperSafetyTest'`

  Expected: PASS.

- [ ] **Step 4: Commit**

  ```bash
  git add src/main/java/kr/or/dev/repository src/main/resources/mybatis src/test/java/kr/or/dev/repository
  git commit -m "검색 쿼리의 동적 문자열 주입 제거"
  ```

### Task 4: FaceChat Authorization and Trusted Endpoint

**Files:**
- Modify: `src/main/java/kr/or/dev/controller/FaceChatController.java`
- Modify: `src/main/java/kr/or/dev/service/FaceChatService.java`
- Modify: relevant project/member repository interfaces
- Modify: `src/main/java/kr/or/dev/config/FaceChatWebSocketHandler.java`
- Modify: `src/main/java/kr/or/dev/config/WebSocketConfig.java`
- Modify: `src/main/resources/templates/faceChat/faceChat.html`
- Modify: `src/main/resources/templates/faceChat/faceChatRoom.html`
- Delete or merge: `src/main/resources/templates/faceChat/faceChatRoom2.html` after reference proof
- Test: `src/test/java/kr/or/dev/controller/FaceChatControllerTest.java`
- Test: `src/test/java/kr/or/dev/service/FaceChatServiceTest.java`

**Interfaces:**
- Consumes: authenticated `UserDetailsImpl`, project membership, and FaceChat membership.
- Produces: authorization-aware service methods that never trust caller-supplied current-user IDs or WebSocket hostnames.

- [ ] **Step 1: Add failing authorization tests**

  Cover anonymous access, authenticated non-project member, project member room creation, non-room-member view, owner/authorized deletion, and arbitrary `fc_no` deletion rejection. Verify the server ignores or rejects caller-supplied current-user identity and external `fc_ip`.

- [ ] **Step 2: Introduce explicit service contracts**

  Use signatures equivalent to:

  ```java
  FaceChat create(Long projectId, String partnerId, String currentMemberId);
  FaceChat getAuthorizedRoom(Long projectId, String currentMemberId);
  void deleteAuthorized(Long faceChatId, String currentMemberId);
  ```

  Resolve the current member from the authentication principal in the controller. Check project and room membership inside the transactional service before accessing or mutating the aggregate.

- [ ] **Step 3: Remove untrusted connection routing**

  Delete persisted/request-driven `fc_ip` use from controller and templates. Construct same-origin WebSocket URLs from `window.location.host` or a server-owned configuration property. Restrict allowed origins in `WebSocketConfig`.

- [ ] **Step 4: Verify and commit**

  Run: `./gradlew test --tests '*FaceChatControllerTest' --tests '*FaceChatServiceTest'`

  Expected: PASS for all allowed and denied cases.

  ```bash
  git add src/main/java/kr/or/dev/controller/FaceChatController.java src/main/java/kr/or/dev/service/FaceChatService.java src/main/java/kr/or/dev/config src/main/resources/templates/faceChat src/test/java/kr/or/dev/controller src/test/java/kr/or/dev/service
  git commit -m "화상 채팅 권한과 연결 경계 강화"
  ```

### Task 5: Browser XSS and Dead Asset Cleanup

**Files:**
- Modify: `src/main/resources/static/js/top_chat_drop_box.js`
- Delete or modify: `src/main/resources/static/js/project_right.js`
- Modify: templates loading removed or obsolete JavaScript/CDN assets
- Test: `src/test/java/kr/or/dev/security/StaticAssetSecurityTest.java`

**Interfaces:**
- Consumes: chat-list JSON response.
- Produces: DOM elements whose server-controlled strings are assigned only as text or validated attributes.

- [ ] **Step 1: Add a failing static security regression test**

  Read the changed asset sources and reject server values concatenated into `.html()` strings, inline template expressions inside static `.js`, `javascript:` URLs, and known obsolete CDN versions.

- [ ] **Step 2: Build chat rows with DOM APIs**

  Replace HTML string concatenation with `document.createElement`, `textContent`, `classList`, and safe `setAttribute` calls for numeric IDs and same-origin URLs. Replace static-file `${mem...}` expressions with values supplied through template `data-*` attributes or a JSON script block rendered by Thymeleaf.

- [ ] **Step 3: Remove proven dead files and update imports**

  Search templates and JavaScript loaders for `project_right.js` and duplicate face-chat templates. Delete only if no runtime route or include references them; otherwise fix syntax and data injection.

- [ ] **Step 4: Verify and commit**

  Run: `find src/main/resources/static/js -name '*.js' -print0 | xargs -0 -n1 node --check`

  Expected: every file exits 0.

  Run: `./gradlew test --tests '*StaticAssetSecurityTest'`

  Expected: PASS.

  ```bash
  git add -A src/main/resources/static/js src/main/resources/templates src/test/java/kr/or/dev/security
  git commit -m "채팅 화면 XSS 위험과 미사용 자원 정리"
  ```

### Task 6: Error Handling, Tests, and Documentation

**Files:**
- Create: `src/main/java/kr/or/dev/exception/ResourceNotFoundException.java`
- Create: `src/main/java/kr/or/dev/exception/ForbiddenOperationException.java`
- Create: `src/main/java/kr/or/dev/exception/GlobalExceptionHandler.java`
- Modify: controllers/services using unchecked `Optional.get()`
- Modify: `README.md`
- Modify: existing tests that require Spring Boot 3 conventions
- Test: `src/test/java/kr/or/dev/exception/GlobalExceptionHandlerTest.java`

**Interfaces:**
- Consumes: missing-resource, invalid-input, and forbidden-operation failures from migrated services.
- Produces: stable MVC/JSON error handling without stack traces, SQL text, or secret values.

- [ ] **Step 1: Add exception-handler tests**

  Assert 400 for invalid input, 403 for forbidden operations, 404 for missing resources, and a generic 500 response that does not expose exception messages. Preserve MVC redirect/error-view behavior where the endpoint returns HTML.

- [ ] **Step 2: Replace unsafe Optional access on changed paths**

  Use `orElseThrow(() -> new ResourceNotFoundException("<resource>"))` and centralize public error rendering. Do not expose database keys, queries, filesystem paths, or OAuth attributes in responses.

- [ ] **Step 3: Rewrite README for reproducible setup**

  Document Java 21, Wrapper commands, MariaDB prerequisites, environment variables, optional OAuth setup, build/test/run commands, removed TLS files, local data directories, and known external integrations not verified without operator credentials.

- [ ] **Step 4: Verify and commit**

  Run: `./gradlew test`

  Expected: PASS.

  ```bash
  git add src/main/java/kr/or/dev/exception src/main/java/kr/or/dev README.md src/test
  git commit -m "예외 처리와 실행 문서 보완"
  ```

### Task 7: Full Verification, Runtime QA, Review, and Publish

**Files:**
- Modify only files required by defects discovered during verification.

**Interfaces:**
- Consumes: completed migration branch.
- Produces: verified local commit set and matching remote branch.

- [ ] **Step 1: Run full build gates**

  Run: `./gradlew clean test bootJar`

  Expected: `BUILD SUCCESSFUL`.

  Run: `git diff --check agent/recover-complete-gradle-source...HEAD`

  Expected: no output.

- [ ] **Step 2: Run security and repository scans**

  Search tracked files for private keys, known credential assignments, absolute developer paths, `${...}` mapper interpolation, unsafe `.html()` data insertion, `javax.` imports, Log4j 1.x, and Spring Framework 4.x. Expected: no unapproved hits.

- [ ] **Step 3: Manually exercise the application**

  Start with the test/local profile and no real OAuth secrets. Use HTTP/browser checks for the public login page, anonymous protected-route redirect, invalid login, authenticated test route if fixtures exist, denied FaceChat access, and one safe search request. Inspect server logs and browser console for exceptions.

- [ ] **Step 4: Run review-work and debugging audit**

  Record at least three hypotheses with runtime evidence: framework startup/configuration failure, authorization bypass, and unsafe query/XSS regression. Resolve every blocking finding and rerun affected gates.

- [ ] **Step 5: Commit verification fixes and publish**

  ```bash
  git status --short
  git log --oneline agent/recover-complete-gradle-source..HEAD
  git push -u origin agent/migrate-spring-boot-3
  git ls-remote origin refs/heads/agent/migrate-spring-boot-3
  ```

  Expected: clean worktree and remote SHA exactly equal to local `HEAD`.

## Plan Self-Review

- Every design section maps to Tasks 1 through 7.
- Version floors, branch name, deletion rules, security invariants, test gates, runtime QA, and publish evidence are explicit.
- No placeholder implementation decisions remain; concrete choices are fixed at the task where repository evidence determines whether a referenced legacy asset is deleted or repaired.
- The plan deliberately excludes UI redesign, schema redesign, frontend replacement, whole-domain rewriting, and production deployment.
