package com.homesync.shared.exception;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.homesync.household.exception.HouseholdAlreadyMemberException;
import com.homesync.household.exception.InvalidInvitationException;
import com.homesync.identity.exception.AccountNotActiveException;
import com.homesync.identity.exception.EmailAlreadyRegisteredException;
import com.homesync.identity.exception.InvalidCredentialsException;
import com.homesync.identity.exception.InvalidEmailVerificationTokenException;
import com.homesync.shopping.exception.ShoppingItemNotFoundException;
import com.homesync.shopping.exception.ShoppingListNotFoundException;
import com.homesync.task.exception.TaskNotFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    public ProblemDetail handleEmailAlreadyRegistered(EmailAlreadyRegisteredException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage());

        problem.setTitle("Correo electrónico ya registrado");
        problem.setType(URI.create("https://homesync.local/problems/email-already-registered"));

        return problem;
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationErrors(MethodArgumentNotValidException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Uno o varios campos no son válidos.");

        problem.setTitle("Error de validación");

        String errors = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .distinct()
                .reduce((first, second) -> first + "; " + second)
                .orElse("Revisa los datos enviados.");

        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(AccountNotActiveException.class)
    public ProblemDetail handleAccountNotActive(AccountNotActiveException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN,
                exception.getMessage());

        problem.setTitle("Cuenta no activa");
        return problem;
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ProblemDetail handleInvalidCredentials(InvalidCredentialsException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNAUTHORIZED,
                exception.getMessage());

        problem.setTitle("Credenciales incorrectas");
        problem.setType(URI.create("https://homesync.local/problems/invalid-credentials"));

        return problem;
    }

    @ExceptionHandler(InvalidInvitationException.class)
    public ProblemDetail handleInvalidInvitation(InvalidInvitationException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "La invitación no es válida, ha caducado o ya se ha utilizado.");

        problem.setTitle("Invitación no válida");
        problem.setType(URI.create("https://homesync.local/problems/invalid-invitation"));

        return problem;
    }

    @ExceptionHandler(InvalidEmailVerificationTokenException.class)
    public ProblemDetail handleInvalidEmailVerificationToken(InvalidEmailVerificationTokenException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                exception.getMessage());

        problem.setTitle("Verificación de correo no válida");
        return problem;
    }

    @ExceptionHandler(HouseholdAlreadyMemberException.class)
    public ProblemDetail handleHouseholdAlreadyMember(HouseholdAlreadyMemberException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                exception.getMessage());

        problem.setTitle("Ya perteneces al hogar");
        return problem;
    }

    @ExceptionHandler(TaskNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleTaskNotFound(TaskNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);

        problem.setTitle("Tarea no encontrada");
        problem.setDetail("La tarea solicitada no existe o no está disponible.");

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler(ShoppingListNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleShoppingListNotFound(
            ShoppingListNotFoundException ex) {

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);

        problem.setTitle("Lista de compra no encontrada");
        problem.setDetail("La lista solicitada no existe o no está disponible.");

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler(ShoppingItemNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleShoppingItemNotFound(
            ShoppingItemNotFoundException ex) {

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);

        problem.setTitle("Producto de compra no encontrado");
        problem.setDetail("El producto de compra solicitado no existe o no está disponible.");

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

}