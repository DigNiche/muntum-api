package com.digniche.muntum.program.repository;

import com.digniche.muntum.keyword.entity.Keyword;
import com.digniche.muntum.keyword.entity.KeywordType;
import com.digniche.muntum.program.entity.Program;
import com.digniche.muntum.program.entity.ProgramKeyword;
import com.digniche.muntum.program.entity.ProgramStatus;
import com.digniche.muntum.program.entity.ProgramType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 키워드에 연결된 프로그램 목록 (관리자 키워드 관리 화면)
 * - 삭제되지 않았고 넘긴 상태(운영 중·숨김·종료)인 프로그램만, 등록일 최신순
 * - 실제 MySQL 컨테이너에 Flyway 마이그레이션을 적용한 뒤 저장소 쿼리를 실행
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("test")
@Import(ProgramRepositoryKeywordProgramsTest.TestAuditConfig.class)
class ProgramRepositoryKeywordProgramsTest {

    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0.45")
            .withCommand("--character-set-server=utf8mb4",
                    "--collation-server=utf8mb4_general_ci")
            .withEnv("TZ", "Asia/Seoul");

    // created_by NOT NULL을 채우기 위한 테스트용 감사(Audit) 설정 (@DataJpaTest는 운영용 AuditConfig를 불러오지 않음)
    @TestConfiguration
    @EnableJpaAuditing(auditorAwareRef = "testAuditorAware")
    static class TestAuditConfig {
        @Bean
        AuditorAware<UUID> testAuditorAware() {
            UUID auditor = UUID.randomUUID();
            return () -> Optional.of(auditor);
        }
    }

    private static final List<ProgramStatus> MANAGER_VIEWABLE =
            List.of(ProgramStatus.ACTIVE, ProgramStatus.HIDDEN, ProgramStatus.ENDED);

    @Autowired
    ProgramRepository programRepository;

    @Autowired
    TestEntityManager em;

    private UUID keywordId;
    private UUID emptyKeywordId;

    @BeforeEach
    void setUp() {
        Keyword keyword = persistKeyword("연결조회 키워드");
        Keyword otherKeyword = persistKeyword("연결조회 다른 키워드");
        keywordId = keyword.getId();
        emptyKeywordId = persistKeyword("연결조회 빈 키워드").getId();

        // 등록일: 운영 중 < 숨김 < 종료 순으로 최근 (최신순이면 종료 → 숨김 → 운영 중)
        save("연결조회 운영 중", ProgramStatus.ACTIVE, false, LocalDateTime.of(2026, 12, 1, 10, 0), keyword);
        save("연결조회 숨김", ProgramStatus.HIDDEN, false, LocalDateTime.of(2026, 12, 2, 10, 0), keyword);
        save("연결조회 종료", ProgramStatus.ENDED, false, LocalDateTime.of(2026, 12, 3, 10, 0), keyword, otherKeyword);

        // 나오면 안 되는 프로그램
        save("연결조회 삭제됨(상태는 운영 중)", ProgramStatus.ACTIVE, true, LocalDateTime.of(2026, 12, 4, 10, 0), keyword);
        save("연결조회 DELETED 상태", ProgramStatus.DELETED, false, LocalDateTime.of(2026, 12, 5, 10, 0), keyword);
        save("연결조회 다른 키워드만", ProgramStatus.ACTIVE, false, LocalDateTime.of(2026, 12, 6, 10, 0), otherKeyword);

        em.flush();
        em.clear();
    }

    @Test
    void 키워드에_연결된_운영_중_숨김_종료_프로그램을_등록일_최신순으로_준다() {
        Page<Program> page = programRepository.findProgramsByKeywordId(
                keywordId, MANAGER_VIEWABLE, PageRequest.of(0, 20));

        assertThat(titles(page)).containsExactly("연결조회 종료", "연결조회 숨김", "연결조회 운영 중");
        assertThat(page.getTotalElements()).isEqualTo(3);
    }

    @Test
    void 삭제된_프로그램은_상태가_운영_중이어도_빠진다() {
        Page<Program> page = programRepository.findProgramsByKeywordId(
                keywordId, MANAGER_VIEWABLE, PageRequest.of(0, 20));

        assertThat(titles(page)).doesNotContain("연결조회 삭제됨(상태는 운영 중)", "연결조회 DELETED 상태");
    }

    @Test
    void 다른_키워드에만_연결된_프로그램은_빠진다() {
        Page<Program> page = programRepository.findProgramsByKeywordId(
                keywordId, MANAGER_VIEWABLE, PageRequest.of(0, 20));

        assertThat(titles(page)).doesNotContain("연결조회 다른 키워드만");
    }

    @Test
    void 페이지를_나눠도_총_개수는_전체_개수다() {
        Page<Program> first = programRepository.findProgramsByKeywordId(
                keywordId, MANAGER_VIEWABLE, PageRequest.of(0, 2));
        Page<Program> second = programRepository.findProgramsByKeywordId(
                keywordId, MANAGER_VIEWABLE, PageRequest.of(1, 2));

        assertThat(titles(first)).containsExactly("연결조회 종료", "연결조회 숨김");
        assertThat(titles(second)).containsExactly("연결조회 운영 중");
        assertThat(first.getTotalElements()).isEqualTo(3);
        assertThat(first.getTotalPages()).isEqualTo(2);
    }

    @Test
    void 연결된_프로그램이_없으면_빈_페이지다() {
        Page<Program> page = programRepository.findProgramsByKeywordId(
                emptyKeywordId, MANAGER_VIEWABLE, PageRequest.of(0, 20));

        assertThat(page.getContent()).isEmpty();
        assertThat(page.getTotalElements()).isZero();
    }

    private List<String> titles(Page<Program> page) {
        return page.getContent().stream().map(Program::getTitle).toList();
    }

    private Keyword persistKeyword(String name) {
        return em.persist(Keyword.builder()
                .name(name)
                .type(KeywordType.THEME)
                .build());
    }

    private void save(String title, ProgramStatus status, boolean deleted, LocalDateTime createdAt, Keyword... keywords) {
        Program program = Program.builder()
                .title(title)
                .programType(ProgramType.EXHIBITION)
                .description(title + " 소개")
                .free(true)
                .venueName("테스트 장소")
                .address("서울시 테스트구")
                .latitude(new BigDecimal("37.5"))
                .longitude(new BigDecimal("127.0"))
                .build();
        program.updateStatus(status);
        if (deleted) {
            program.softDelete(UUID.randomUUID());
        }
        em.persist(program);
        for (Keyword keyword : keywords) {
            em.persist(ProgramKeyword.builder()
                    .program(program)
                    .keyword(keyword)
                    .build());
        }
        em.flush();

        // 감사(Audit)가 채운 등록일을 정렬 확인용 값으로 덮어쓴다
        em.getEntityManager()
                .createNativeQuery("UPDATE programs SET created_at = :createdAt WHERE title = :title")
                .setParameter("createdAt", createdAt)
                .setParameter("title", title)
                .executeUpdate();
    }
}
