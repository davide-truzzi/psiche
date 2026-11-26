package it.infog.psiche.markdown;

import it.infog.psiche.markdown.model.TextRange;

import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Paragraph;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The lines of a chapter that break its text rather than say something: its scene breaks, a Markdown rule as
 * {@code ---} or {@code * * *}, and its blank paragraphs, a paragraph of no-break spaces alone, as {@code &nbsp;}.
 * A {@code ---} right under a line of text underlines a heading, and is no scene break.
 */
public final class BreakLines {

    /** A scene break, as the editor's Insert menu writes it. */
    public static final String SCENE_BREAK = "---";
    /** A blank paragraph, as the editor's Insert menu writes it: an empty line readers see. */
    public static final String BLANK_PARAGRAPH = "&nbsp;";

    /**
     * A line that is a scene break, such as {@code ---} or {@code * * *}, unless it underlines a heading or is inside
     * code: a line alone tells no more.
     */
    static final String SCENE_BREAK_LINE = "^ {0,3}([-*_])(?:[ \\t]*\\1){2,}[ \\t]*$";

    private static final char NO_BREAK_SPACE = '\u00A0';
    // A line that may be a scene break, or a character or an entity that may be a no-break space: a text with none of
    // them has no break lines, and need not be parsed.
    private static final Pattern MAYBE_BREAK =
            Pattern.compile(SCENE_BREAK_LINE + "|&|" + NO_BREAK_SPACE, Pattern.MULTILINE);

    private static final Parser PARSER = MarkdownSyntax.parser(IncludeSourceSpans.BLOCKS);

    private BreakLines() {
    }

    /** The scene breaks and blank paragraphs of {@code text}, in order. */
    public static List<TextRange> of(String text) {

        List<TextRange> lines = new ArrayList<>();
        if (!MAYBE_BREAK.matcher(text).find())
            return lines;

        PARSER.parse(text).accept(new AbstractVisitor() {
            @Override
            public void visit(ThematicBreak thematicBreak) {

                if (!thematicBreak.getSourceSpans().isEmpty())
                    lines.add(TextLinks.range(thematicBreak));
            }

            @Override
            public void visit(Paragraph paragraph) {

                if (!paragraph.getSourceSpans().isEmpty() && isBlank(paragraph))
                    lines.add(TextLinks.range(paragraph));
            }
        });

        return lines;
    }

    /** True if {@code paragraph} holds no-break spaces alone, however they are written. */
    private static boolean isBlank(Paragraph paragraph) {

        return paragraph.getFirstChild() instanceof Text text && text.getNext() == null
                && text.getLiteral().chars().allMatch(character -> character == NO_BREAK_SPACE);
    }
}
