package com.digniche.muntum.keyword.service;

import com.digniche.muntum.global.exception.BusinessException;
import com.digniche.muntum.global.exception.BusinessExceptionWithData;
import com.digniche.muntum.global.exception.ErrorCode;
import com.digniche.muntum.keyword.dto.UndeletableKeywordResponse;
import com.digniche.muntum.keyword.entity.Keyword;
import com.digniche.muntum.keyword.entity.KeywordType;
import com.digniche.muntum.keyword.repository.KeywordRepository;
import com.digniche.muntum.keyword.repository.ProgramKeywordRepository;
import com.digniche.muntum.keyword.repository.UserKeywordRepository;
import com.digniche.muntum.program.dto.response.ProgramCardResponse;
import com.digniche.muntum.program.service.ProgramQueryService;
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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KeywordServiceDeleteTest {

    @Mock private KeywordRepository keywordRepository;
    @Mock private UserKeywordRepository userKeywordRepository;
    @Mock private ProgramKeywordRepository programKeywordRepository;
    @Mock private ProgramQueryService programQueryService;

    @InjectMocks private KeywordService keywordService;

    private final UUID keywordId = UUID.randomUUID();
    private final Keyword keyword = Keyword.builder().name("지울 키워드").type(KeywordType.THEME).build();

    @Test
    void 없는_키워드면_KEYWORD_NOT_FOUND를_던지고_아무것도_지우지_않는다() {
        when(keywordRepository.findById(keywordId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> keywordService.deleteKeyword(keywordId))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode")
                .isEqualTo(ErrorCode.KEYWORD_NOT_FOUND);
        verifyNoInteractions(programQueryService, userKeywordRepository, programKeywordRepository);
        verify(keywordRepository, never()).delete(any());
    }

    @Test
    void 활성_키워드가_남지_않는_프로그램이_있으면_K004와_목록을_담아_던지고_아무것도_지우지_않는다() {
        List<ProgramCardResponse> blocking = List.of(mock(ProgramCardResponse.class), mock(ProgramCardResponse.class));
        when(keywordRepository.findById(keywordId)).thenReturn(Optional.of(keyword));
        when(programQueryService.getProgramsOnlyLinkedTo(keywordId)).thenReturn(blocking);

        assertThatThrownBy(() -> keywordService.deleteKeyword(keywordId))
                .isInstanceOfSatisfying(BusinessExceptionWithData.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo(ErrorCode.KEYWORD_REQUIRED_BY_PROGRAMS);
                    UndeletableKeywordResponse data = (UndeletableKeywordResponse) e.getData();
                    assertThat(data.programCount()).isEqualTo(2);
                    assertThat(data.programs()).isEqualTo(blocking);
                });
        verifyNoInteractions(userKeywordRepository, programKeywordRepository);
        verify(keywordRepository, never()).delete(any());
    }

    @Test
    void 막는_프로그램이_없으면_취향_기록_프로그램_연결_키워드를_지운다() {
        when(keywordRepository.findById(keywordId)).thenReturn(Optional.of(keyword));
        when(programQueryService.getProgramsOnlyLinkedTo(keywordId)).thenReturn(List.of());

        keywordService.deleteKeyword(keywordId);

        verify(userKeywordRepository).deleteAllByKeywordId(keywordId);
        verify(programKeywordRepository).deleteAllByKeywordId(keywordId);
        verify(keywordRepository).delete(keyword);
    }
}
