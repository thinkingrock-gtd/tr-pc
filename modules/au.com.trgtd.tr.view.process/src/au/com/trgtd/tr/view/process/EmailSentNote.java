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

import java.util.function.Consumer;
import java.util.function.Supplier;
import tr.model.action.Action;

/**
 * Adds the "Email sent" note for a delegation email sent from Process Thoughts.
 * Sending via SMTP takes a while, meanwhile the user may have added the action
 * or switched to "not actionable".
 */
final class EmailSentNote {

    private EmailSentNote() {
    }

    /**
     * Add the note to the notes editors if the emailed action is still being
     * edited, otherwise to the emailed action itself.
     *
     * @param note The note.
     * @param emailed The action that has been emailed.
     * @param current The action being edited now.
     * @param shownNotes Supplies the text of the notes editor shown now.
     * @param setNotes Sets the text of all notes editors.
     */
    static void add(String note, Action emailed, Action current, Supplier<String> shownNotes, Consumer<String> setNotes) {
        if (emailed == current) {
            setNotes.accept(append(shownNotes.get(), note));
        } else {
            // The action has been added or the thought processed meanwhile
            emailed.setNotes(append(emailed.getNotes(), note));
        }
    }

    static String append(String notes, String note) {
        notes = notes == null ? "" : notes.trim();
        if (notes.contains(note)) {
            return notes;
        }
        return notes.isEmpty() ? note : notes + "\n" + note;
    }
}
