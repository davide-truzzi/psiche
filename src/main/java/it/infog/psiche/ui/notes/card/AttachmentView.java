package it.infog.psiche.ui.notes.card;

import it.infog.psiche.notes.NoteStore;
import it.infog.psiche.notes.model.Note;
import it.infog.psiche.notes.model.enums.FileKind;
import it.infog.psiche.ui.common.FileLabels;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The file a note carries, at the bottom of its card: an image by a picture of it as wide as the card, a PDF by a small
 * picture of its first page beside its name and size, once the board has them; any other file by an icon of its kind,
 * its name and its size; a file gone from disk as missing; a file still being copied by its progress. A double-click
 * opens it. In a book whose notes go into Git, a file too large for Git says so: "On this computer only" where it is,
 * "On another computer" where it never came, in place of missing.
 */
final class AttachmentView extends VBox {

    // A picture never makes the card taller than this, whatever the image's shape.
    private static final double PICTURE_HEIGHT = 160;
    private static final double COVER_HEIGHT = 100;

    private final Path file;
    private final FileKind kind;
    private final long recordedSize;
    private final boolean notesSynchronized;

    /**
     * @param recordedSize      the file's size when it was attached, as the note keeps it; {@link Note#UNKNOWN_SIZE}
     *                          if not known
     * @param notesSynchronized true if the book's notes go into Git
     * @param open              opens the file in the system's default program
     */
    AttachmentView(Path file, long recordedSize, boolean notesSynchronized, Runnable open) {

        this.file = file;
        this.kind = FileKind.of(file);
        this.recordedSize = recordedSize;
        this.notesSynchronized = notesSynchronized;

        getStyleClass().add("note-attachment");
        setOnMouseClicked(event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 2 && Files.exists(file))
                open.run();
        });
        showFile();
    }

    Path file() {

        return file;
    }

    /** True if the board draws this file as a picture: an image, or a PDF's first page. */
    boolean hasPicture() {

        return Files.exists(file) && (kind == FileKind.IMAGE || kind == FileKind.PDF);
    }

    /**
     * Shows {@code picture} in place of the icon: an image as wide as the card, up to {@value #PICTURE_HEIGHT} pixels
     * tall, above its name; a PDF's first page {@value #COVER_HEIGHT} pixels tall, beside its name and size.
     */
    void showPicture(Image picture) {

        ImageView view = new ImageView(picture);
        view.setPreserveRatio(true);
        view.setSmooth(true);

        if (kind == FileKind.PDF) {
            view.setFitHeight(COVER_HEIGHT);
            getChildren().setAll(fileRow(view, fileLabel(shortName() + "\n" + sizeAndPlace()), Pos.BOTTOM_LEFT));
            return;
        }

        view.fitWidthProperty().bind(widthProperty());
        view.setFitHeight(PICTURE_HEIGHT);
        getChildren().setAll(view, fileLabel(shortName()));
    }

    /** Shows how far the copy of {@code name} has come, from 0 to 1. */
    void showProgress(String name, double done) {

        Label label = fileLabel("%s · Copying… %d%%".formatted(FileLabels.shortened(name), Math.round(done * 100)));

        ProgressBar bar = new ProgressBar(done);
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.getStyleClass().add("note-copy-progress");

        getChildren().setAll(label, bar);
    }

    /**
     * An icon of the file's kind beside its name and its size; a missing file's icon and "File missing", or, for one
     * too large for Git that stayed on another computer, its kind's icon and where it is.
     */
    private void showFile() {

        if (Files.exists(file)) {
            getChildren().setAll(fileRow(FileIcons.of(kind), fileLabel(shortName() + "\n" + sizeAndPlace()),
                    Pos.CENTER_LEFT));
            return;
        }

        boolean elsewhere = NoteStore.staysOnThisComputer(notesSynchronized, recordedSize);
        Label name = fileLabel(shortName() + "\n" + (elsewhere
                ? "On another computer · " + FileLabels.readableSize(recordedSize)
                : "File missing"));
        name.getStyleClass().add(elsewhere ? "note-file-elsewhere" : "note-file-missing");
        getChildren().setAll(fileRow(elsewhere ? FileIcons.of(kind) : FileIcons.missing(), name, Pos.CENTER_LEFT));
    }

    /** The file's size, and, if it is too large for Git in a book whose notes go into it, that it stays here. */
    private String sizeAndPlace() {

        long size = size();
        String readable = size == Note.UNKNOWN_SIZE ? "" : FileLabels.readableSize(size);
        return NoteStore.staysOnThisComputer(notesSynchronized, size) ? readable + "\nOn this computer only" : readable;
    }

    /** {@code picture}, an icon or a PDF's cover, beside {@code label}. */
    private static HBox fileRow(Node picture, Label label, Pos alignment) {

        HBox row = new HBox(picture, label);
        row.getStyleClass().add("note-file-row");
        row.setAlignment(alignment);
        return row;
    }

    private static Label fileLabel(String text) {

        Label label = new Label(text);
        label.getStyleClass().add("note-file-name");
        return label;
    }

    private String shortName() {

        return FileLabels.shortened(file.getFileName().toString());
    }

    /** The file's size in bytes; {@link Note#UNKNOWN_SIZE} if it cannot be read. */
    private long size() {

        try {
            return Files.size(file);
        } catch (IOException e) {
            return Note.UNKNOWN_SIZE;
        }
    }
}
