package it.infog.psiche.git;

import it.infog.psiche.git.model.ConflictCopies;
import it.infog.psiche.git.model.SyncReport;
import it.infog.psiche.notes.NoteConflicts;
import it.infog.psiche.notes.NoteStore;
import it.infog.psiche.notes.model.Note;
import it.infog.psiche.notes.model.NoteLayout;
import it.infog.psiche.notes.model.enums.NoteColor;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.transport.RefSpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Both devices synchronize the book's notes and change the same note: Synchronize keeps this device's note, and adds
 * the other device's version beside it as a note of its own when the two changed its text or its file.
 */
class NoteConflictsTest extends GitBookTest {

    private static final String CHAPTER = "01-departure";
    private static final NoteLayout LAYOUT = new NoteLayout(40, 60, 220, 160, 1, NoteColor.PAPER);

    private Git other;
    private NoteStore here;
    private NoteStore there;
    private Note shared;

    @BeforeEach
    void bothDevicesSynchronizeTheSameNote() throws Exception {

        write("chapters/" + CHAPTER + ".md", DEPARTURE);
        write(".gitignore", String.join("\n", NoteStore.SYNCHRONIZED_GIT_IGNORE) + "\n");
        here = new NoteStore(bookRoot.resolve("notes"));
        shared = here.create(CHAPTER, LAYOUT);
        here.saveText(CHAPTER, shared.id(), "Marco lies about the letter.");
        commitAll("First draft");

        Path backup = Files.createDirectories(tempDir.resolve("Backup"));
        String saved = repository.remote().connect(folder(backup));
        repository.push(Optional.empty(), Duration.ZERO);
        Path device = tempDir.resolve("other-device");
        other = Git.cloneRepository().setURI(saved).setDirectory(device.toFile()).call();
        there = new NoteStore(device.resolve("notes"));
        repository.keepBothVersions(new ConflictCopies(bookRoot.resolve("notes"), new NoteConflicts(here)));
    }

    @AfterEach
    void closeTheOtherDevice() {

        other.close();
    }

    @Test
    void aNoteWhoseTextBothDevicesChangedIsKeptTwiceTheOtherDevicesVersionTaggedBesideIt() throws Exception {

        there.saveText(CHAPTER, shared.id(), "Marco tells the truth.");
        sendFromTheOtherDevice();
        here.saveText(CHAPTER, shared.id(), "Marco lies about the letter, twice.");
        commitAll("Here");

        SyncReport report = repository.synchronize(Optional.empty(), Duration.ZERO);

        List<Note> notes = here.notes(CHAPTER);
        assertThat(notes).extracting(Note::text, Note::duplicateOnImport).containsExactlyInAnyOrder(
                tuple("Marco lies about the letter, twice.", false),
                tuple("Marco tells the truth.", true));
        Note copy = notes.stream().filter(Note::duplicateOnImport).findFirst().orElseThrow();
        assertThat(copy.id()).isNotEqualTo(shared.id());
        assertThat(copy.layout().x()).isGreaterThan(LAYOUT.x());
        assertThat(report.conflicts()).isEmpty();
        assertThat(report.copies()).containsExactly(bookRoot.resolve("notes").resolve(CHAPTER).resolve(copy.id()));
        assertThat(git.status().call().isClean()).isTrue();
    }

    @Test
    void aNoteBothDevicesMovedStaysOneNoteWhereThisDevicePutIt() throws Exception {

        NoteLayout mine = new NoteLayout(300, 60, 220, 160, 1, NoteColor.PAPER);
        there.saveLayout(CHAPTER, shared.id(), new NoteLayout(40, 400, 220, 160, 1, NoteColor.PAPER));
        sendFromTheOtherDevice();
        here.saveLayout(CHAPTER, shared.id(), mine);
        commitAll("Here");

        SyncReport report = repository.synchronize(Optional.empty(), Duration.ZERO);

        assertThat(here.notes(CHAPTER)).extracting(Note::id, Note::layout).containsExactly(tuple(shared.id(), mine));
        assertThat(report.copies()).isEmpty();
        assertThat(report.conflicts()).isEmpty();
    }

    @Test
    void aNoteWhoseFileBothDevicesReplacedIsKeptTwice() throws Exception {

        Path ours = Files.writeString(tempDir.resolve("map.txt"), "The harbour, from the north.");
        Path theirs = Files.writeString(tempDir.resolve("map-there.txt"), "The harbour, from the hill.");
        here.attach(CHAPTER, shared.id(), ours, (copied, total) -> {});
        commitAll("A map");
        repository.push(Optional.empty(), Duration.ZERO);
        other.pull().call();

        there.attach(CHAPTER, shared.id(), theirs, (copied, total) -> {});
        sendFromTheOtherDevice();
        Files.writeString(tempDir.resolve("map.txt"), "The harbour, from the sea.");
        here.attach(CHAPTER, shared.id(), ours, (copied, total) -> {});
        commitAll("Here");

        repository.synchronize(Optional.empty(), Duration.ZERO);

        assertThat(here.notes(CHAPTER)).extracting(note -> Files.readString(note.attachment().orElseThrow()))
                .containsExactlyInAnyOrder("The harbour, from the sea.", "The harbour, from the hill.");
    }

    @Test
    void aNoteDeletedHereAndChangedThereComesBackAsTheOtherDevicesVersion() throws Exception {

        there.saveText(CHAPTER, shared.id(), "Marco tells the truth.");
        sendFromTheOtherDevice();
        here.binNote(CHAPTER, shared.id());
        commitAll("Here");

        repository.synchronize(Optional.empty(), Duration.ZERO);

        assertThat(here.notes(CHAPTER)).extracting(Note::text, Note::duplicateOnImport)
                .containsExactly(tuple("Marco tells the truth.", true));
    }

    @Test
    void aChapterBothDevicesChangedIsStillACopyOfItsOwn() throws Exception {

        commitAndPush(other, "chapters/" + CHAPTER + ".md", "Marco left at dawn.\n", BookRepository.REMOTE);
        write("chapters/" + CHAPTER + ".md", "Marco left at dusk.\n");
        commitAll("Here");

        SyncReport report = repository.synchronize(Optional.empty(), Duration.ZERO);

        assertThat(report.conflicts()).hasSize(1);
        assertThat(report.copies()).isEmpty();
    }

    /** Commits all the other device's changes and sends them, as its Synchronize would. */
    private void sendFromTheOtherDevice() throws Exception {

        other.add().addFilepattern(".").call();
        other.add().addFilepattern(".").setUpdate(true).call();
        other.commit().setMessage("From the other device").call();
        other.push().setRemote(BookRepository.REMOTE).setRefSpecs(new RefSpec("HEAD:refs/heads/" + BRANCH)).call();
    }
}
