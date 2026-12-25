/*
 * ThinkingRock, a project management tool for Personal Computers.
 * Copyright (C) 2006 Avente Pty Ltd
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package tr.model.util.delegation;

import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.mail.DefaultAuthenticator;
import org.apache.commons.mail.EmailConstants;
import org.apache.commons.mail.EmailException;
import org.apache.commons.mail.SimpleEmail;
import org.netbeans.api.progress.*;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.NbBundle;

/**
 * Class to send an email directly to the SMTP server.
 *
 * @author Jeremy Moore
 */
public class SMTPSender {

    private final static Logger LOG = Logger.getLogger("tr.model.util");

    /**
     * Determine whether SMTP preferences are valid.
     *
     * @return true if SMTP host, user and password preferences are set.
     */
    public static boolean isValidSMTPPreferences() {
        SMTP smtp = EmailPrefs.getSMTP();
        return smtp != null && smtp.valid();
    }

    /**
     * Send an email to the SMTP server in a background thread. A failure is
     * reported to the user.
     *
     * @param to The email to address
     * @param subject The email subject.
     * @param body The email body.
     * @param onSuccess Run on the event dispatch thread after the email has
     * been sent, may be null.
     */
    public static synchronized void send(String to, String subject, String body, Runnable onSuccess) {
        Thread thread = new Thread("SMTP sender") {
            @Override
            public void run() {
                if (process(to, subject, body) && onSuccess != null) {
                    SwingUtilities.invokeLater(onSuccess);
                }
            }
        };
        thread.start();
    }

    private static boolean process(String to, String subject, String body) {
        SMTP smtp = EmailPrefs.getSMTP();
        if (smtp == null || !smtp.valid()) {
            LOG.info("No valid Email SMTP preferences.");
            reportFailure(to, NbBundle.getMessage(SMTPSender.class, "ERR_SMTPSettings"));
            return false;
        }
        String from = EmailPrefs.getEmailAddress();
        if (StringUtils.isBlank(from)) {
            LOG.info("No valid Email preferences.");
            reportFailure(to, NbBundle.getMessage(SMTPSender.class, "ERR_EmailAddress"));
            return false;
        }
        return send(smtp, from, to, subject, body);
    }

    /**
     * Send an email in the calling thread, showing progress in the status bar.
     * A failure is logged and reported to the user.
     *
     * @return true if the email has been sent.
     */
    static boolean send(SMTP smtp, String from, String to, String subject, String body) {
        Progress progress = new Progress(5);
        try {
            progress.step(1);
            progress.step(2);
            progress.step(3);
            SimpleEmail email = new SimpleEmail();
            email.setHostName(smtp.host);
            email.setSmtpPort(smtp.port);
            email.setAuthenticator(new DefaultAuthenticator(smtp.user, smtp.pass));
            email.setSSLOnConnect(smtp.ssl);
            email.setFrom(from);
            email.setSubject(subject);
            if (StringUtils.isEmpty(body)) {
                // setMsg() rejects an empty text
                email.setContent("", EmailConstants.TEXT_PLAIN);
            } else {
                email.setMsg(body);
            }
            email.addTo(to);
            email.send();
            progress.step(4);
            progress.step(5);
            LOG.log(Level.INFO, "Sent email directly to SMTP server.");
            return true;
        } catch (EmailException | RuntimeException e) {
            LOG.log(Level.SEVERE, "Failed to send email. Check Email SMTP settings.", e);
            reportFailure(to, failureDetail(e));
            return false;
        } finally {
            progress.finish();
        }
    }

    /**
     * The most specific message of an exception and its causes, e.g. the
     * reply of the SMTP server ("535 Authentication failed").
     */
    static String failureDetail(Throwable t) {
        String detail = null;
        for (Throwable c = t; c != null; c = c.getCause() == c ? null : c.getCause()) {
            if (StringUtils.isNotBlank(c.getMessage())) {
                detail = c.getMessage().trim();
            }
        }
        return detail == null ? t.getClass().getSimpleName() : detail;
    }

    private static void reportFailure(String to, String detail) {
        String msg = NbBundle.getMessage(SMTPSender.class, "ERR_SendEmail", to, detail);
        DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(msg, NotifyDescriptor.WARNING_MESSAGE));
    }

    private static class Progress {

        private final ProgressHandle handle;

        Progress(int units) {
            handle = ProgressHandle.createHandle(NbBundle.getMessage(SMTPSender.class, "sending.email"));
            handle.start(units);
            sleep(400);
        }

        void step(int units) {
            handle.progress(units);
            sleep(400);
        }

        void finish() {
            handle.finish();
            sleep(500);
        }

        private static void sleep(long millis) {
            try {
                TimeUnit.MILLISECONDS.sleep(millis);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }
    }

}
