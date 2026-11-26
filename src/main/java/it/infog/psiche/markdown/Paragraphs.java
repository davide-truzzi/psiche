package it.infog.psiche.markdown;

import it.infog.psiche.markdown.model.TextEdit;
import it.infog.psiche.markdown.model.TextRange;

import java.util.ArrayList;
import java.util.List;

/**
 * The paragraphs that stand on their own, as an image line, a scene break or a blank paragraph: writing one into a
 * text with a blank line before and after it, so it never joins the paragraphs around it, and finding it with them.
 */
public final class Paragraphs {

    static final String PARAGRAPH_BREAK = "\n\n";

    private Paragraphs() {
    }

    /**
     * Writes {@code paragraph} into {@code text} at {@code caret} as a paragraph of its own: a blank line before and
     * after it, unless the text has them there already, none before at the very start, and a line end after it at the
     * very end. A caret inside a line puts the paragraph after that line, so no sentence is cut. The caret ends after
     * the paragraph.
     */
    public static TextEdit insert(String text, int caret, String paragraph) {

        int at = lineBoundary(text, caret);
        String before = text.substring(0, at);
        String after = text.substring(at);

        String opening = before.isEmpty() ? "" : PARAGRAPH_BREAK.substring(trailingLineEnds(before));
        // Line ends alone after it are the text's end, which keeps its own line end.
        String closing;
        if (after.isEmpty())
            closing = "\n";
        else if (after.chars().allMatch(character -> character == '\n'))
            closing = "";
        else
            closing = PARAGRAPH_BREAK.substring(leadingLineEnds(after));
        String replacement = opening + paragraph + closing;

        int end = at + opening.length() + paragraph.length();
        return new TextEdit(at, at, replacement, end, end);
    }

    /**
     * {@code paragraphs} of {@code text}, in order and none overlapping, each with the paragraph breaks around it, up
     * to two line ends right before and after it, none taken twice: in the editor's Default mode, where each is a
     * block, no Backspace or Delete can take the line end it needs off the paragraph beside it, which would join them,
     * or make a line of text above a {@code ---} a heading. Blank lines beyond those stay outside, for the author to
     * write in.
     */
    public static List<TextRange> withParagraphBreaks(String text, List<TextRange> paragraphs) {

        List<TextRange> wider = new ArrayList<>();
        int previousEnd = 0;
        for (TextRange paragraph : paragraphs) {
            int start = paragraph.start();
            while (start > previousEnd && paragraph.start() - start < PARAGRAPH_BREAK.length()
                    && text.charAt(start - 1) == '\n')
                start--;
            int end = paragraph.end();
            while (end < text.length() && end - paragraph.end() < PARAGRAPH_BREAK.length() && text.charAt(end) == '\n')
                end++;

            wider.add(new TextRange(start, end));
            previousEnd = end;
        }

        return wider;
    }

    /** {@code caret} if it is at the start of a line, otherwise the end of its line. */
    private static int lineBoundary(String text, int caret) {

        if (caret == 0 || text.charAt(caret - 1) == '\n')
            return caret;

        int lineEnd = text.indexOf('\n', caret);
        return lineEnd < 0 ? text.length() : lineEnd;
    }

    /** The line ends, up to two, that {@code text} ends with. */
    private static int trailingLineEnds(String text) {

        int count = 0;
        while (count < PARAGRAPH_BREAK.length() && text.length() > count
                && text.charAt(text.length() - 1 - count) == '\n')
            count++;

        return count;
    }

    /** The line ends, up to two, that {@code text} starts with. */
    private static int leadingLineEnds(String text) {

        int count = 0;
        while (count < PARAGRAPH_BREAK.length() && text.length() > count && text.charAt(count) == '\n')
            count++;

        return count;
    }
}
