package it.infog.psiche.notes;

import it.infog.psiche.common.CopyProgress;
import it.infog.psiche.common.SafeFiles;
import it.infog.psiche.notes.model.ImportReport;
import it.infog.psiche.notes.model.NotesManifest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/**
 * This computer's notes taken out of the way while Synchronize brings in the notes another computer has put into Git,
 * which would otherwise write over them, as Git takes ignored files as expendable; then merged with them as Import
 * notes merges a zip. They are first saved to a backup zip beside the book's folder, which stays, then moved whole out
 * of the book, beside it too, and, once Synchronize is done, imported from that zip: a note both computers have alike
 * stays one note, and one changed on both is kept twice, this computer's version tagged Duplicate on Import. The moved
 * folder goes once the import is done. One set-aside at a time.
 */
public final class NotesSetAside {

    private static final Logger log = LoggerFactory.getLogger(NotesSetAside.class);
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("yyyy-MM-dd-HH-mm-ss");
    private static final CopyProgress NONE = (copied, total) -> {};

    private final NoteStore store;
    private final Path beside;
    private final String name;
    private final NotesManifest manifest;
    private final Clock clock;
    // What was set aside and not brought back yet.
    private Optional<SetAside> pending = Optional.empty();
    private Optional<Path> lastBackup = Optional.empty();

    private record SetAside(Path zip,
                            Path moved) {
    }

    /**
     * @param beside   the folder the book's folder is in, where the backup zip is written and stays, and the notes are
     *                 moved meanwhile
     * @param name     the start of the names of both, which go on with the time
     * @param manifest whose notes the backup holds
     */
    public NotesSetAside(NoteStore store, Path beside, String name, NotesManifest manifest, Clock clock) {

        this.store = store;
        this.beside = beside;
        this.name = name;
        this.manifest = manifest;
        this.clock = clock;
    }

    /**
     * The backup zip of the notes set aside since this was last asked, if any, to tell the author once; it stays
     * beside the book's folder.
     */
    public Optional<Path> takeBackup() {

        Optional<Path> backup = lastBackup;
        lastBackup = Optional.empty();
        return backup;
    }

    /**
     * Saves the book's notes to a backup zip, then moves {@code notes/} out of the book.
     *
     * @throws UncheckedIOException if either fails; the notes are then where they were
     */
    public void setAside() {

        String moment = LocalDateTime.now(clock).format(MOMENT);
        Path zip = beside.resolve(name + moment + ".zip");
        Path moved = beside.resolve(name + moment);

        new NotesArchive(store).backup(zip, manifest, NONE);
        try {
            SafeFiles.move(store.root(), moved);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot move the notes out of the way of Synchronize", e);
        }

        pending = Optional.of(new SetAside(zip, moved));
        lastBackup = Optional.of(zip);
    }

    /**
     * Merges the notes set aside into those the book has now, from the backup zip, then deletes the folder they were
     * moved to; nothing if none are set aside.
     *
     * @return what the merge did; empty if nothing was set aside
     * @throws UncheckedIOException if the notes cannot be merged; the moved folder and the zip then stay
     */
    public Optional<ImportReport> bringBack() {

        if (pending.isEmpty())
            return Optional.empty();

        SetAside setAside = pending.get();
        ImportReport report = new NotesArchive(store).importFrom(setAside.zip(), NONE);
        pending = Optional.empty();
        SafeFiles.deleteTree(setAside.moved());
        log.info("Merged this computer's notes back after Synchronize: {}", report);
        return Optional.of(report);
    }
}
