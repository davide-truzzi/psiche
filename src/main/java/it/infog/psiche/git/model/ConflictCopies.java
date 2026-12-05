package it.infog.psiche.git.model;

import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Function;

/**
 * How Synchronize keeps both versions of what both devices changed, in ways that cannot be merged, in a folder of the
 * book whose files are not chapters, such as the notes: for each such file, {@code copier} may ask for a copy of the
 * other device's version of its folder; this device's version stays either way. Such files are never listed as
 * conflicts; the copies are, in {@link SyncReport#copies()}.
 *
 * @param folder the folder, in the book
 * @param copier what to copy for a file of the folder
 */
public record ConflictCopies(Path folder,
                             Copier copier) {

    /** Decides what to copy for a file both devices changed. */
    @FunctionalInterface
    public interface Copier {

        /**
         * @param path   the file, as Git names it
         * @param ours   reads a file of this device's version, as Git names it; empty if it has none
         * @param theirs reads a file of the other device's version; empty if it has none
         * @return the copy to add; empty to keep this device's version alone
         */
        Optional<FolderCopy> copy(String path, Function<String, Optional<byte[]>> ours,
                                  Function<String, Optional<byte[]>> theirs);
    }
}
