package it.infog.psiche.git.model;

import java.util.Map;

/**
 * The other device's version of a folder, added to a merge beside this device's as a copy: every file the other device
 * has in {@code from}, at the same place in {@code to}, but those {@code replaced} gives new contents.
 *
 * @param from     the folder copied, as Git names it, with '/' separators
 * @param to       where the copy goes, as Git names it; a folder no other file of the merge is in
 * @param replaced new contents for files of the copy, by their names in it
 */
public record FolderCopy(String from,
                         String to,
                         Map<String, byte[]> replaced) {

    public FolderCopy {
        replaced = Map.copyOf(replaced);
    }
}
