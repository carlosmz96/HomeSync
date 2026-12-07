package com.homesync.identity.exception;

public class InvalidEmailVerificationTokenException extends RuntimeException {

    public InvalidEmailVerificationTokenException() {
        super("El enlace de verificación no es válido o ha caducado.");
    }

}