
package com.inetz.googlesheetleadsync.exception;

import com.inetz.googlesheetleadsync.model.ApiResponse;

import jakarta.validation.ConstraintViolationException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    // 1. Existing service errors:
    // 400, 403, 404, 409, etc.
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiResponse<Void>>
            handleResponseStatus(
                    ResponseStatusException ex) {

        return ResponseEntity
            .status(ex.getStatusCode())
            .body(ApiResponse.error(
                ex.getReason() != null
                    ? ex.getReason()
                    : "Request could not be processed"
            ));
    }

    // 2. @Valid request-body validation
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>>
            handleValidation(
                    MethodArgumentNotValidException ex) {

        String message = ex.getBindingResult()
            .getFieldErrors()
            .stream()
            .findFirst()
            .map(error ->
                error.getField() + ": " +
                error.getDefaultMessage()
            )
            .orElse("Validation failed");

        return ResponseEntity
            .badRequest()
            .body(ApiResponse.error(message));
    }

    // 3. Invalid request parameters
    @ExceptionHandler({
        MissingServletRequestParameterException.class,
        MethodArgumentTypeMismatchException.class,
        HttpMessageNotReadableException.class,
        ConstraintViolationException.class
    })
    public ResponseEntity<ApiResponse<Void>>
            handleBadRequest(Exception ex) {

        return ResponseEntity
            .badRequest()
            .body(ApiResponse.error(
                "Invalid or missing request data"
            ));
    }

    // 4. Security access denied
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>>
            handleAccessDenied(
                    AccessDeniedException ex) {

        return ResponseEntity
            .status(HttpStatus.FORBIDDEN)
            .body(ApiResponse.error(
                "You do not have permission to access this resource"
            ));
    }

    // 5. Database constraint errors
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>>
            handleDatabaseConflict(
                    DataIntegrityViolationException ex) {

        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .body(ApiResponse.error(
                "Database constraint violation"
            ));
    }

    // 6. Unexpected errors
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>>
            handleGeneral(Exception ex) {

        // Add server-side logging here.
        // Do not expose SQL errors or stack traces
        // in production API responses.

        return ResponseEntity
            .status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(ApiResponse.error(
                "An unexpected server error occurred"
            ));
    }
}
