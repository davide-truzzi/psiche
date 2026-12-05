package it.infog.psiche.git;

import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Files too large for Git kept out of it on this computer only, through the repository's {@code info/exclude}. */
class LocalExclusionsTest extends GitBookTest {

    // Small enough for files a test writes in a moment.
    private static final long LIMIT = 10;
    private static final String LARGE = "more than ten bytes";

    @Test
    void aLargeFileStaysOutOfTheCommitAndOnDiskAndTheOthersGoIn() throws Exception {
        write("chapters/01-alba.md", DEPARTURE);
        write("notes/01-alba/20261205-0930-ab12/note.md", "Small.");
        write("notes/01-alba/20261205-0930-ab12/film.mp4", LARGE);
        repository.keepLargeFilesLocal(bookRoot.resolve("notes"), LIMIT);

        repository.commit("First draft");

        assertThat(filesIn(lastCommit())).containsExactlyInAnyOrder("chapters/01-alba.md",
                "notes/01-alba/20261205-0930-ab12/note.md");
        assertThat(bookRoot.resolve("notes/01-alba/20261205-0930-ab12/film.mp4")).exists();
        assertThat(repository.isCommitted()).isTrue();
        assertThat(exclude()).contains(LocalExclusions.BEGIN, "/notes/01-alba/20261205-0930-ab12/film.mp4",
                LocalExclusions.END);
    }

    @Test
    void aTrackedFileThatGrowsTooLargeLeavesGitButNotTheDisk() throws Exception {
        write("chapters/01-alba.md", DEPARTURE);
        write("notes/01-alba/20261205-0930-ab12/map.png", "small");
        commitAll("First draft");
        write("notes/01-alba/20261205-0930-ab12/map.png", LARGE);
        repository.keepLargeFilesLocal(bookRoot.resolve("notes"), LIMIT);

        repository.commit("A larger map");

        assertThat(filesIn(lastCommit())).containsExactly("chapters/01-alba.md");
        assertThat(bookRoot.resolve("notes/01-alba/20261205-0930-ab12/map.png")).hasContent(LARGE);
        assertThat(repository.isCommitted()).isTrue();
    }

    @Test
    void theListFollowsTheFilesAndLeavesTheAuthorsOwnLinesAlone() throws Exception {
        write(".git/info/exclude", "# the author's own\n*.bak\n");
        write("notes/01-alba/20261205-0930-ab12/film.mp4", LARGE);
        repository.keepLargeFilesLocal(bookRoot.resolve("notes"), LIMIT);
        repository.isCommitted();

        move("notes/01-alba", "notes/01-alba-del-2026-12-05-10-00-00");
        repository.isCommitted();
        String moved = exclude();
        Files.delete(bookRoot.resolve("notes/01-alba-del-2026-12-05-10-00-00/20261205-0930-ab12/film.mp4"));
        repository.isCommitted();

        assertThat(moved).isEqualTo("""
                # the author's own
                *.bak
                %s
                /notes/01-alba-del-2026-12-05-10-00-00/20261205-0930-ab12/film.mp4
                %s
                """.formatted(LocalExclusions.BEGIN, LocalExclusions.END));
        assertThat(exclude()).isEqualTo("# the author's own\n*.bak\n");
    }

    @Test
    void aNameWithPatternCharactersKeepsOutThatFileAlone() throws Exception {
        write("notes/01-alba/20261205-0930-ab12/scena [1]*.mov", LARGE);
        write("notes/01-alba/20261205-0930-ab12/scena 1x.mov", "small");
        write("notes/01-alba/20261205-0930-cd34/trailing ", LARGE);
        write("notes/01-alba/20261205-0930-cd34/trailing", "small");
        repository.keepLargeFilesLocal(bookRoot.resolve("notes"), LIMIT);

        repository.commit("Notes");

        assertThat(filesIn(lastCommit())).containsExactlyInAnyOrder("notes/01-alba/20261205-0930-ab12/scena 1x.mov",
                "notes/01-alba/20261205-0930-cd34/trailing");
        assertThat(repository.isCommitted()).isTrue();
    }

    @Test
    void psichesOwnDotFilesAreNeverListed() throws Exception {
        write("notes/01-alba/.import-42/20261205-0930-ab12/film.mp4", LARGE);
        write("notes/01-alba/20261205-0930-ab12/.film.mp4123.tmp", LARGE);
        repository.keepLargeFilesLocal(bookRoot.resolve("notes"), LIMIT);

        repository.isCommitted();

        assertThat(bookRoot.resolve(".git/info/exclude")).satisfiesAnyOf(
                exclude -> assertThat(exclude).doesNotExist(),
                exclude -> assertThat(exclude).content().doesNotContain(LocalExclusions.BEGIN));
    }

    private String exclude() throws IOException {
        return Files.readString(bookRoot.resolve(".git/info/exclude"));
    }

    private RevCommit lastCommit() throws Exception {
        return git.log().setMaxCount(1).call().iterator().next();
    }

    private List<String> filesIn(RevCommit commit) throws IOException {
        List<String> files = new ArrayList<>();
        try (var walk = new TreeWalk(git.getRepository())) {
            walk.addTree(commit.getTree());
            walk.setRecursive(true);
            while (walk.next())
                files.add(walk.getPathString());
        }
        return files;
    }
}
