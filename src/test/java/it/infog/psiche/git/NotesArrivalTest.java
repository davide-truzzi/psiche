package it.infog.psiche.git;

import it.infog.psiche.git.model.UntrackedFolder;
import it.infog.psiche.notes.NoteStore;
import it.infog.psiche.notes.NotesSetAside;
import it.infog.psiche.notes.model.Note;
import it.infog.psiche.notes.model.NoteLayout;
import it.infog.psiche.notes.model.NotesManifest;
import it.infog.psiche.notes.model.enums.NoteColor;

import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static it.infog.psiche.common.SafeFiles.deleteTree;

/**
 * The other device starts to synchronize the book's notes, while this one keeps its own outside Git: Synchronize sets
 * this device's aside, brings in the other's, and merges this device's back.
 */
class NotesArrivalTest extends GitBookTest {

    private static final String CHAPTER = "01-departure";
    private static final NoteLayout LAYOUT = new NoteLayout(40, 60, 220, 160, 1, NoteColor.PAPER);
    private static final String SET_ASIDE = "Alba - notes before synchronizing ";
    private static final Clock MORNING = Clock.fixed(Instant.parse("2026-12-05T09:30:00Z"), ZoneOffset.UTC);
    private static final String MOMENT = "2026-12-05-09-30-00";

    private Path device;
    private Git other;
    private NoteStore here;
    private Note shared;

    @BeforeEach
    void bothDevicesHaveTheSameNoteOutsideGit() throws Exception {

        write("chapters/" + CHAPTER + ".md", DEPARTURE);
        write(".gitignore", "notes/\n");
        commitAll("First draft");
        Path backup = Files.createDirectories(tempDir.resolve("Backup"));
        String saved = repository.remote().connect(folder(backup));
        repository.push(Optional.empty(), Duration.ZERO);
        device = tempDir.resolve("other-device");
        other = Git.cloneRepository().setURI(saved).setDirectory(device.toFile()).call();

        // As an export and an import of the notes left them on both devices.
        here = new NoteStore(bookRoot.resolve("notes"));
        shared = here.create(CHAPTER, LAYOUT);
        here.saveText(CHAPTER, shared.id(), "Marco lies about the letter.");
        copyNote(shared.id());
    }

    @AfterEach
    void closeTheOtherDevice() {

        other.close();
    }

    @Test
    void withoutASetAsideThisDevicesIgnoredNotesWouldBeOverwritten() throws Exception {

        Files.writeString(device.resolve("notes").resolve(CHAPTER).resolve(shared.id()).resolve("note.md"),
                "Marco tells the truth.");
        synchronizeNotesOnTheOtherDevice();

        repository.synchronize(Optional.empty(), Duration.ZERO);

        // Git takes ignored files as expendable: this is what the set-aside is for.
        assertThat(here.notes(CHAPTER)).extracting(Note::text).containsExactly("Marco tells the truth.");
    }

    @Test
    void aNoteBothDevicesHaveAlikeStaysOneNote() throws Exception {

        synchronizeNotesOnTheOtherDevice();
        clearTheWay();

        repository.synchronize(Optional.empty(), Duration.ZERO);

        assertThat(here.notes(CHAPTER)).extracting(Note::text).containsExactly("Marco lies about the letter.");
        assertThat(tempDir.resolve(SET_ASIDE + MOMENT + ".zip")).exists();
        assertThat(tempDir.resolve(SET_ASIDE + MOMENT)).doesNotExist();
        assertThat(git.status().call().isClean()).isTrue();
    }

    @Test
    void aNoteChangedOnBothDevicesIsKeptTwiceThisDevicesVersionTagged() throws Exception {

        Files.writeString(device.resolve("notes").resolve(CHAPTER).resolve(shared.id()).resolve("note.md"),
                "Marco tells the truth.");
        here.saveText(CHAPTER, shared.id(), "Marco lies about the letter, twice.");
        synchronizeNotesOnTheOtherDevice();
        clearTheWay();

        repository.synchronize(Optional.empty(), Duration.ZERO);

        List<Note> notes = here.notes(CHAPTER);
        assertThat(notes).extracting(Note::text, Note::duplicateOnImport).containsExactlyInAnyOrder(
                tuple("Marco tells the truth.", false),
                tuple("Marco lies about the letter, twice.", true));
    }

    @Test
    void aNoteOnlyThisDeviceHasStaysToBeCommitted() throws Exception {

        Note mine = here.create(CHAPTER, LAYOUT);
        here.saveText(CHAPTER, mine.id(), "Lucia waits by the gate.");
        synchronizeNotesOnTheOtherDevice();
        clearTheWay();

        repository.synchronize(Optional.empty(), Duration.ZERO);

        assertThat(here.notes(CHAPTER)).extracting(Note::text)
                .containsExactlyInAnyOrder("Marco lies about the letter.", "Lucia waits by the gate.");
        assertThat(git.status().call().getUntracked()).anyMatch(path -> path.contains(mine.id()));
    }

    @Test
    void notesNotInTheWayAreLeftAlone() throws Exception {

        deleteTree(device.resolve("notes"));
        commitAndPush(other, ".gitignore", "notes/*/board.properties\nnotes/**/.*\n", BookRepository.REMOTE);
        clearTheWay();

        repository.synchronize(Optional.empty(), Duration.ZERO);

        assertThat(tempDir.resolve(SET_ASIDE + MOMENT + ".zip")).doesNotExist();
        assertThat(here.notes(CHAPTER)).extracting(Note::text).containsExactly("Marco lies about the letter.");
    }

    /** On the other device: notes out of .gitignore, and its notes committed and sent, as Synchronize notes does. */
    private void synchronizeNotesOnTheOtherDevice() throws Exception {

        commitAndPush(other, ".gitignore", "notes/*/board.properties\nnotes/**/.*\n", BookRepository.REMOTE);
    }

    private void clearTheWay() {

        NotesSetAside aside = new NotesSetAside(here, tempDir, SET_ASIDE,
                new NotesManifest("urn:uuid:5f1c3e9a-7d2b-4c1e-9a3f-2b8d6e4f1a07", "Alba"), MORNING);
        repository.clearTheWay(new UntrackedFolder(bookRoot.resolve("notes"), aside::setAside, aside::bringBack));
    }

    /** Copies the note {@code id} from this device's notes to the other device's, as an import would. */
    private void copyNote(String id) throws IOException {

        Path from = bookRoot.resolve("notes").resolve(CHAPTER).resolve(id);
        Path to = device.resolve("notes").resolve(CHAPTER).resolve(id);
        Files.createDirectories(to);
        try (Stream<Path> files = Files.list(from)) {
            for (Path file : files.toList())
                Files.copy(file, to.resolve(file.getFileName()));
        }
    }
}
