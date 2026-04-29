package com.flywithu.kidssmsandunknownphoneblocker.email

import com.flywithu.kidssmsandunknownphoneblocker.data.AppSettings
import java.util.Properties
import javax.mail.Authenticator
import javax.mail.Message
import javax.mail.PasswordAuthentication
import javax.mail.Session
import javax.mail.Transport
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

class SmtpEmailSender {
    fun send(settings: AppSettings, sender: String, body: String): Result<Unit> {
        if (settings.smtpHost.isBlank() || settings.forwardEmail.isBlank()) {
            return Result.failure(IllegalArgumentException("SMTP host/email is missing"))
        }

        val props = Properties().apply {
            put("mail.smtp.auth", "true")
            put("mail.smtp.starttls.enable", settings.smtpUseStartTls.toString())
            put("mail.smtp.host", settings.smtpHost)
            put("mail.smtp.port", settings.smtpPort.toString())
            put("mail.smtp.ssl.trust", settings.smtpHost)
        }

        val session = Session.getInstance(props, object : Authenticator() {
            override fun getPasswordAuthentication(): PasswordAuthentication {
                return PasswordAuthentication(settings.smtpUsername, settings.smtpPassword)
            }
        })

        return runCatching {
            val message = MimeMessage(session).apply {
                setFrom(InternetAddress(settings.smtpUsername.ifBlank { settings.forwardEmail }))
                setRecipients(Message.RecipientType.TO, InternetAddress.parse(settings.forwardEmail))
                subject = "Forwarded SMS from $sender"
                setText(body)
            }

            Transport.send(message)
        }
    }
}
