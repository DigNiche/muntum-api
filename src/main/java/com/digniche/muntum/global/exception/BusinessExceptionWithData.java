package com.digniche.muntum.global.exception;

/**
 * 실패 응답의 data에 정보를 함께 담아 보내는 비즈니스 Exception
 * - 예외 처리 핸들러 : GlobalExceptionHandler
 * - 예: 키워드 삭제가 막힐 때 이 키워드만 연결된 프로그램 목록을 data로 보냄
 */
public class BusinessExceptionWithData extends BusinessException {

    private final Object data;

    public BusinessExceptionWithData(ErrorCode errorCode, Object data) {
        super(errorCode);
        this.data = data;
    }

    public Object getData() {
        return data;
    }
}
