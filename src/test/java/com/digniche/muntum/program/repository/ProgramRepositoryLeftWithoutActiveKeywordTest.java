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
 * 키워드를 지우면 활성 키워드가 하나도 남지 않는 프로그램 목록 (키워드 삭제 가능 여부 판단)
 * - 비활성 키워드는 키워드로 세지 않는다
 * - 삭제되지 않았고 넘긴 상태(운영 중·숨김·종료)인 프로그램만, 등록일 최신순
 * - 실제 MySQL 컨테이너에 Flyway 마이그레이션을 적용한 뒤 저장소 쿼리를 실행
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("test")
@Import(ProgramRepositoryLeftWithoutActiveKeywordTest.TestAuditConfig.class)
class ProgramRepositoryLeftWithoutActiveKeywordTest {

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

    private UUID targetId;
    private UUID safeTargetId;

    @BeforeEach
    void setUp() {
        Keyword target = persistKeyword("고아판단 지울 키워드", true);
        Keyword activeOther = persistKeyword("고아판단 활성 키워드", true);
        Keyword inactiveOther = persistKeyword("고아판단 비활성 키워드", false);
        Keyword inactiveOther2 = persistKeyword("고아판단 비활성 키워드2", false);
        targetId = target.getId();

        // 막아야 하는 프로그램 (등록일 최신순이면 종료 → 숨김 → 비활성만 남음 → 이 키워드만)
        save("고아판단 이 키워드만", ProgramStatus.ACTIVE, false, LocalDateTime.of(2026, 12, 1, 10, 0), target);
        save("고아판단 비활성 키워드만 남음", ProgramStatus.ACTIVE, false, LocalDateTime.of(2026, 12, 2, 10, 0), target, inactiveOther, inactiveOther2);
        save("고아판단 숨김", ProgramStatus.HIDDEN, false, LocalDateTime.of(2026, 12, 3, 10, 0), target);
        save("고아판단 종료", ProgramStatus.ENDED, false, LocalDateTime.of(2026, 12, 4, 10, 0), target);

        // 막지 않는 프로그램
        save("고아판단 활성 키워드 남음", ProgramStatus.ACTIVE, false, LocalDateTime.of(2026, 12, 5, 10, 0), target, activeOther);
        save("고아판단 활성+비활성 남음", ProgramStatus.ACTIVE, false, LocalDateTime.of(2026, 12, 6, 10, 0), target, activeOther, inactiveOther);
        save("고아판단 삭제됨", ProgramStatus.ACTIVE, true, LocalDateTime.of(2026, 12, 7, 10, 0), target);
        save("고아판단 DELETED 상태", ProgramStatus.DELETED, false, LocalDateTime.of(2026, 12, 8, 10, 0), target);
        save("고아판단 다른 키워드만", ProgramStatus.ACTIVE, false, LocalDateTime.of(2026, 12, 9, 10, 0), activeOther);

        // 모두 활성 키워드가 남는 키워드
        Keyword safeTarget = persistKeyword("고아판단 안전한 키워드", true);
        safeTargetId = safeTarget.getId();
        save("고아판단 안전 프로그램", ProgramStatus.ACTIVE, false, LocalDateTime.of(2026, 12, 10, 10, 0), safeTarget, activeOther);

        em.flush();
        em.clear();
    }

    @Test
    void 지우면_활성_키워드가_남지_않는_운영_중_숨김_종료_프로그램을_등록일_최신순으로_준다() {
        List<Program> programs = programRepository.findProgramsLeftWithoutActiveKeyword(targetId, MANAGER_VIEWABLE);

        assertThat(titles(programs)).containsExactly(
                "고아판단 종료", "고아판단 숨김", "고아판단 비활성 키워드만 남음", "고아판단 이 키워드만");
    }

    @Test
    void 비활성_키워드만_남는_프로그램도_막는다() {
        List<Program> programs = programRepository.findProgramsLeftWithoutActiveKeyword(targetId, MANAGER_VIEWABLE);

        assertThat(titles(programs)).contains("고아판단 비활성 키워드만 남음");
    }

    @Test
    void 활성_키워드가_하나라도_남는_프로그램은_빠진다() {
        List<Program> programs = programRepository.findProgramsLeftWithoutActiveKeyword(targetId, MANAGER_VIEWABLE);

        assertThat(titles(programs)).doesNotContain("고아판단 활성 키워드 남음", "고아판단 활성+비활성 남음");
    }

    @Test
    void 삭제된_프로그램과_다른_키워드만_가진_프로그램은_빠진다() {
        List<Program> programs = programRepository.findProgramsLeftWithoutActiveKeyword(targetId, MANAGER_VIEWABLE);

        assertThat(titles(programs)).doesNotContain("고아판단 삭제됨", "고아판단 DELETED 상태", "고아판단 다른 키워드만");
    }

    @Test
    void 모든_프로그램에_활성_키워드가_남으면_빈_목록이다() {
        List<Program> programs = programRepository.findProgramsLeftWithoutActiveKeyword(safeTargetId, MANAGER_VIEWABLE);

        assertThat(programs).isEmpty();
    }

    private List<String> titles(List<Program> programs) {
        return programs.stream().map(Program::getTitle).toList();
    }

    private Keyword persistKeyword(String name, boolean active) {
        Keyword keyword = Keyword.builder()
                .name(name)
                .type(KeywordType.THEME)
                .build();
        if (!active) {
            keyword.deactivate();
        }
        return em.persist(keyword);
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
