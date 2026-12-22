package com.digniche.muntum.program.service;

import com.digniche.muntum.global.PageResponse;
import com.digniche.muntum.global.exception.BusinessException;
import com.digniche.muntum.global.exception.ErrorCode;
import com.digniche.muntum.keyword.repository.KeywordRepository;
import com.digniche.muntum.program.dto.response.ProgramCardResponse;
import com.digniche.muntum.program.entity.Program;
import com.digniche.muntum.program.entity.ProgramStatus;
import com.digniche.muntum.program.repository.ProgramRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProgramQueryServiceKeywordProgramsTest {

    @Mock private ProgramRepository programRepository;
    @Mock private KeywordRepository keywordRepository;
    @Mock private ProgramService programService;

    @InjectMocks private ProgramQueryService programQueryService;

    private final UUID keywordId = UUID.randomUUID();

    @Test
    void 없는_키워드면_KEYWORD_NOT_FOUND를_던지고_프로그램을_조회하지_않는다() {
        when(keywordRepository.existsById(keywordId)).thenReturn(false);

        assertThatThrownBy(() -> programQueryService.getProgramsByKeyword(keywordId, PageRequest.of(0, 20)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.KEYWORD_NOT_FOUND);
        verify(programRepository, never()).findProgramsByKeywordId(any(), any(), any());
    }

    @Test
    void 운영_중_숨김_종료_상태를_넘긴다() {
        stubEmptyPage();

        programQueryService.getProgramsByKeyword(keywordId, PageRequest.of(0, 20));

        verify(programRepository).findProgramsByKeywordId(
                eq(keywordId),
                eq(List.of(ProgramStatus.ACTIVE, ProgramStatus.HIDDEN, ProgramStatus.ENDED)),
                any());
    }

    @Test
    void 요청의_정렬을_무시하고_페이지_번호와_크기만_넘긴다() {
        stubEmptyPage();

        programQueryService.getProgramsByKeyword(keywordId, PageRequest.of(2, 5, Sort.by("title")));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(programRepository).findProgramsByKeywordId(any(), any(), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(captor.getValue().getPageSize()).isEqualTo(5);
        assertThat(captor.getValue().getSort().isUnsorted()).isTrue();
    }

    @Test
    void 연결된_프로그램이_없으면_빈_페이지를_준다() {
        stubEmptyPage();

        PageResponse<ProgramCardResponse> response =
                programQueryService.getProgramsByKeyword(keywordId, PageRequest.of(0, 20));

        assertThat(response.content()).isEmpty();
        assertThat(response.totalElements()).isZero();
    }

    @Test
    void 삭제_판단용_목록은_조회_API와_같은_운영_중_숨김_종료_상태를_넘기고_카드로_바꾼다() {
        List<Program> programs = List.of();
        when(programRepository.findProgramsLeftWithoutActiveKeyword(any(), any())).thenReturn(programs);
        when(programService.toCardResponseList(programs)).thenReturn(List.of());

        List<ProgramCardResponse> response = programQueryService.getProgramsOnlyLinkedTo(keywordId);

        verify(programRepository).findProgramsLeftWithoutActiveKeyword(
                keywordId, List.of(ProgramStatus.ACTIVE, ProgramStatus.HIDDEN, ProgramStatus.ENDED));
        assertThat(response).isEmpty();
    }

    private void stubEmptyPage() {
        Page<Program> empty = Page.empty();
        Page<ProgramCardResponse> emptyCards = Page.empty();
        when(keywordRepository.existsById(keywordId)).thenReturn(true);
        when(programRepository.findProgramsByKeywordId(any(), any(), any())).thenReturn(empty);
        when(programService.toCardResponsePage(empty)).thenReturn(emptyCards);
    }
}
