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
package au.com.trgtd.tr.buildtools;

import com.kichik.pecoff4j.ImageDataDirectory;
import com.kichik.pecoff4j.PE;
import com.kichik.pecoff4j.ResourceDirectory;
import com.kichik.pecoff4j.ResourceDirectoryTable;
import com.kichik.pecoff4j.ResourceEntry;
import com.kichik.pecoff4j.SectionHeader;
import com.kichik.pecoff4j.SectionTable;
import com.kichik.pecoff4j.constant.ImageDataDirectoryType;
import com.kichik.pecoff4j.constant.ResourceType;
import com.kichik.pecoff4j.io.DataWriter;
import com.kichik.pecoff4j.io.PEParser;
import com.kichik.pecoff4j.util.PaddingType;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Replaces the icon resources of a Windows executable with the images of an .ico file (#144).
 * <p>
 * Used by the build to brand the generic NetBeans launchers (trgtd.exe, trgtd64.exe), so Explorer,
 * the start menu and the shortcuts created by the installer show the ThinkingRock icon.
 * Pure Java (based on pecoff4j), so it works on any build host without wine or Windows tools.
 * <p>
 * Usage: SetWindowsIcon &lt;exe&gt; &lt;ico&gt; - the exe is modified in place.
 */
public class SetWindowsIcon {

    /** Only used if the exe has no icon group yet; otherwise the existing group's language is kept. */
    private static final int LANG_NEUTRAL = 0;
    private static final int DEFAULT_GROUP_ID = 1;

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("Usage: SetWindowsIcon <exe> <ico>");
            System.exit(2);
        }
        setIcon(new File(args[0]), new File(args[1]));
    }

    public static void setIcon(File exe, File ico) throws IOException {
        List<IcoImage> images = readIco(Files.readAllBytes(ico.toPath()));

        PE pe = PEParser.parse(exe);
        ResourceDirectory root = pe.getImageData().getResourceTable();
        if (root == null) {
            throw new IOException("No resource section in " + exe);
        }

        // validate before modifying anything
        checkRebuildIsSafe(pe, exe);

        // keep the id and language of the existing icon group, so the launcher still finds it
        int groupId = DEFAULT_GROUP_ID;
        int lang = LANG_NEUTRAL;
        ResourceEntry oldGroup = find(root, ResourceType.GROUP_ICON);
        if (oldGroup != null && !oldGroup.getDirectory().getEntries().isEmpty()) {
            ResourceEntry group = oldGroup.getDirectory().getEntries().get(0);
            groupId = group.getId();
            if (!group.getDirectory().getEntries().isEmpty()) {
                lang = group.getDirectory().getEntries().get(0).getId();
            }
        }
        // the launchers have a single icon group; all old icons and groups are replaced
        ResourceEntry oldIcons = find(root, ResourceType.ICON);
        if (oldIcons != null) {
            root.getEntries().remove(oldIcons);
        }
        if (oldGroup != null) {
            root.getEntries().remove(oldGroup);
        }

        ResourceDirectory icons = new ResourceDirectory();
        icons.setTable(new ResourceDirectoryTable());
        for (int i = 0; i < images.size(); i++) {
            icons.getEntries().add(dirEntry(i + 1, dataEntry(lang, images.get(i).data)));
        }
        ResourceDirectory groups = new ResourceDirectory();
        groups.setTable(new ResourceDirectoryTable());
        groups.getEntries().add(dirEntry(groupId, dataEntry(lang, groupIconData(images))));

        // PE format: named entries first, then entries with ids in ascending order
        root.getEntries().add(entry(ResourceType.ICON, icons));
        root.getEntries().add(entry(ResourceType.GROUP_ICON, groups));
        root.getEntries().sort(Comparator.comparing((ResourceEntry e) -> e.getName() == null)
                .thenComparingInt(ResourceEntry::getId));

        try {
            pe.rebuild(PaddingType.ZEROS);
        } catch (UnsupportedOperationException e) {
            throw new IOException("Cannot rebuild " + exe + ": " + e.getMessage(), e);
        }
        try (FileOutputStream out = new FileOutputStream(exe)) {
            DataWriter writer = new DataWriter(out);
            writer.setPaddingMode(PaddingType.ZEROS); // same mode the checksum was computed with in rebuild
            pe.write(writer);
            writer.flush();
        }
        verifyWritten(exe, groupId, images.size());
    }

    /**
     * Rejects executables PE.rebuild would silently mishandle:
     * <ul>
     * <li>it only rewrites .rsrc if the resource directory starts a section and fills it exactly
     * (otherwise it writes nothing at all, or throws an unchecked exception)</li>
     * <li>when .rsrc grows, it moves the sections behind it, but only fixes data directories
     * that start exactly at the beginning of such a section</li>
     * <li>signed executables, whose signature would become invalid</li>
     * </ul>
     */
    private static void checkRebuildIsSafe(PE pe, File exe) throws IOException {
        ImageDataDirectory res = pe.getOptionalHeader().getDataDirectory(ImageDataDirectoryType.RESOURCE_TABLE);
        int rsrc = res.getVirtualAddress();
        SectionTable st = pe.getSectionTable();
        boolean rsrcFound = false;
        for (int i = 0; i < st.getNumberOfSections(); i++) {
            SectionHeader h = st.getHeader(i);
            if (h.getVirtualAddress() == rsrc) {
                if (h.getVirtualSize() != res.getSize()) {
                    throw new IOException(exe + ": section VirtualSize " + h.getVirtualSize()
                            + " != resource directory size " + res.getSize() + ", cannot rebuild resources");
                }
                rsrcFound = true;
            }
        }
        if (!rsrcFound) {
            throw new IOException(exe + ": resource directory does not start a section, cannot rebuild resources");
        }
        if (pe.getOptionalHeader().getDataDirectory(ImageDataDirectoryType.CERTIFICATE_TABLE).getSize() > 0) {
            throw new IOException(exe + " is signed; changing its icon would invalidate the signature");
        }
        for (int d = 0; d < pe.getOptionalHeader().getDataDirectoryCount(); d++) {
            ImageDataDirectory dd = pe.getOptionalHeader().getDataDirectory(d);
            if (dd.getSize() == 0 || dd.getVirtualAddress() <= rsrc) {
                continue;
            }
            boolean atSectionStart = false;
            for (int i = 0; i < st.getNumberOfSections(); i++) {
                atSectionStart |= st.getHeader(i).getVirtualAddress() == dd.getVirtualAddress();
            }
            if (!atSectionStart) {
                throw new IOException("Cannot safely relocate data directory " + d + " of " + exe);
            }
        }
    }

    /** Re-reads the written file and checks the icon resources are in place. */
    private static void verifyWritten(File exe, int groupId, int imageCount) throws IOException {
        ResourceDirectory root = PEParser.parse(exe).getImageData().getResourceTable();
        ResourceEntry icons = root == null ? null : find(root, ResourceType.ICON);
        ResourceEntry groups = root == null ? null : find(root, ResourceType.GROUP_ICON);
        boolean ok = icons != null && groups != null
                && icons.getDirectory().getEntries().size() == imageCount
                && groups.getDirectory().getEntries().size() == 1
                && groups.getDirectory().getEntries().get(0).getId() == groupId;
        if (ok) {
            byte[] grp = groups.getDirectory().getEntries().get(0).getDirectory().getEntries().get(0).getData();
            ok = grp != null && grp.length >= 6
                    && ByteBuffer.wrap(grp).order(ByteOrder.LITTLE_ENDIAN).getShort(4) == imageCount;
        }
        if (!ok) {
            throw new IOException("Verification of " + exe + " failed: icon resources not written as expected");
        }
    }

    private static ResourceEntry find(ResourceDirectory root, int type) {
        for (ResourceEntry e : root.getEntries()) {
            if (e.getName() == null && e.getId() == type) {
                return e;
            }
        }
        return null;
    }

    private static ResourceEntry entry(int id, ResourceDirectory dir) {
        ResourceEntry e = new ResourceEntry();
        e.setId(id);
        e.setDirectory(dir);
        return e;
    }

    private static ResourceEntry dirEntry(int id, ResourceEntry child) {
        ResourceDirectory dir = new ResourceDirectory();
        dir.setTable(new ResourceDirectoryTable());
        dir.getEntries().add(child);
        return entry(id, dir);
    }

    private static ResourceEntry dataEntry(int lang, byte[] data) {
        ResourceEntry e = new ResourceEntry();
        e.setId(lang);
        e.setData(data);
        return e;
    }

    /**
     * One image of an .ico file: the first 12 bytes of its 16 byte directory entry (i.e. without the offset)
     * and the raw image bytes. Plain data holder - as a record with arrays, equals/hashCode are identity based.
     */
    private record IcoImage(byte[] header, byte[] data) {
    }

    private static List<IcoImage> readIco(byte[] ico) throws IOException {
        ByteBuffer bb = ByteBuffer.wrap(ico).order(ByteOrder.LITTLE_ENDIAN);
        if (ico.length < 6 || bb.getShort(0) != 0 || bb.getShort(2) != 1) {
            throw new IOException("Not an .ico file");
        }
        int count = Short.toUnsignedInt(bb.getShort(4));
        if (count == 0) {
            throw new IOException(".ico file contains no images");
        }
        if (6L + 16L * count > ico.length) {
            throw new IOException("Corrupt .ico file: truncated directory");
        }
        List<IcoImage> images = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int pos = 6 + 16 * i;
            byte[] header = new byte[12]; // width, height, colors, reserved, planes, bitcount, size
            System.arraycopy(ico, pos, header, 0, 12);
            long size = Integer.toUnsignedLong(bb.getInt(pos + 8));
            long offset = Integer.toUnsignedLong(bb.getInt(pos + 12));
            if (offset + size > ico.length) {
                throw new IOException("Corrupt .ico file: image " + i + " exceeds the file");
            }
            byte[] data = new byte[(int) size];
            System.arraycopy(ico, (int) offset, data, 0, (int) size);
            images.add(new IcoImage(header, data));
        }
        return images;
    }

    /** GRPICONDIR: like the .ico header, but each entry ends with a 2 byte resource id instead of a 4 byte offset. */
    private static byte[] groupIconData(List<IcoImage> images) {
        ByteBuffer bb = ByteBuffer.allocate(6 + 14 * images.size()).order(ByteOrder.LITTLE_ENDIAN);
        bb.putShort((short) 0).putShort((short) 1).putShort((short) images.size());
        for (int i = 0; i < images.size(); i++) {
            bb.put(images.get(i).header).putShort((short) (i + 1));
        }
        return bb.array();
    }
}
