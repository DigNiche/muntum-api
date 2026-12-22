package com.digniche.muntum.global.exception;

import com.digniche.muntum.global.ApiResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerWithDataTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void 실패_응답에_상태_에러코드_메시지와_data를_함께_담는다() {
        Map<String, Object> data = Map.of("programCount", 1);
        BusinessExceptionWithData e =
                new BusinessExceptionWithData(ErrorCode.KEYWORD_REQUIRED_BY_PROGRAMS, data);

        ResponseEntity<ApiResponse<Object>> response = handler.handleBusinessExceptionWithData(e);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        ApiResponse<Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.getStatus()).isEqualTo(409);
        assertThat(body.getError()).isEqualTo("K004");
        assertThat(body.getMessage()).isEqualTo("이 키워드만 연결된 프로그램이 있어 삭제할 수 없습니다");
        assertThat(body.getData()).isEqualTo(data);
    }

    @Test
    void 기존_BusinessException_실패_응답에는_data가_없다() {
        ResponseEntity<ApiResponse<Void>> response =
                handler.handleBusinessException(new BusinessException(ErrorCode.KEYWORD_NOT_FOUND));

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getError()).isEqualTo("K001");
        assertThat(response.getBody().getData()).isNull();
    }
}
