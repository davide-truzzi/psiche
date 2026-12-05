package it.infog.psiche.notes;

import it.infog.psiche.common.PropertiesFiles;
import it.infog.psiche.git.model.ConflictCopies;
import it.infog.psiche.git.model.FolderCopy;
import it.infog.psiche.notes.model.NoteLayout;

import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.function.Function;

import static it.infog.psiche.notes.NoteFolders.DUPLICATE_KEY;
import static it.infog.psiche.notes.NoteFolders.PROPERTIES_FILE;
import static it.infog.psiche.notes.NoteFolders.TEXT_FILE;
import static it.infog.psiche.notes.NoteFolders.beside;
import static it.infog.psiche.notes.NoteFolders.layout;
import static it.infog.psiche.notes.NoteFolders.putLayout;
import static it.infog.psiche.notes.NoteFolders.putPin;

/**
 * What Synchronize keeps of a note both computers changed, in a book whose notes are synchronized: this computer's note
 * stays, and, if the two changed its text or its file, the other computer's version is added beside it as a note of its
 * own, with a new id, unpinned, tagged Duplicate on Import, as an import keeps both versions. A note whose place, size,
 * colour or pin alone changed on both keeps this computer's, never duplicated; one the other computer deleted, or put
 * in Detached notes, keeps this computer's version alone, as the other's copy is in Detached notes already.
 */
public final class NoteConflicts implements ConflictCopies.Copier {

    // notes/<board>/<id>/<file>
    private static final int NOTE_FILE_PARTS = 4;

    private final NoteStore store;

    /** @param store the book's notes, which give the copies their new ids */
    public NoteConflicts(NoteStore store) {

        this.store = store;
    }

    @Override
    public Optional<FolderCopy> copy(String path, Function<String, Optional<byte[]>> ours,
                                     Function<String, Optional<byte[]>> theirs) {

        //a note's own text or file, the other computer's version still a note
        String[] parts = path.split("/");
        if (parts.length != NOTE_FILE_PARTS || parts[3].equals(PROPERTIES_FILE))
            return Optional.empty();

        String board = parts[0] + "/" + parts[1];
        String folder = board + "/" + parts[2];
        Optional<byte[]> theirProperties = theirs.apply(folder + "/" + PROPERTIES_FILE);
        if (theirProperties.isEmpty() && theirs.apply(folder + "/" + TEXT_FILE).isEmpty())
            return Optional.empty();

        //the copy beside this computer's note, or where the other computer has it if this one has none
        Properties properties = theirProperties.map(NoteConflicts::properties).orElseGet(Properties::new);
        NoteLayout theirLayout = layout(properties);
        NoteLayout mine = ours.apply(folder + "/" + PROPERTIES_FILE)
                .map(bytes -> layout(properties(bytes)))
                .orElse(theirLayout);
        putLayout(properties, beside(mine, theirLayout, mine.order() + 1));
        putPin(properties, Optional.empty());
        properties.setProperty(DUPLICATE_KEY, "true");

        byte[] written = PropertiesFiles.text(properties, "").getBytes(StandardCharsets.UTF_8);
        return Optional.of(new FolderCopy(folder, board + "/" + store.newId(), Map.of(PROPERTIES_FILE, written)));
    }

    private static Properties properties(byte[] bytes) {

        try {
            return PropertiesFiles.load(new StringReader(new String(bytes, StandardCharsets.UTF_8)), PROPERTIES_FILE);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read a note's properties as merged", e);
        }
    }
}
