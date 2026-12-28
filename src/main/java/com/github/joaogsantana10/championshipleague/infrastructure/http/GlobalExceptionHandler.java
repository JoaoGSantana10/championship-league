package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.application.exception.*;
import com.github.joaogsantana10.championshipleague.domain.exception.InvalidDataException;
import com.github.joaogsantana10.championshipleague.domain.exception.InvalidStateException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.URI;
import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private ProblemDetail createProblemDetail(HttpStatus status, String detail, HttpServletRequest request) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detail);
        problemDetail.setProperty("timestamp", Instant.now());
        problemDetail.setInstance(URI.create(request.getRequestURI()));

        return problemDetail;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleHttpMessageNotReadableException(HttpMessageNotReadableException exception,
                                                               HttpServletRequest request) {
        return createProblemDetail(HttpStatus.BAD_REQUEST,
                "Invalid or missing request body. Check the JSON syntax and field types.", request);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ProblemDetail handleMissingRequestHeaderException(MissingRequestHeaderException exception,
                                                             HttpServletRequest request) {
        return createProblemDetail(HttpStatus.BAD_REQUEST,
                "Missing required header: " + exception.getHeaderName(), request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleMethodArgumentTypeMismatchException(MethodArgumentTypeMismatchException exception,
                                                                   HttpServletRequest request) {
        return createProblemDetail(HttpStatus.BAD_REQUEST, "Invalid parameter type: " + exception.getName(),
                request);
    }

    @ExceptionHandler({BadRequestException.class, InvalidDataException.class})
    public ProblemDetail handleBadRequestExceptions(Exception exception, HttpServletRequest request) {
        return createProblemDetail(HttpStatus.BAD_REQUEST, exception.getMessage(), request);
    }

    @ExceptionHandler(NotAllowedException.class)
    public ProblemDetail handleNotAllowedException(NotAllowedException exception, HttpServletRequest request) {
        return createProblemDetail(HttpStatus.FORBIDDEN, exception.getMessage(), request);
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFoundException(ResourceNotFoundException exception,
                                                         HttpServletRequest request) {
        return createProblemDetail(HttpStatus.NOT_FOUND, exception.getMessage(), request);
    }

    @ExceptionHandler({ConflictException.class, InvalidStateException.class})
    public ProblemDetail handleConflictExceptions(Exception exception, HttpServletRequest request) {
        return createProblemDetail(HttpStatus.CONFLICT, exception.getMessage(), request);
    }

    @ExceptionHandler({InternalServerErrorException.class, IllegalArgumentException.class})
    public ProblemDetail handleInternalServerErrorExceptions(Exception exception, HttpServletRequest request){
        logger.error("Internal Server Error", exception);
        return createProblemDetail(HttpStatus.INTERNAL_SERVER_ERROR, "An internal server error occurred.",
                request);
    }
}
