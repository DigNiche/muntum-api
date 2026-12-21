package com.digniche.muntum.global.exception;

import com.digniche.muntum.global.ApiResponse;
import com.digniche.muntum.keyword.entity.KeywordCategory;
import com.digniche.muntum.keyword.entity.KeywordType;
import com.digniche.muntum.program.entity.ProgramStatus;
import com.digniche.muntum.program.entity.ProgramType;
import com.digniche.muntum.suggestion.entity.SuggestionStatus;
import com.digniche.muntum.user.entity.UserRole;
import com.digniche.muntum.user.entity.UserStatus;
import com.digniche.muntum.user.entity.UserTermsType;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.digniche.muntum.program.entity.ReservationType;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.HttpMediaTypeNotSupportedException;

import java.util.Optional;

/**
 * DispatcherServlet 진입 후 내에서의 전반적인 예외 처리
 * - Controller
 * - Service
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // ApiResponse.fail() 호출 예외 처리
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiResponse<Void>> handleBusinessException(BusinessException e) {
        ErrorCode errorCode = e.getErrorCode();
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), errorCode.getMessage()));
    }

    // 실패 응답에 data를 함께 담는 예외 처리 (BusinessException 핸들러보다 먼저 선택된다)
    @ExceptionHandler(BusinessExceptionWithData.class)
    public ResponseEntity<ApiResponse<Object>> handleBusinessExceptionWithData(BusinessExceptionWithData e) {
        ErrorCode errorCode = e.getErrorCode();
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), errorCode.getMessage(), e.getData()));
    }

    // @Valid 검증 실패 시 Spring이 throw하는 예외 처리
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidationException(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(FieldError::getDefaultMessage)
                .orElse("잘못된 요청입니다.");

        ErrorCode errorCode = ErrorCode.INVALID_REQUEST;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), message));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatchException(MethodArgumentTypeMismatchException e) {
        ErrorCode errorCode = ErrorCode.INVALID_REQUEST;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), errorCode.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException e) {
        ErrorCode errorCode = ErrorCode.ACCESS_DENIED;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), errorCode.getMessage()));
    }

    // 필수 파라미터 누락 시
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParameterException(MissingServletRequestParameterException e) {
        ErrorCode errorCode = ErrorCode.INVALID_REQUEST;
        String message = "필수 파라미터가 누락되었습니다: " + e.getParameterName();
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), message));
    }

    // Jackson의 역직렬화 실패 : Enum에 일치하지 않는 항목일 때 예외 처리
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleHttpMessageNotReadable(HttpMessageNotReadableException e) {
        Throwable cause = e.getCause();
        // 하드코딩된 400, invalid request를 errorcode 기반으로 고침 (error가 007로 통일)
        ErrorCode errorCode = ErrorCode.INVALID_REQUEST;
        // 기본 메시지가 빈 문자열이라, enum 오류가 아닌 경우(JSON 문법 깨짐 등) message: ""로 내려가는 문제도 함께 고침
        String message = ErrorCode.INVALID_REQUEST.getMessage(); // "잘못된 요청입니다."
        if (cause instanceof InvalidFormatException ife && ife.getTargetType().isEnum()) {
            Class<?> targetType = ife.getTargetType();

            if (targetType == UserTermsType.class) {
                message = "존재하지 않는 약관 항목입니다";
            } else if (targetType == UserRole.class) {
                message = "존재하지 않는 사용자 역할입니다";
            } else if (targetType == UserStatus.class) {
                message = "존재하지 않는 사용자 상태입니다";
            } else if (targetType == KeywordCategory.class) {
                message = "존재하지 않는 키워드 카테고리입니다";
            } else if (targetType == KeywordType.class) {
                message = "존재하지 않는 키워드 타입입니다";
            } else if (targetType == ProgramStatus.class) {
                message = "존재하지 않는 프로그램 상태입니다";
            } else if (targetType == ProgramType.class) {
                message = "존재하지 않는 프로그램 타입입니다";
            } else if (targetType == SuggestionStatus.class) {
                message = "존재하지 않는 제안 상태입니다";
            } else if (targetType == ReservationType.class) {
                // 전용 에러코드(P005)로 응답
                errorCode = ErrorCode.INVALID_RESERVATION_TYPE;
                message = errorCode.getMessage();
            } else {
                message = "존재하지 않는 항목입니다";
            }
            // TODO: Enum 추가 시 작성
        }
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), message));
    }

    // 업로드 파일/요청 크기가 spring.servlet.multipart 제한을 초과했을 때
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e) {
        ErrorCode errorCode = ErrorCode.FILE_SIZE_EXCEEDED;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), errorCode.getMessage()));
    }

    // 필수 멀티파트 파트 누락 시 (예: @RequestPart(value="ooo"))
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingServletRequestPartException(MissingServletRequestPartException e) {
        ErrorCode errorCode = ErrorCode.INVALID_REQUEST;
        String message = "필수 파트가 누락되었습니다: " + e.getRequestPartName();
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), message));
    }

    // @RequestParam, @PathVariable 등 파라미터 검증(@Min 등) 실패 시
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolationException(ConstraintViolationException e) {
        ErrorCode errorCode = ErrorCode.INVALID_REQUEST;

        String message = e.getConstraintViolations().stream()
                .findFirst()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .orElse(errorCode.getMessage());

        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), message));
    }
    // DB 접근 예외: 데드락·락 대기 시간 초과면 "잠시 후 다시 시도"(G004), 그 밖은 서버 오류
    // G004는 5xx라 장애 집계에 섞이므로, 고정 태그를 붙인 WARN 로그로 실제 장애와 구분해 셀 수 있게 한다
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiResponse<Void>> handleDataAccessException(DataAccessException e, HttpServletRequest request) {
        Optional<Integer> retryableErrorCode = RetryableLockFailure.findErrorCode(e);
        if (retryableErrorCode.isEmpty()) {
            return handleException(e);
        }

        log.warn("[RETRYABLE_LOCK_CONFLICT] mysqlErrorCode={} {} {}",
                retryableErrorCode.get(), request.getMethod(), request.getRequestURI());

        ErrorCode errorCode = ErrorCode.RETRY_LATER;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), errorCode.getMessage()));
    }

    // 이 외 모든 Catch 예외 처리
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleException(Exception e) {
        log.error("Unhandled exception", e);

        ErrorCode errorCode = ErrorCode.SERVER_ERROR;
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), errorCode.getMessage()));

    }

    // 요청 Content-Type이 API가 받는 형식과 다를 때 (예: multipart API에 raw JSON 전송)
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleHttpMediaTypeNotSupported(HttpMediaTypeNotSupportedException e) {
        ErrorCode errorCode = ErrorCode.UNSUPPORTED_MEDIA_TYPE;
        String message = errorCode.getMessage();
        if (!e.getSupportedMediaTypes().isEmpty()) {
            message += " 지원 형식: " + e.getSupportedMediaTypes();   // 예: [multipart/form-data]
        }
        return ResponseEntity
                .status(errorCode.getStatus())
                .body(ApiResponse.fail(errorCode.getStatus().value(), errorCode.getCode(), message));
    }
}
