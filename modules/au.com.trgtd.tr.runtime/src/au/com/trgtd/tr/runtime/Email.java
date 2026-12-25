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
package au.com.trgtd.tr.runtime;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * Runtime command for sending an email.
 *
 * @author Jeremy Moore
 */
public class Email {

    /* Private constructor to prevent instantiation. */
    private Email() {
    }

    /**
     * Send an email using the runtime exec facility.
     * @param to The email address to send to.
     * @param subject The email subject.
     * @param body The email body.
     * @param encoding The encoding.
     */
    public static final void email(String to, String subject, String body, String encoding) {

        // Separate the text from a signature that the mail client may append
        if (body != null && !body.isEmpty() && !body.endsWith("\n")) {
            body += "\n";
        }

        final String encTo = urlEncodeAndFilter(to, encoding);
        final String encSubject = urlEncodeAndFilter(subject, encoding);
        final String encBody = urlEncodeAndFilter(body, encoding);
        
        if (Runtime.MAC) {
//          Runtime.exec(new String[]{"open", "mailto:" + encTo + "?subject=" + encSubject + "&body=" + encBody});
            Runtime.exec(new String[]{"open", "mailto:" + to + "?subject=" + subject + "&body=" + body});
        } else if (Runtime.LINUX || Runtime.UNIX) {
            // xdg-email fails if --subject or --body has an empty argument
            List<String> args = new ArrayList<>(List.of("xdg-email", "--utf8"));
            if (subject != null && !subject.isEmpty()) {
                args.addAll(List.of("--subject", subject));
            }
            if (body != null && !body.isEmpty()) {
                // xdg-email drops trailing line breaks, a final space keeps the last one
                args.addAll(List.of("--body", body.endsWith("\n") ? body + " " : body));
            }
            args.add("mailto:" + to);
            Runtime.exec(args.toArray(String[]::new));
        } else if (Runtime.WIN95 || Runtime.WIN98) {
            Runtime.exec(new String[]{"command.com", "/C", "start", "mailto:" + encTo + "?subject=" + encSubject + "\"&\"body=" + encBody});
        } else if (Runtime.WINDOWS) {
            Runtime.exec(new String[]{"cmd.exe", "/C", "start", "mailto:" + encTo + "?subject=" + encSubject + "\"&\"body=" + encBody});
        } else {
            Runtime.exec(new String[]{"email", "mailto:" + encTo + "?subject=" + encSubject + "&body=" + encBody});
        }
    }

    private static String urlEncodeAndFilter(final String str, String encoding) {
        try {
            String out = URLEncoder.encode(str, encoding);
            return out.replaceAll("\\+", "%20").replaceAll("\\%0A", "%0D%0A");
        } catch (Exception x) {
            return str.replaceAll("\\+", "%20").replaceAll("\\%0A", "%0D%0A");
        }
    }

}
