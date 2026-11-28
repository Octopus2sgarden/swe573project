package org.indigenouscrafts.platform.common;

import java.util.LinkedHashMap;
import java.util.Map;

import org.indigenouscrafts.platform.auth.InvalidCredentialsException;
import org.indigenouscrafts.platform.auth.UserAlreadyExistsException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.indigenouscrafts.platform.ontology.InvalidTermException;
import org.indigenouscrafts.platform.ontology.TermAlreadyExistsException;
import org.indigenouscrafts.platform.craft.InvalidCraftException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Some fields are invalid.");

        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        problem.setProperty("errors", errors);
        return problem;
    }

    @ExceptionHandler(UserAlreadyExistsException.class)
    public ProblemDetail handleUserExists(UserAlreadyExistsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, ex.getMessage());
        problem.setProperty("field", ex.getField());
        return problem;
    }
    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }
    // 409: the form can then select the existing term instead of adding a copy.
    @ExceptionHandler(TermAlreadyExistsException.class)
    public ProblemDetail handleTermExists(TermAlreadyExistsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setProperty("existingId", ex.getExistingId());
        return problem;
    }

    @ExceptionHandler(InvalidTermException.class)
    public ProblemDetail handleInvalidTerm(InvalidTermException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setProperty("field", ex.getField());
        return problem;
    }
    @ExceptionHandler(InvalidCraftException.class)
    public ProblemDetail handleInvalidCraft(InvalidCraftException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setProperty("field", ex.getField());
        return problem;
    }

    // The file is larger than spring.servlet.multipart.max-file-size (5 MB).
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail handleTooLarge(MaxUploadSizeExceededException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE, "The photo is larger than 5 MB.");
        problem.setProperty("field", "file");
        return problem;
    }
}
