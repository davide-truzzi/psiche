package it.infog.psiche.ui.chapters;

import it.infog.psiche.book.Chapter;

import javafx.beans.binding.BooleanExpression;
import javafx.beans.value.ObservableBooleanValue;
import org.fxmisc.richtext.model.PlainTextChange;
import org.fxmisc.richtext.model.TextChange;
import org.fxmisc.richtext.util.UndoUtils;
import org.fxmisc.undo.UndoManager;
import org.fxmisc.undo.UndoManagerFactory;
import org.reactfx.value.Val;
import org.reactfx.value.Var;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The manuscript's Undo and Redo, one history per chapter: going to another chapter and back, the author can still
 * undo and redo what they did there. A chapter's history records only while it is open, and is kept only while the
 * chapter comes back with the very text it was left with, as its places are counted in that text; otherwise, as after
 * Discard all or a revision restored, it starts again. Installed once as the area's undo manager, as RichTextFX closes
 * the one it replaces, it hands every call on to the open chapter's history.
 */
final class ChapterUndo implements UndoManager<List<PlainTextChange>> {

    // Kept while no chapter is open, as on the welcome page: nothing to undo.
    @SuppressWarnings("unchecked")
    private static final UndoManager<List<PlainTextChange>> NONE = UndoUtils.noOpUndoManager();

    private final PlainTextArea area;
    private final Map<Chapter, History> histories = new HashMap<>();
    private final Var<UndoManager<List<PlainTextChange>>> current = Var.newSimpleVar(NONE);
    // The open chapter's history, the only one that records; none while the text is being replaced.
    private History open;
    private Chapter chapter;

    ChapterUndo(PlainTextArea area) {

        this.area = area;
    }

    /** The chapter whose text {@link #replaceText} shows next; none as the book closes. */
    void setChapter(Chapter chapter) {

        this.chapter = chapter;
    }

    /**
     * Shows {@code text}, the chapter's, with {@code replacing}, which no history records. The chapter's history comes
     * back if the chapter was left with that same text, and starts again otherwise.
     */
    void replaceText(String text, Runnable replacing) {

        if (open != null)
            open.leftWith = area.getText();
        show(null);

        replacing.run();

        if (chapter == null)
            return;

        History history = historyFor(text);
        // What is typed now is a change of its own, not one with what was typed before the author left.
        history.manager.preventMerge();
        show(history);
    }

    /** Forgets every chapter's history, as the book closes. */
    void forgetAll() {

        histories.values().forEach(History::close);
        histories.clear();
    }

    // The open chapter's history

    @Override public boolean undo() { return current.getValue().undo(); }
    @Override public boolean redo() { return current.getValue().redo(); }
    @Override public boolean isUndoAvailable() { return current.getValue().isUndoAvailable(); }
    @Override public boolean isRedoAvailable() { return current.getValue().isRedoAvailable(); }
    @Override public boolean isPerformingAction() { return current.getValue().isPerformingAction(); }
    @Override public void preventMerge() { current.getValue().preventMerge(); }
    @Override public void forgetHistory() { current.getValue().forgetHistory(); }
    @Override public UndoPosition getCurrentPosition() { return current.getValue().getCurrentPosition(); }
    @Override public boolean isAtMarkedPosition() { return current.getValue().isAtMarkedPosition(); }

    @Override
    public Val<Boolean> undoAvailableProperty() {

        return current.flatMap(UndoManager::undoAvailableProperty);
    }

    @Override
    public Val<Boolean> redoAvailableProperty() {

        return current.flatMap(UndoManager::redoAvailableProperty);
    }

    @Override
    public Val<List<PlainTextChange>> nextUndoProperty() {

        return current.flatMap(UndoManager::nextUndoProperty);
    }

    @Override
    public Val<List<PlainTextChange>> nextRedoProperty() {

        return current.flatMap(UndoManager::nextRedoProperty);
    }

    @Override
    public ObservableBooleanValue performingActionProperty() {

        return BooleanExpression.booleanExpression(current.flatMap(UndoManager::performingActionProperty));
    }

    @Override
    public ObservableBooleanValue atMarkedPositionProperty() {

        return BooleanExpression.booleanExpression(current.flatMap(UndoManager::atMarkedPositionProperty));
    }

    @Override
    public void close() {

        forgetAll();
    }

    /** Records in {@code history}, and hands it the calls; none while it is {@code null}. */
    private void show(History history) {

        open = history;
        current.setValue(history == null ? NONE : history.manager);
    }

    /**
     * The open chapter's history, if it was left with {@code text}; otherwise a new one, as forgetHistory would keep
     * what Redo brings back.
     */
    private History historyFor(String text) {

        History kept = histories.get(chapter);
        if (kept != null && text.equals(kept.leftWith))
            return kept;

        History fresh = new History();
        Optional.ofNullable(histories.put(chapter, fresh)).ifPresent(History::close);

        return fresh;
    }

    /** A chapter's history, and the text the chapter was last left with. */
    private final class History {

        private final UndoManager<List<PlainTextChange>> manager = UndoManagerFactory.unlimitedHistoryFactory()
                .createMultiChangeUM(area.multiPlainChanges().filter(changes -> open == this), TextChange::invert,
                        UndoUtils.applyMultiPlainTextChange(area), TextChange::mergeWith, TextChange::isIdentity,
                        UndoUtils.DEFAULT_PREVENT_MERGE_DELAY);
        private String leftWith;

        void close() {

            manager.close();
        }
    }
}
