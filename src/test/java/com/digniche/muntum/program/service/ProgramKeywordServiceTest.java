package com.digniche.muntum.program.service;

import com.digniche.muntum.global.exception.BusinessException;
import com.digniche.muntum.global.exception.ErrorCode;
import com.digniche.muntum.keyword.entity.Keyword;
import com.digniche.muntum.keyword.repository.KeywordRepository;
import com.digniche.muntum.keyword.repository.ProgramKeywordRepository;
import com.digniche.muntum.program.entity.Program;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 프로그램 등록·수정 시 키워드 필수 규칙
 * - 키워드는 1~3개. null·빈 목록이면 PROGRAM_KEYWORD_REQUIRED
 */
@ExtendWith(MockitoExtension.class)
class ProgramKeywordServiceTest {

    @Mock private KeywordRepository keywordRepository;

    @Mock private ProgramKeywordRepository programKeywordRepository;

    @InjectMocks private ProgramKeywordService programKeywordService;

    @Test
    void 키워드가_null이면_PROGRAM_KEYWORD_REQUIRED() {
        assertThatThrownBy(() -> programKeywordService.validateAndGetKeywords(null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PROGRAM_KEYWORD_REQUIRED);

        verifyNoInteractions(keywordRepository);
    }

    @Test
    void 키워드가_빈_목록이면_PROGRAM_KEYWORD_REQUIRED() {
        assertThatThrownBy(() -> programKeywordService.validateAndGetKeywords(List.of()))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PROGRAM_KEYWORD_REQUIRED);

        verifyNoInteractions(keywordRepository);
    }

    @Test
    void 활성_키워드_1개_이상이면_키워드를_돌려준다() {
        List<Keyword> found = List.of(mock(Keyword.class), mock(Keyword.class));
        when(keywordRepository.findAllByNameInAndActiveTrue(List.of("전시", "야간개장"))).thenReturn(found);

        List<Keyword> result = programKeywordService.validateAndGetKeywords(List.of("전시", "야간개장"));

        assertThat(result).isEqualTo(found);
    }

    @Test
    void 수정에서_빈_목록으로_모두_지우려고_하면_기존_키워드를_지우지_않고_막는다() {
        Program program = mock(Program.class);

        assertThatThrownBy(() -> programKeywordService.replaceKeywords(program, List.of()))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PROGRAM_KEYWORD_REQUIRED);

        verify(programKeywordRepository, never()).deleteAllByProgramId(any(UUID.class));
        verify(programKeywordRepository, never()).saveAll(any());
    }
}
