package com.github.joaogsantana10.championshipleague.infrastructure.http;

import com.github.joaogsantana10.championshipleague.application.exception.*;
import com.github.joaogsantana10.championshipleague.domain.exception.InvalidDataException;
import com.github.joaogsantana10.championshipleague.domain.exception.InvalidStateException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private ProblemDetail createProblemDetail(HttpStatus status, String detail) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, detail);
        problemDetail.setProperty("timestamp", Instant.now());

        return problemDetail;
    }

    @ExceptionHandler({BadRequestException.class, InvalidDataException.class})
    public ProblemDetail handleBadRequestExceptions(Exception exception){
        return createProblemDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(NotAllowedException.class)
    public ProblemDetail handleNotAllowedException(NotAllowedException exception){
        return createProblemDetail(HttpStatus.FORBIDDEN, exception.getMessage());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleResourceNotFoundException(ResourceNotFoundException exception) {
        return createProblemDetail(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler({ConflictException.class, InvalidStateException.class})
    public ProblemDetail handleConflictExceptions(Exception exception){
        return createProblemDetail(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler({InternalServerErrorException.class, IllegalArgumentException.class})
    public ProblemDetail handleInternalServerErrorExceptions(Exception exception){
        logger.error("Internal Server Error", exception);
        return createProblemDetail(HttpStatus.INTERNAL_SERVER_ERROR, "An internal server error occurred.");
    }
}
