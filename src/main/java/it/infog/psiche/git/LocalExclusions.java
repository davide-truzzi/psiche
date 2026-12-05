package it.infog.psiche.git;

import it.infog.psiche.git.exceptions.GitCommandException;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.RmCommand;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.lib.Constants;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * The files of a folder of the book too large for Git, kept out of it on this computer only: listed in the repository's
 * own {@code info/exclude}, which is never committed, between two marking lines that Psiche rewrites whole each time,
 * as files move and come and go. A large file Git already tracks, such as a small file replaced by a large one of the
 * same name, is taken out of the index, and stays on disk. Files whose path has a part starting with a dot are
 * Psiche's own work and left out.
 */
final class LocalExclusions {

    static final String BEGIN = "# Psiche: files too large for Git, on this computer only";
    static final String END = "# end of Psiche's files";

    // What gitignore reads as a pattern, rather than a letter of the name, unless a backslash comes before it.
    private static final String SPECIAL = "\\*?[";

    private final Git git;
    private final Path workTree;
    private final Path folder;
    private final long limit;

    /** @param limit the largest size Git takes, in bytes; larger files of {@code folder} stay out */
    LocalExclusions(Git git, Path folder, long limit) {

        this.git = git;
        this.workTree = git.getRepository().getWorkTree().toPath().toAbsolutePath().normalize();
        this.folder = folder.toAbsolutePath().normalize();
        this.limit = limit;
    }

    /**
     * Lists the folder's files over the limit in {@code info/exclude}, in place of those listed before, and takes out
     * of the index any of them Git tracks.
     *
     * @throws UncheckedIOException if the folder cannot be read or {@code info/exclude} written
     * @throws GitCommandException if a tracked file cannot be taken out of the index
     */
    void refresh() {

        List<String> large = largeFiles();
        writeExclude(large.stream().map(LocalExclusions::pattern).toList());
        untrack(large);
    }

    /** The folder's files over the limit, as Git names them, in order. */
    private List<String> largeFiles() {

        if (!Files.isDirectory(folder))
            return List.of();

        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(Files::isRegularFile)
                    .filter(file -> StreamSupport.stream(folder.relativize(file).spliterator(), false)
                            .noneMatch(part -> part.toString().startsWith(".")))
                    .filter(this::isLarge)
                    .map(file -> BookRepository.repositoryPath(git.getRepository(), file))
                    .sorted()
                    .toList();
        } catch (IOException | UncheckedIOException e) {
            throw new UncheckedIOException("Cannot look for large files in " + folder, asIOException(e));
        }
    }

    private boolean isLarge(Path file) {

        try {
            return Files.size(file) > limit;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Puts {@code patterns} between the marking lines of {@code info/exclude}, or no marking lines if none. */
    private void writeExclude(List<String> patterns) {

        Path exclude = git.getRepository().getDirectory().toPath().resolve(Constants.INFO_EXCLUDE);
        try {
            List<String> lines = Files.exists(exclude)
                    ? Files.readAllLines(exclude, StandardCharsets.UTF_8)
                    : List.of();

            //the author's own lines, then Psiche's
            List<String> written = new ArrayList<>();
            boolean ours = false;
            for (String line : lines) {
                if (line.equals(BEGIN))
                    ours = true;
                else if (line.equals(END))
                    ours = false;
                else if (!ours)
                    written.add(line);
            }
            if (!patterns.isEmpty()) {
                written.add(BEGIN);
                written.addAll(patterns);
                written.add(END);
            }

            if (written.equals(lines))
                return;

            Files.createDirectories(exclude.getParent());
            Files.writeString(exclude, written.isEmpty() ? "" : String.join("\n", written) + "\n",
                    StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot update " + exclude, e);
        }
    }

    /** Takes {@code paths} out of the index if they are in it; the files stay on disk. */
    private void untrack(List<String> paths) {

        try {
            DirCache index = git.getRepository().readDirCache();
            List<String> tracked = paths.stream().filter(path -> index.findEntry(path) >= 0).toList();
            if (tracked.isEmpty())
                return;

            RmCommand rm = git.rm().setCached(true);
            tracked.forEach(rm::addFilepattern);
            rm.call();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the index of " + workTree, e);
        } catch (GitAPIException e) {
            throw new GitCommandException("git rm --cached failed: " + e.getMessage(), e);
        }
    }

    /**
     * The line of {@code info/exclude} that matches the file at {@code path} and no other: anchored at the book's root,
     * with a backslash before each character gitignore would read as a pattern, and before a space at the end.
     */
    static String pattern(String path) {

        StringBuilder line = new StringBuilder("/");
        for (char c : path.toCharArray()) {
            if (SPECIAL.indexOf(c) >= 0)
                line.append('\\');
            line.append(c);
        }
        if (line.charAt(line.length() - 1) == ' ')
            line.insert(line.length() - 1, '\\');

        return line.toString();
    }

    private static IOException asIOException(Exception e) {

        return e instanceof UncheckedIOException unchecked ? unchecked.getCause() : (IOException) e;
    }
}
