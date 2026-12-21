package com.digniche.muntum.program.service;

import com.digniche.muntum.global.exception.BusinessException;
import com.digniche.muntum.global.exception.ErrorCode;
import com.digniche.muntum.program.dto.request.ProgramCreateRequest;
import com.digniche.muntum.program.entity.Program;
import com.digniche.muntum.program.entity.ProgramStatus;
import com.digniche.muntum.program.entity.ProgramType;
import com.digniche.muntum.program.repository.ProgramRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 프로그램 생성 공통 로직(등록·신규 프로그램 승인)의 이미지·키워드 선검증
 * - 검증 실패 시 지오코딩 호출·프로그램 저장·이미지 업로드 전에 종료되는지 확인
 * 프로그램 삭제·상태 변경의 DELETED 처리
 * - 삭제 시 status=DELETED, 상태 변경 API로는 DELETED를 넣을 수 없음
 */
@ExtendWith(MockitoExtension.class)
class ProgramServiceTest {

    @Mock private ProgramRepository programRepository;

    @Mock private ProgramImageService programImageService;

    @Mock private GeocodingService geocodingService;

    @Mock private ProgramKeywordService programKeywordService;

    @InjectMocks private ProgramService programService;

    @Test
    void 이미지_검증에_실패하면_지오코딩과_저장_없이_종료된다() {
        ProgramCreateRequest request = mock(ProgramCreateRequest.class);
        doThrow(new BusinessException(ErrorCode.PROGRAM_IMAGE_REQUIRED))
                .when(programImageService).validateImageFiles(null);

        assertThatThrownBy(() -> programService.createProgramWithAssets(request, null))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PROGRAM_IMAGE_REQUIRED);

        verifyNoInteractions(request, geocodingService, programRepository);
    }

    @Test
    void 키워드_없이_등록하면_지오코딩_저장_이미지_업로드_없이_종료된다() {
        ProgramCreateRequest request = mock(ProgramCreateRequest.class);
        when(request.keywordNames()).thenReturn(List.of());
        when(programKeywordService.validateAndGetKeywords(List.of()))
                .thenThrow(new BusinessException(ErrorCode.PROGRAM_KEYWORD_REQUIRED));

        assertThatThrownBy(() -> programService.createProgramWithAssets(request, List.of()))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.PROGRAM_KEYWORD_REQUIRED);

        verifyNoInteractions(geocodingService, programRepository);
        verify(programImageService, never()).uploadImages(any(), any());
        verify(programKeywordService, never()).saveKeywords(any(), any());
    }

    @Test
    void 프로그램을_삭제하면_상태가_DELETED가_되고_삭제_기록이_남는다() {
        UUID programId = UUID.randomUUID();
        UUID managerId = UUID.randomUUID();
        Program program = program();
        when(programRepository.findByIdAndDeletedAtIsNull(programId)).thenReturn(Optional.of(program));

        programService.deleteProgram(programId, managerId);

        assertThat(program.getStatus()).isEqualTo(ProgramStatus.DELETED);
        assertThat(program.getDeletedAt()).isNotNull();
        assertThat(program.getDeletedBy()).isEqualTo(managerId);
    }

    @Test
    void 상태_변경_API로_DELETED를_넣으면_RESTRICTED_STATUS_CHANGE로_막힌다() {
        UUID programId = UUID.randomUUID();

        assertThatThrownBy(() -> programService.updateProgramStatus(programId, ProgramStatus.DELETED))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.RESTRICTED_STATUS_CHANGE);

        verifyNoInteractions(programRepository);
    }

    @Test
    void 상태_변경_API로_DELETED_외의_상태는_그대로_바꿀_수_있다() {
        UUID programId = UUID.randomUUID();
        Program program = program();
        when(programRepository.findByIdAndDeletedAtIsNull(programId)).thenReturn(Optional.of(program));

        programService.updateProgramStatus(programId, ProgramStatus.HIDDEN);

        assertThat(program.getStatus()).isEqualTo(ProgramStatus.HIDDEN);
    }

    private Program program() {
        return Program.builder()
                .title("삭제 상태 테스트 프로그램")
                .programType(ProgramType.EXHIBITION)
                .description("삭제 상태 테스트")
                .free(true)
                .venueName("테스트 장소")
                .address("서울시 테스트구")
                .build();
    }
}
