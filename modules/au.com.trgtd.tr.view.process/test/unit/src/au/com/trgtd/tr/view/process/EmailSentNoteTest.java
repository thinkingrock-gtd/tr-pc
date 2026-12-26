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
package au.com.trgtd.tr.view.process;

import org.junit.Test;
import tr.model.action.Action;
import static org.junit.Assert.*;

public class EmailSentNoteTest {

    private static final String NOTE = "Fri, 25 Dec 2026 14:20 Email sent to Urs";

    /** The notes editors of Process Thoughts: actionable and not actionable. */
    private final String[] editors = {"", ""};
    private boolean notActionableShown;

    private String shownNotes() {
        return editors[notActionableShown ? 1 : 0];
    }

    private void setNotes(String notes) {
        editors[0] = notes;
        editors[1] = notes;
    }

    private void add(Action emailed, Action current) {
        EmailSentNote.add(NOTE, emailed, current, this::shownNotes, this::setNotes);
    }

    @Test
    public void addsToTheEditorsWhileTheEmailedActionIsEdited() {
        Action action = action("saved notes");
        editors[0] = "edited notes";
        editors[1] = "edited notes";

        add(action, action);

        assertEquals("edited notes\n" + NOTE, editors[0]);
        assertEquals("edited notes\n" + NOTE, editors[1]);
        assertEquals("saved notes", action.getNotes());
    }

    @Test
    public void addsToTheShownEditorAfterSwitchingToNotActionable() {
        Action action = action("");
        editors[0] = "notes";
        editors[1] = "notes edited after switching";
        notActionableShown = true;

        add(action, action);

        assertEquals("notes edited after switching\n" + NOTE, editors[1]);
        assertEquals("both editors in sync", editors[1], editors[0]);
    }

    @Test
    public void addsToTheEmailedActionAfterAddAction() {
        Action emailed = action("notes");
        Action next = action("notes");
        editors[0] = "notes";
        editors[1] = "notes";

        add(emailed, next);

        assertEquals("notes\n" + NOTE, emailed.getNotes());
        assertEquals("notes", next.getNotes());
        assertEquals("notes", editors[0]);
        assertEquals("notes", editors[1]);
    }

    @Test
    public void appendToEmptyNotes() {
        assertEquals(NOTE, EmailSentNote.append("", NOTE));
        assertEquals(NOTE, EmailSentNote.append(null, NOTE));
        assertEquals(NOTE, EmailSentNote.append(" \n", NOTE));
    }

    @Test
    public void appendOnNewLine() {
        assertEquals("notes\n" + NOTE, EmailSentNote.append("notes\n", NOTE));
    }

    @Test
    public void appendNotTwice() {
        assertEquals("notes\n" + NOTE, EmailSentNote.append("notes\n" + NOTE, NOTE));
    }

    private static Action action(String notes) {
        Action action = new Action(1);
        action.setNotes(notes);
        return action;
    }
}
