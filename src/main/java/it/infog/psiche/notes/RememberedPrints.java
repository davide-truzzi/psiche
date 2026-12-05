package it.infog.psiche.notes;

import it.infog.psiche.common.PropertiesFiles;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static it.infog.psiche.notes.NoteFolders.subfolders;

/**
 * The fingerprints each note had at its last export or import on this computer, which {@link ArchiveImport} compares
 * to tell which side changed it since: this computer's own knowledge, so they are kept in {@value #FILE}, at the root
 * of {@code notes/}, by note id, and never in a note's own files, which may travel to other computers with Git.
 * Its name starts with a dot, so the notes never list it, an export leaves it out, and Git ignores it.
 */
final class RememberedPrints {

    static final String FILE = ".prints.properties";

    private static final Logger log = LoggerFactory.getLogger(RememberedPrints.class);
    private static final String COMMENT = "Each note's fingerprints at its last export or import on this computer";
    private static final String CONTENT_SUFFIX = ".content";
    private static final String LAYOUT_SUFFIX = ".layout";

    private final Path file;
    private final Properties prints;

    private RememberedPrints(Path file, Properties prints) {

        this.file = file;
        this.prints = prints;
    }

    /**
     * The fingerprints remembered for the notes of {@code store}. A note that still keeps its own in its properties,
     * as before 0.10.0, has them moved here, unless this file already has some for its id; the file is then saved.
     */
    static RememberedPrints read(NoteStore store) {

        Path root = store.root();
        RememberedPrints remembered = new RememberedPrints(root.resolve(FILE),
                PropertiesFiles.readLeniently(root.resolve(FILE)));
        boolean moved = false;
        for (Path folder : subfolders(root))
            for (Path note : subfolders(folder))
                moved |= remembered.moveFrom(store, note);

        if (moved)
            remembered.save();
        return remembered;
    }

    /** The fingerprint of the note's content at its last export or import here; blank if it had none. */
    String content(String id) {

        return prints.getProperty(id + CONTENT_SUFFIX, "");
    }

    /** The fingerprint of the note's place, size, colour and pin at its last export or import here; blank if none. */
    String layout(String id) {

        return prints.getProperty(id + LAYOUT_SUFFIX, "");
    }

    /** Remembers {@code content} and {@code layout} as the note's fingerprints; written by {@link #save}. */
    void remember(String id, String content, String layout) {

        prints.setProperty(id + CONTENT_SUFFIX, content);
        prints.setProperty(id + LAYOUT_SUFFIX, layout);
    }

    /**
     * Writes the fingerprints to {@value #FILE}; nothing while the book has no {@code notes/}.
     *
     * @throws UncheckedIOException if the file cannot be written; it is then as it was
     */
    void save() {

        if (Files.isDirectory(file.getParent()))
            PropertiesFiles.write(file, prints, COMMENT);
    }

    /** Moves the fingerprints the note in {@code folder} keeps in its properties here. @return true if it had any */
    private boolean moveFrom(NoteStore store, Path folder) {

        Properties properties = PropertiesFiles.readLeniently(folder.resolve(NoteFolders.PROPERTIES_FILE));
        if (!NotePrints.hasFormerKeys(properties))
            return false;

        String id = folder.getFileName().toString();
        if (content(id).isEmpty())
            remember(id, properties.getProperty(NotePrints.FORMER_CONTENT_KEY, ""),
                    properties.getProperty(NotePrints.FORMER_LAYOUT_KEY, ""));
        try {
            store.updateProperties(folder, NotePrints::forget);
        } catch (UncheckedIOException e) {
            // Remembered here all the same: an import compares this file, never the note's own keys.
            log.warn("Cannot take the fingerprints out of the note in {}", folder, e);
        }
        return true;
    }
}
