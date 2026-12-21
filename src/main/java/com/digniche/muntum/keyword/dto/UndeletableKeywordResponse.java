package com.digniche.muntum.keyword.dto;

import com.digniche.muntum.program.dto.response.ProgramCardResponse;

import java.util.List;

/**
 * 키워드 삭제가 막혔을 때 실패 응답 data
 * - 이 키워드를 지우면 활성 키워드가 하나도 남지 않는 프로그램 목록과 개수
 */
public record UndeletableKeywordResponse(
        int programCount,
        List<ProgramCardResponse> programs
) {
    public static UndeletableKeywordResponse from(List<ProgramCardResponse> programs) {
        return new UndeletableKeywordResponse(programs.size(), programs);
    }
}
