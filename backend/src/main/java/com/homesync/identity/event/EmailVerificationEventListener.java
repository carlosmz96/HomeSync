package com.homesync.identity.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.homesync.identity.service.EmailService;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class EmailVerificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(EmailVerificationEventListener.class);

    private final EmailService emailService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleEmailVerificationRequested(EmailVerificationRequestedEvent event) {
        try {
            emailService.sendVerificationEmail(
                    event.email(),
                    event.displayName(),
                    event.rawToken());
        } catch (MailException exception) {
            log.error(
                    "No se pudo enviar el correo de verificación a {}",
                    event.email(),
                    exception);
        }
    }

}
