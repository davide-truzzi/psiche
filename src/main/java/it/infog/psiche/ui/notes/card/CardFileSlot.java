package it.infog.psiche.ui.notes.card;

import it.infog.psiche.notes.model.Note;

import javafx.scene.image.Image;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;

/**
 * The place under a note's text for the file it carries: the file, or, while one is copied in, how far the copy has
 * come, until the note is given the file. In a note made small, it is cut at the card's edge, never past it.
 */
final class CardFileSlot extends VBox {

    private final Runnable open;
    private final BooleanSupplier notesSynchronized;
    private AttachmentView attachment;
    // The size of the file shown when it was attached, as the note keeps it, if known.
    private long recordedSize = Note.UNKNOWN_SIZE;
    // Shown in the file's place while a file is copied into the note.
    private AttachmentView copying;

    /**
     * @param open              opens the file, on a double-click
     * @param notesSynchronized tells if the book's notes go into Git, so a file too large for it stays here only
     */
    CardFileSlot(Runnable open, BooleanSupplier notesSynchronized) {

        this.open = open;
        this.notesSynchronized = notesSynchronized;
        getStyleClass().add("note-file-slot");

        setMinHeight(0);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
    }

    /** The file shown, if any, on disk or missing. */
    Optional<Path> file() {

        return Optional.ofNullable(attachment).map(AttachmentView::file);
    }

    /**
     * Shows {@code file}, or nothing, in place of what was shown, a copy in progress included; the size recorded for
     * the file shown stays if it is the same file.
     */
    void setFile(Optional<Path> file) {

        setFile(file, file.equals(file()) ? recordedSize : Note.UNKNOWN_SIZE);
    }

    /**
     * Shows {@code file}, or nothing, in place of what was shown, a copy in progress included.
     *
     * @param recordedSize the file's size when it was attached, as the note keeps it; {@link Note#UNKNOWN_SIZE} if
     *                     not known
     */
    void setFile(Optional<Path> file, long recordedSize) {

        this.recordedSize = recordedSize;
        boolean synced = notesSynchronized.getAsBoolean();
        attachment = file.map(path -> new AttachmentView(path, recordedSize, synced, open)).orElse(null);
        copying = null;
        getChildren().setAll(file.isPresent() ? List.of(attachment) : List.of());
    }

    /** True if the file is shown as a picture, which the board draws for it. */
    boolean wantsPicture() {

        return attachment != null && attachment.hasPicture();
    }

    void showPicture(Image picture) {

        if (attachment != null)
            attachment.showPicture(picture);
    }

    /** Shows how far the copy of {@code name} into the note has come, from 0 to 1. */
    void showCopying(String name, double done) {

        if (copying == null) {
            copying = new AttachmentView(Path.of(name), Note.UNKNOWN_SIZE, false, () -> {});
            getChildren().setAll(copying);
        }
        copying.showProgress(name, done);
    }
}
