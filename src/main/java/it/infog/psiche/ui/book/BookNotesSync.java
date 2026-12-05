package it.infog.psiche.ui.book;

import it.infog.psiche.book.BookFolder;
import it.infog.psiche.git.BookRepository;
import it.infog.psiche.git.model.ConflictCopies;
import it.infog.psiche.git.model.UntrackedFolder;
import it.infog.psiche.notes.NoteStore;
import it.infog.psiche.notes.NotesSetAside;
import it.infog.psiche.ui.common.Dialogs;
import it.infog.psiche.ui.common.ErrorReporter;
import it.infog.psiche.ui.git.GitControls;
import it.infog.psiche.ui.notes.NotesTransfer;
import javafx.stage.Window;

import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Synchronize notes for the open book: puts its notes into Git when the author turns it on in Book properties, keeps
 * them there as the book opens, and readies Synchronize for notes another computer put into Git: this computer's own
 * make way and come back merged, and a note both computers changed is kept twice. After a Synchronize, tells the
 * author once that this computer's notes were merged, and commits them if another computer has just started to
 * synchronize them.
 */
final class BookNotesSync {

    private static final String BRING_IN_NOTES = "Bring this computer's notes into Git";
    private static final String MERGED_TITLE = "Notes merged";
    private static final String MERGED = "Another computer has started to synchronize this book's notes. This "
            + "computer's notes are merged with them: a note changed on both computers is kept twice, the other "
            + "version beside it with a red band.\n\nThis computer's notes as they were are in \"%s\", next to the "
            + "book's folder.";

    private final GitControls gitControls;
    private final NotesTransfer notesTransfer;
    private final ErrorReporter errors;
    private final Supplier<Window> window;

    private BookFolder book;
    private NotesSetAside aside;

    BookNotesSync(GitControls gitControls, NotesTransfer notesTransfer, ErrorReporter errors,
                  Supplier<Window> window) {

        this.gitControls = gitControls;
        this.notesTransfer = notesTransfer;
        this.errors = errors;
        this.window = window;
    }

    /**
     * Readies {@code opened}, whose notes are on their board already, and its {@code repository}, if it has one: a
     * synchronized book whose {@code .gitignore} keeps the notes out again, as an old copy of it may bring back, has
     * them put back into Git; Synchronize learns how to set this computer's notes aside and how to keep both versions
     * of a note.
     */
    void opened(BookFolder opened, BookRepository repository) {

        book = opened;
        aside = null;
        if (repository == null)
            return;

        if (opened.notesSynchronized())
            notesTransfer.readyForGit(() -> gitControls.track(NoteStore.GIT_IGNORE, NoteStore.SYNCHRONIZED_GIT_IGNORE,
                    opened.notesDir(), NotesSection.SYNCHRONIZE_NOTES));

        aside = notesTransfer.setAsideForSync(opened).orElse(null);
        if (aside != null)
            repository.clearTheWay(new UntrackedFolder(opened.notesDir(), aside::setAside, aside::bringBack));
        notesTransfer.conflictCopies().ifPresent(copier ->
                repository.keepBothVersions(new ConflictCopies(opened.notesDir(), copier)));
    }

    /** Forgets the book that closed. */
    void closed() {

        book = null;
        aside = null;
    }

    /**
     * Puts the open book's notes into Git from now on, as the author chose in Book properties: keeps it in the book's
     * properties, readies the notes, then commits them with {@code .gitignore} and the properties, on the Git thread.
     */
    void turnOn() {

        try {
            book.synchronizeNotes();
        } catch (UncheckedIOException e) {
            errors.report("Cannot save the book properties", e);
            return;
        }

        BookFolder synced = book;
        notesTransfer.readyForGit(() -> gitControls.bringIntoGit(NoteStore.GIT_IGNORE,
                NoteStore.SYNCHRONIZED_GIT_IGNORE, synced.notesDir(), List.of(synced.propertiesFile()),
                NotesSection.SYNCHRONIZE_NOTES));
    }

    /**
     * After a Synchronize: tells the author once if this computer's notes made way for those another computer put
     * into Git, and were merged with them; and, if that computer has just started to synchronize the notes, readies
     * this computer's and commits them, so they travel too.
     */
    void synchronizedBook() {

        if (book == null)
            return;

        Optional<Path> backup = aside == null ? Optional.empty() : aside.takeBackup();
        backup.ifPresent(zip -> Dialogs.inform(window.get(), MERGED_TITLE, MERGED.formatted(zip.getFileName())));

        if (!book.notesSynchronized() || notesTransfer.notesSynchronized())
            return;

        BookFolder synced = book;
        notesTransfer.readyForGit(() -> gitControls.commitChangeIfAny(BRING_IN_NOTES, List.of(synced.notesDir())));
    }
}
