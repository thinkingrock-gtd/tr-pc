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

import javax.mail.AuthenticationFailedException;
import org.apache.commons.mail.EmailException;
import org.junit.Test;
import static org.junit.Assert.*;

public class SMTPSenderTest {

    @Test
    public void failureDetailIsTheReplyOfTheServer() {
        EmailException e = new EmailException("Sending the email to the following server failed : smtp.example.com:465",
                new AuthenticationFailedException("535 Authentication credentials invalid\n"));
        assertEquals("535 Authentication credentials invalid", SMTPSender.failureDetail(e));
    }

    @Test
    public void failureDetailSkipsCausesWithoutMessage() {
        EmailException e = new EmailException("Invalid message.", new RuntimeException((String) null));
        assertEquals("Invalid message.", SMTPSender.failureDetail(e));
    }

    @Test
    public void failureDetailWithoutAnyMessageIsTheExceptionName() {
        assertEquals("IllegalStateException", SMTPSender.failureDetail(new IllegalStateException()));
    }
}
