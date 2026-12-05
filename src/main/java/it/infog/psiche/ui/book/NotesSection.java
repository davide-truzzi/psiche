package it.infog.psiche.ui.book;

import it.infog.psiche.notes.NoteStore;
import it.infog.psiche.ui.common.Controls;
import it.infog.psiche.ui.common.Dialogs;

import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TitledPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/**
 * The Notes section of Book properties: Synchronize notes, which puts the book's notes into Git, with a warning about
 * what that costs. Once saved it cannot be undone, so the box then stays ticked and disabled; turning it on asks the
 * author to confirm. Disabled, as the Remote repository section is, for a book without Git.
 */
final class NotesSection {

    /** The option's name, on its box, on the button that confirms it, and as the message of the commit it makes. */
    static final String SYNCHRONIZE_NOTES = "Synchronize notes";

    private static final String WARNING = ("Notes and their files go into the book's history and travel with "
            + "Synchronize. Pictures, audio, video and other large files make the history heavy, more so each time "
            + "they change: every version stays in it for good, on every computer. Files over %d MB stay on this "
            + "computer only. Use this option with care: it cannot be turned off.")
            .formatted(NoteStore.GIT_FILE_LIMIT_MB);
    private static final String SYNCHRONIZED = ("Notes are synchronized with the book. Files over %d MB stay on the "
            + "computer they were attached on; Export notes takes them to another.")
            .formatted(NoteStore.GIT_FILE_LIMIT_MB);
    private static final String CONFIRM = ("Synchronize notes cannot be turned off. The notes, and their files up to "
            + "%d MB, stay in the book's history for good.").formatted(NoteStore.GIT_FILE_LIMIT_MB);
    private static final ButtonType SYNCHRONIZE = new ButtonType(SYNCHRONIZE_NOTES, ButtonData.OK_DONE);

    private final CheckBox synchronize = new CheckBox(SYNCHRONIZE_NOTES);
    private final boolean inGit;
    private final boolean synchronizedAlready;

    /**
     * @param inGit               true if the book has a Git repository
     * @param synchronizedAlready true if the book's notes go into Git already
     */
    NotesSection(boolean inGit, boolean synchronizedAlready) {

        this.inGit = inGit;
        this.synchronizedAlready = synchronizedAlready;
        synchronize.setSelected(synchronizedAlready);
    }

    /** True if the box is ticked: the book's notes go into Git, from before or from now on. */
    boolean synchronizeNotes() {

        return synchronize.isSelected();
    }

    /**
     * True if the form may be saved: always, but when the box was just ticked and the author, asked that it cannot be
     * undone, cancels.
     */
    boolean readyToSave(Window owner) {

        if (synchronizedAlready || !synchronize.isSelected())
            return true;

        return Dialogs.choose(owner, "Synchronize this book's notes?", CONFIRM, ButtonType.CANCEL, SYNCHRONIZE)
                .filter(SYNCHRONIZE::equals)
                .isPresent();
    }

    TitledPane node() {

        Label about = Controls.hint(synchronizedAlready ? SYNCHRONIZED : WARNING);
        about.setWrapText(true);
        about.setMinHeight(Region.USE_PREF_SIZE);
        about.getStyleClass().add("notes-section-text");
        synchronize.setDisable(synchronizedAlready);

        VBox content = new VBox(synchronize, about);
        content.getStyleClass().add("notes-section-content");
        TitledPane section = new TitledPane("Notes", content);
        section.getStyleClass().add("notes-section");
        section.setCollapsible(false);
        section.setDisable(!inGit);
        return section;
    }
}
