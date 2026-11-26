package it.infog.psiche.ui.chapters;

import it.infog.psiche.markdown.BreakLines;
import it.infog.psiche.markdown.ImageLines;
import it.infog.psiche.markdown.MarkdownFormatter;
import it.infog.psiche.markdown.model.ImageLine;
import it.infog.psiche.markdown.model.TextEdit;
import it.infog.psiche.markdown.model.TextRange;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.input.Clipboard;
import javafx.scene.input.KeyCharacterCombination;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import static it.infog.psiche.ui.common.Controls.menuItem;

/**
 * The manuscript's right-click menu: Markdown formatting for the selection, each item also run by its shortcut, the
 * lists grouped under List; then Insert, with Image…, the {@link LinkActions}' Link…, the {@link NoteActions}'
 * Footnote, and Scene break and Blank paragraph, each written as a paragraph of its own after the caret's line;
 * Modify image… on an image line, Modify link… with Remove link on a link, and the note's items on a
 * footnote, shown only there (see {@link Manuscript#menuSelection}); Find…, which opens the {@link FindBar}; and the
 * editing commands the text's own menu has, which this menu replaces. Each formatting is one change, which a single
 * Undo reverts.
 */
final class FormattingMenu {

    // Formatting shortcuts, as in common word processors and Markdown editors; Shortcut is Ctrl, or ⌘ on macOS.
    private static final KeyCombination BOLD = new KeyCodeCombination(KeyCode.B, KeyCombination.SHORTCUT_DOWN);
    private static final KeyCombination ITALIC = new KeyCodeCombination(KeyCode.I, KeyCombination.SHORTCUT_DOWN);
    private static final KeyCombination STRIKETHROUGH =
            new KeyCodeCombination(KeyCode.X, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN);
    // By the sign typed, as in Word: Shortcut+= and Shortcut++, wherever a keyboard has the two signs.
    private static final KeyCombination SUBSCRIPT =
            new KeyCharacterCombination("=", KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_ANY);
    private static final KeyCombination SUPERSCRIPT =
            new KeyCharacterCombination("+", KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_ANY);
    private static final KeyCombination NUMBERED_LIST =
            new KeyCodeCombination(KeyCode.DIGIT7, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination BULLETED_LIST =
            new KeyCodeCombination(KeyCode.DIGIT8, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination QUOTE =
            new KeyCodeCombination(KeyCode.Q, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination COMMENT =
            new KeyCodeCombination(KeyCode.C, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination CLEAR_FORMATTING =
            new KeyCodeCombination(KeyCode.BACK_SLASH, KeyCombination.SHORTCUT_DOWN);
    // Heading 1 to 4 are Shortcut and the digit of their level.
    private static final List<KeyCode> HEADING_KEYS = List.of(KeyCode.DIGIT1, KeyCode.DIGIT2, KeyCode.DIGIT3,
            KeyCode.DIGIT4);

    private final Manuscript manuscript;
    private final Map<KeyCombination, Runnable> shortcuts = new LinkedHashMap<>();

    private FormattingMenu(Manuscript manuscript) {

        this.manuscript = manuscript;
    }

    /**
     * Gives {@code manuscript} the menu on a right-click, and its shortcuts while it has the focus.
     *
     * @param insertImage asks for an image and writes it into the chapter, for Insert, Image…
     * @param modifyImage shows an image line of the chapter to change, for Modify image…
     * @param links       Insert, Link…, then Modify link… and Remove link, which follow Modify image…
     * @param find        opens the find bar, for Find…
     * @param goToLine    opens the Go to line bar, for Go to line…
     *
     * @return the menu, for other parts of the editor to add to
     */
    static ContextMenu attach(Manuscript manuscript, Runnable insertImage, Consumer<ImageLine> modifyImage,
                              LinkActions links, Runnable find, Runnable goToLine) {

        FormattingMenu formatting = new FormattingMenu(manuscript);
        ContextMenu menu = formatting.menu(insertImage, modifyImage, links, find, goToLine);
        manuscript.setMenu(menu, formatting.shortcuts);
        return menu;
    }

    private ContextMenu menu(Runnable insertImage, Consumer<ImageLine> modifyImage, LinkActions links,
                             Runnable find, Runnable goToLine) {

        //formatting
        MenuItem bold = formatItem("Bold", BOLD, MarkdownFormatter::bold);
        MenuItem italic = formatItem("Italic", ITALIC, MarkdownFormatter::italic);
        MenuItem strikethrough = formatItem("Strikethrough", STRIKETHROUGH, MarkdownFormatter::strikethrough);
        MenuItem subscript = formatItem("Subscript", SUBSCRIPT, scriptFormat(MarkdownFormatter::subscript));
        MenuItem superscript = formatItem("Superscript", SUPERSCRIPT, scriptFormat(MarkdownFormatter::superscript));
        Menu heading = new Menu("Heading");
        for (int level = 1; level <= HEADING_KEYS.size(); level++)
            heading.getItems().add(formatItem("Heading " + level,
                    new KeyCodeCombination(HEADING_KEYS.get(level - 1), KeyCombination.SHORTCUT_DOWN),
                    headingFormat(level)));
        Menu list = new Menu("List", null,
                formatItem("Bulleted", BULLETED_LIST, MarkdownFormatter::bulletedList),
                formatItem("Numbered", NUMBERED_LIST, MarkdownFormatter::numberedList));
        MenuItem quote = formatItem("Quote", QUOTE, MarkdownFormatter::quote);
        MenuItem comment = formatItem("Comment", COMMENT, MarkdownFormatter::comment);
        MenuItem clear = formatItem("Clear formatting", CLEAR_FORMATTING, MarkdownFormatter::clearFormatting);

        //inserting
        NoteActions notes = new NoteActions(manuscript);
        Menu insert = new Menu("Insert", null, menuItem("Image…", insertImage), links.insertItem(), notes.insertItem(),
                new SeparatorMenuItem(),
                menuItem("Scene break", () -> manuscript.insertParagraph(BreakLines.SCENE_BREAK)),
                menuItem("Blank paragraph", () -> manuscript.insertParagraph(BreakLines.BLANK_PARAGRAPH)));
        shortcuts.put(NoteActions.SHORTCUT, notes::insert);
        MenuItem modifyImageItem = menuItem("Modify image…", () -> menuImage().ifPresent(modifyImage));
        shortcuts.put(LinkActions.SHORTCUT, links::edit);

        //finding
        MenuItem findItem = menuItem("Find…", find);
        findItem.setAccelerator(FindBar.FIND);
        shortcuts.put(FindBar.FIND, find);
        // Its key is the window's, not only the text's (see GoToLineBar): the menu only shows it.
        MenuItem goToLineItem = menuItem("Go to line…", goToLine);
        goToLineItem.setAccelerator(GoToLineBar.GO_TO_LINE);

        //editing
        MenuItem undo = menuItem("Undo", manuscript::undo);
        MenuItem redo = menuItem("Redo", manuscript::redo);
        MenuItem cut = menuItem("Cut", manuscript::cut);
        MenuItem copy = menuItem("Copy", manuscript::copy);
        MenuItem paste = menuItem("Paste", manuscript::paste);
        MenuItem delete = menuItem("Delete", manuscript::deleteSelection);
        MenuItem selectAll = menuItem("Select All", manuscript::selectAll);

        ContextMenu menu = new ContextMenu(bold, italic, strikethrough, subscript, superscript, heading, list, quote,
                comment, clear, new SeparatorMenuItem(), insert, modifyImageItem);
        menu.getItems().addAll(links.modifyItems());
        menu.getItems().addAll(notes.modifyItems());
        menu.getItems().addAll(new SeparatorMenuItem(), findItem, goToLineItem, new SeparatorMenuItem(), undo,
                redo, new SeparatorMenuItem(), cut, copy, paste, delete, new SeparatorMenuItem(), selectAll);

        // Enable what applies to the text and selection as they are when the menu opens.
        menu.setOnShowing(event -> {
            boolean editable = manuscript.isEditable();
            IndexRange selection = manuscript.selection();
            boolean selected = selection.getLength() > 0;
            boolean words = !manuscript.selectedText().isBlank();
            boolean oneLine = MarkdownFormatter.spansOneLine(manuscript.text(), selection.getStart(),
                    selection.getEnd());

            // In Default mode, an image's caption and a link's Markdown change only from their dialogs.
            boolean formattable = editable && manuscript.canFormat();

            boolean script = MarkdownFormatter.fitsScript(manuscript.text(), selection.getStart(), selection.getEnd());

            List.of(bold, italic, strikethrough).forEach(item -> item.setDisable(!formattable || !words));
            List.of(subscript, superscript).forEach(item -> item.setDisable(!formattable || !script));
            heading.setDisable(!formattable || !oneLine);
            List.of(list, quote, comment, clear).forEach(item -> item.setDisable(!formattable));
            insert.setDisable(!editable);
            notes.update();
            modifyImageItem.setVisible(menuImage().isPresent());
            modifyImageItem.setDisable(!editable);
            findItem.setDisable(!editable);
            goToLineItem.setDisable(!editable);
            links.update();

            undo.setDisable(!editable || !manuscript.canUndo());
            redo.setDisable(!editable || !manuscript.canRedo());
            cut.setDisable(!editable || !selected);
            copy.setDisable(!selected);
            paste.setDisable(!editable || !Clipboard.getSystemClipboard().hasString());
            delete.setDisable(!editable || !selected);
            selectAll.setDisable(manuscript.length() == 0);
        });

        return menu;
    }

    /** The image line the menu is on, which Modify image… changes; see {@link Manuscript#menuSelection}. */
    private Optional<ImageLine> menuImage() {

        IndexRange spot = manuscript.menuSelection();
        TextRange range = new TextRange(spot.getStart(), spot.getEnd());
        return ImageLines.of(manuscript.text()).stream().filter(line -> line.range().overlaps(range)).findFirst();
    }

    /** A menu item that formats the selection, also run by {@code shortcut} while the manuscript has the focus. */
    private MenuItem formatItem(String text, KeyCombination shortcut, Formatting formatting) {

        MenuItem item = menuItem(text, () -> format(formatting));
        item.setAccelerator(shortcut);
        shortcuts.put(shortcut, () -> format(formatting));

        return item;
    }

    /** A subscript or a superscript, which a selection with a space or a line break in it does not become. */
    private static Formatting scriptFormat(Formatting script) {

        return (text, start, end) -> MarkdownFormatter.fitsScript(text, start, end)
                ? script.apply(text, start, end)
                : TextEdit.selecting(start, end, text.substring(start, end));
    }

    /** A heading of {@code level}, which a selection over several lines does not become. */
    private static Formatting headingFormat(int level) {

        return (text, start, end) -> MarkdownFormatter.spansOneLine(text, start, end)
                ? MarkdownFormatter.heading(text, start, end, level)
                : TextEdit.selecting(start, end, text.substring(start, end));
    }

    /** Formats the selection as one change, which a single Undo reverts, and selects the result. */
    private void format(Formatting formatting) {

        if (!manuscript.isEditable() || !manuscript.canFormat())
            return;

        String text = manuscript.text();
        IndexRange selection = manuscript.selection();
        TextEdit edit = formatting.apply(text, selection.getStart(), selection.getEnd());

        // Replacing text with itself would still add a step to Undo.
        if (!edit.replacement().equals(text.substring(edit.start(), edit.end())))
            manuscript.replace(edit.start(), edit.end(), edit.replacement());
        manuscript.select(edit.selectionStart(), edit.selectionEnd());
    }

    /** Turns the text and selection into the edit that formats it, as the {@link MarkdownFormatter} methods do. */
    @FunctionalInterface
    private interface Formatting {
        TextEdit apply(String text, int start, int end);
    }
}
