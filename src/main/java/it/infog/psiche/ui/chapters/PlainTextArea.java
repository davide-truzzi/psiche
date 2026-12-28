package it.infog.psiche.ui.chapters;

import it.infog.psiche.markdown.Footnotes;
import it.infog.psiche.markdown.TextBlocks;
import it.infog.psiche.markdown.model.TextEdit;
import it.infog.psiche.markdown.model.TextRange;
import javafx.scene.control.IndexRange;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.fxmisc.richtext.StyleClassedTextArea;
import org.fxmisc.richtext.model.StyledDocument;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import java.util.function.Supplier;

/**
 * The text, cut, copied and pasted as plain text, from the menu and the keys alike. RichTextFX's own copy also
 * puts its styled text on the clipboard, which JavaFX hands back in a form its paste cannot read; and here the
 * styles come from the text itself, so plain text is all a copy needs. Pasted line breaks become the editor's.
 * <p>
 * It can keep blocks, as Default mode keeps links and image lines: the author's edits go as {@link TextBlocks} says,
 * refused inside a block and widened over part of one, and a caret with no selection that a key or a click puts
 * inside one goes to its edge; a click inside a line block, as an image line or a scene break with its blank lines,
 * puts it there at once, as the button goes down. An edit that removes a block may take parts of it elsewhere too,
 * as a footnote's reference takes its note: see {@link #setWidening}. Every edit ends in {@link #replace}, but
 * moving the selection by dragging it; the app's own edits, and Undo and Redo, go through {@link #freely}.
 * <p>
 * The Insert key switches RichTextFX's overwriting on only if Preferences allow it: see {@link #setOverwriteAllowed}.
 */
final class PlainTextArea extends StyleClassedTextArea {

    // Insert alone, which RichTextFX takes to switch overwriting on and off.
    private static final KeyCombination INSERT = new KeyCodeCombination(KeyCode.INSERT);

    private Supplier<List<TextRange>> blocks = List::of;
    private Supplier<List<TextRange>> lineBlocks = List::of;
    private Widening widening = Widening.NONE;
    private Copying copying = Copying.PLAIN;
    private Pasting pasting = Pasting.PLAIN;
    // True while an edit of the app's own runs, which no block refuses.
    private boolean free;
    // Where the caret was before the key being handled, to tell which way it moved.
    private int caretBeforeKey;
    // True if Preferences let the Insert key switch overwriting on.
    private boolean overwriteAllowed;

    PlainTextArea() {

        addEventFilter(KeyEvent.KEY_PRESSED, event -> caretBeforeKey = getCaretPosition());
        // Insert, without the preference, can only switch overwriting off.
        addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (INSERT.match(event) && !overwriteAllowed && !isOverwriteMode())
                event.consume();
        });
        addEventFilter(MouseEvent.MOUSE_PRESSED, this::mousePressed);
        // Handlers, which run after the area's own have moved the caret.
        addEventHandler(KeyEvent.KEY_PRESSED, event -> snapCaret(caret ->
                TextBlocks.caret(blocks.get(), caret, caret > caretBeforeKey)));
        // On release, so a drag that starts inside a block selects from there.
        addEventHandler(MouseEvent.MOUSE_RELEASED, event -> {
            if (event.getButton() == MouseButton.PRIMARY && event.getClickCount() == 1)
                snapCaret(caret -> TextBlocks.nearestEdge(blocks.get(), caret));
        });
    }

    /** Keeps the parts {@code blocks} gives, in order, as blocks; with none, the text is free to edit anywhere. */
    void setBlocks(Supplier<List<TextRange>> blocks) {

        this.blocks = blocks;
    }

    /**
     * Keeps the parts {@code lineBlocks} gives, in order, among the blocks, as whole lines: a click inside one puts the
     * caret at its nearer edge as the button goes down, rather than under the pointer until it is released, and starts
     * no selection there.
     */
    void setLineBlocks(Supplier<List<TextRange>> lineBlocks) {

        this.lineBlocks = lineBlocks;
    }

    /**
     * Widens the author's edits that remove a block, as {@code widening} says, so its parts elsewhere go too; with
     * none, an edit goes as the blocks alone say.
     */
    void setWidening(Widening widening) {

        this.widening = widening;
    }

    /**
     * Copies the selection as {@code copying} gives it, and pastes as {@code pasting} says, so the parts of blocks
     * elsewhere go along, as a footnote's note with its reference; with none, plain text is copied and pasted as it is.
     */
    void setClipboard(Copying copying, Pasting pasting) {

        this.copying = copying;
        this.pasting = pasting;
    }

    /**
     * Lets the Insert key switch overwriting on and off, where typing replaces the character after the caret, or only
     * off, as it is switched off at once, so a key pressed by mistake cannot start it.
     */
    void setOverwriteAllowed(boolean allowed) {

        overwriteAllowed = allowed;
        // RichTextFX's own Insert key is the only way to switch overwriting off.
        if (!allowed && isOverwriteMode())
            fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.INSERT, false, false, false, false));
    }

    /** True while an edit of the app's own runs, as a chapter's text shown, a formatting or an Undo. */
    boolean isAppEdit() {

        return free;
    }

    /** Runs {@code edit}, an edit of the app's own, which blocks do not refuse or widen. */
    void freely(Runnable edit) {

        free = true;
        try {
            edit.run();
        } finally {
            free = false;
        }
    }

    @Override
    public void replace(int start, int end,
                        StyledDocument<Collection<String>, String, Collection<String>> replacement) {

        if (free) {
            super.replace(start, end, replacement);
            return;
        }

        allowed(start, end).ifPresent(range -> {
            // Footnotes are written with these, which an edit must remove for a block's other parts to go with it.
            Optional<TextEdit> wider = range.start() < range.end()
                    && getText(range.start(), range.end()).contains(Footnotes.LABEL_OPENING)
                    ? widening.widen(getText(), range.start(), range.end(), replacement.getText())
                    : Optional.empty();
            if (wider.isPresent())
                applyWhole(wider.get());
            else
                super.replace(range.start(), range.end(), replacement);
        });
    }

    /** Moves the selection, dragged to {@code position}, unless that would cut into a block or drop it inside one. */
    @Override
    public void moveSelectedText(int position) {

        IndexRange selection = getSelection();
        boolean whole = allowed(selection.getStart(), selection.getEnd())
                .filter(range -> range.start() == selection.getStart() && range.end() == selection.getEnd())
                .isPresent();
        if (free || whole && allowed(position, position).isPresent()) {
            super.moveSelectedText(position);
            return;
        }

        moveTo(TextBlocks.nearestEdge(blocks.get(), position));
    }

    @Override
    public void undo() {

        freely(super::undo);
    }

    @Override
    public void redo() {

        freely(super::redo);
    }

    /** Cuts the selection, widened first over the blocks it covers part of, so the clipboard has what is removed. */
    @Override
    public void cut() {

        IndexRange selection = getSelection();
        allowed(selection.getStart(), selection.getEnd()).ifPresent(range -> selectRange(range.start(), range.end()));
        copy();
        replaceSelection("");
    }

    @Override
    public void copy() {

        if (getSelection().getLength() == 0)
            return;

        ClipboardContent content = new ClipboardContent();
        content.putString(copying.copied(getText(), getSelection().getStart(), getSelection().getEnd()));
        Clipboard.getSystemClipboard().setContent(content);
    }

    @Override
    public void paste() {

        String text = Clipboard.getSystemClipboard().getString();
        if (text == null)
            return;

        String pasted = text.replace("\r\n", "\n").replace('\r', '\n');
        Optional<TextRange> range = allowed(getSelection().getStart(), getSelection().getEnd());
        Optional<TextEdit> edit = range.flatMap(found -> pasting.pasted(getText(), found.start(), found.end(), pasted));
        if (edit.isPresent())
            applyWhole(edit.get());
        else
            replaceSelection(pasted);
    }

    /** Applies {@code edit} as one change, which a single Undo takes back, the caret where it says. */
    private void applyWhole(TextEdit edit) {

        freely(() -> replaceText(edit.start(), edit.end(), edit.replacement()));
        moveTo(edit.selectionStart());
    }

    /**
     * A click inside a line block puts the caret at its nearer edge at once. A double-click elsewhere selects the word
     * at the caret, which the first click's release took to a block's edge: back under the pointer first, so a word of
     * a link's text can be selected to copy.
     */
    private void mousePressed(MouseEvent event) {

        if (event.getButton() != MouseButton.PRIMARY || event.isShiftDown())
            return;

        int position = hit(event.getX(), event.getY()).getInsertionIndex();
        if (TextBlocks.inside(lineBlocks.get(), position).isPresent()) {
            // What the area's own press does: the focus, and Up and Down to go on from the new caret's column.
            requestFocus();
            getCaretSelectionBind().clearTargetOffset();
            moveTo(TextBlocks.nearestEdge(lineBlocks.get(), position));
            event.consume();
        } else if (event.getClickCount() > 1)
            moveTo(position);
    }

    private Optional<TextRange> allowed(int start, int end) {

        return TextBlocks.edit(getText(), blocks.get(), start, end);
    }

    /** Moves a caret with no selection to where {@code snapped} says, if it says elsewhere. */
    private void snapCaret(IntUnaryOperator snapped) {

        if (getSelection().getLength() > 0)
            return;

        int caret = getCaretPosition();
        int snappedCaret = snapped.applyAsInt(caret);
        if (snappedCaret != caret)
            moveTo(snappedCaret);
    }

    /** Widens an edit by the author over parts of blocks elsewhere in the text; empty to leave it as it is. */
    @FunctionalInterface
    interface Widening {
        Widening NONE = (text, start, end, replacement) -> Optional.empty();

        Optional<TextEdit> widen(String text, int start, int end, String replacement);
    }

    /** What a copy of the text from {@code start} to {@code end} puts on the clipboard. */
    @FunctionalInterface
    interface Copying {
        Copying PLAIN = String::substring;

        String copied(String text, int start, int end);
    }

    /** The edit that pastes {@code pasted} in place of {@code start} to {@code end}; empty to paste it as it is. */
    @FunctionalInterface
    interface Pasting {
        Pasting PLAIN = (text, start, end, pasted) -> Optional.empty();

        Optional<TextEdit> pasted(String text, int start, int end, String pasted);
    }
}
