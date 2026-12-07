package com.homesync.identity.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final String from;
    private final String verificationUrl;

    public EmailService(
            JavaMailSender mailSender,
            @Value("${homesync.mail.from}") String from,
            @Value("${homesync.mail.verification-url}") String verificationUrl) {
        this.mailSender = mailSender;
        this.from = from;
        this.verificationUrl = verificationUrl;
    }

    public void sendVerificationEmail(String recipient, String displayName, String rawToken) {
        String verificationLink = verificationUrl + "?token=" + rawToken;

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(recipient);
        message.setSubject("Verifica tu correo electrónico - HomeSync");
        message.setText("""
                Hola %s,

                Gracias por registrarte en HomeSync.

                Para verificar tu dirección de correo, utiliza el siguiente enlace:

                %s

                Este enlace caduca en 24 horas y solo puede utilizarse una vez.

                Si no has solicitado esta cuenta, puedes ignorar este mensaje.

                El equipo de HomeSync
                """.formatted(displayName, verificationLink));

        mailSender.send(message);
    }

}
