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
package au.com.trgtd.tr.swing;

import javax.swing.JTable;
import javax.swing.event.TableModelEvent;

/**
 * Repaint support for tables backed by glazedlists table models.
 */
public final class TableRepaint {

    private TableRepaint() {
    }

    /**
     * Repaints the whole table whenever rows are deleted from its current model.
     * <p>
     * glazedlists fires one delete event per removed block, but only after the
     * whole change has been applied. JTable computes the region to repaint from
     * the already reduced row count, so with several blocks (e.g. when a filter
     * is narrowed) the region is too small and removed rows stay visible.
     *
     * @param table The table, already set up with its model.
     */
    public static void repaintOnRowsDeleted(JTable table) {
        table.getModel().addTableModelListener(e -> {
            if (e.getType() == TableModelEvent.DELETE) {
                table.repaint();
            }
        });
    }
}
