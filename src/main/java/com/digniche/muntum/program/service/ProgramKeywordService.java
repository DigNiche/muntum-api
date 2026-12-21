package com.digniche.muntum.program.service;

import com.digniche.muntum.global.exception.BusinessException;
import com.digniche.muntum.global.exception.ErrorCode;
import com.digniche.muntum.keyword.entity.Keyword;
import com.digniche.muntum.keyword.repository.KeywordRepository;
import com.digniche.muntum.program.entity.Program;
import com.digniche.muntum.program.entity.ProgramKeyword;
import com.digniche.muntum.keyword.repository.ProgramKeywordRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * 프로그램 - 키워드 연결 저장 / 교체 / 조회 담당
 * - ProgramImageService와 대칭 구조
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProgramKeywordService {

    private static final int MAX_KEYWORDS = 3;

    private final KeywordRepository keywordRepository;
    private final ProgramKeywordRepository programKeywordRepository;

    /**
     * 검증된 키워드를 프로그램에 연결 (등록용)
     * - 키워드는 프로그램 저장 전에 {@link #validateAndGetKeywords}로 미리 검증해 둠
     */
    @Transactional
    public void saveKeywords(Program program, List<Keyword> keywords) {
        saveLinks(program, keywords);
    }

    /**
     * 키워드 전체 교체 (PUT용): 키워드 검증 후 -> 기존 삭제 -> flush -> 새로 저장
     * - 빈 목록으로 키워드를 모두 지우는 요청은 막음
     */
    @Transactional
    public void replaceKeywords(Program program, List<String> keywordNames) {
        List<Keyword> keywords = validateAndGetKeywords(keywordNames);   // ← 삭제 전에 검증
        programKeywordRepository.deleteAllByProgramId(program.getId());
        programKeywordRepository.flush();
        saveLinks(program, keywords);
    }
    /**
     * 이 프로그램에 붙은 키워드 연결 목록 (상세 태그 노출용)
     */
    public List<ProgramKeyword> getKeywords(UUID programId) {
        return programKeywordRepository.findByProgramId(programId);
    }

    public List<Keyword> retrieveProgramsKeywords() {
        return programKeywordRepository.findAllKeywords();
    }

    /**
     * 검증 + 활성 키워드 조회 (등록/수정 공통)
     * - 키워드는 1~3개. null이거나, 빈 목록이면 PROGRAM_KEYWORD_REQUIRED
     * - 수정에서 null은 '키워드 미변경'이라 호출부가 이 메서드를 부르지 않음
     */
    public List<Keyword> validateAndGetKeywords(List<String> keywordNames) {
        if (keywordNames == null || keywordNames.isEmpty()) {
            throw new BusinessException(ErrorCode.PROGRAM_KEYWORD_REQUIRED);
        }

        List<String> distinctNames = keywordNames.stream().distinct().toList();   // ← dedupe 필수

        if (distinctNames.size() > MAX_KEYWORDS) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST);
        }

        List<Keyword> keywords = keywordRepository.findAllByNameInAndActiveTrue(distinctNames);

        if (keywords.size() != distinctNames.size()) {   // ← 없는 이름 + 비활성 동시 검출
            throw new BusinessException(ErrorCode.KEYWORD_NOT_FOUND);
        }

        return keywords;
    }

    /**
     * 연결 엔티티 생성 + 저장
     */
    private void saveLinks(Program program, List<Keyword> keywords) {
        if (keywords.isEmpty()) {
            return;
        }
        List<ProgramKeyword> links = keywords.stream()
                .map(keyword -> ProgramKeyword.builder()
                        .program(program)
                        .keyword(keyword)
                        .build())
                .toList();
        programKeywordRepository.saveAll(links);
    }
}
