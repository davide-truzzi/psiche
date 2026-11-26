package it.infog.psiche.markdown;

import it.infog.psiche.markdown.model.TextRange;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BreakLinesTest {

    @Test
    void findsEachSceneBreakHoweverItIsWritten() {

        String text = "One.\n\n---\n\nTwo.\n\n* * *\n\nThree.\n\n___\n";

        assertThat(BreakLines.of(text)).containsExactly(range(text, "---"), range(text, "* * *"), range(text, "___"));
    }

    @Test
    void findsEachParagraphOfNoBreakSpacesAloneHoweverTheyAreWritten() {

        String text = "One.\n\n&nbsp;\n\nTwo.\n\n&#160;&nbsp;\n\nThree.\n\n\u00A0\n";

        assertThat(BreakLines.of(text)).containsExactly(range(text, "&nbsp;"), range(text, "&#160;&nbsp;"),
                range(text, "\u00A0"));
    }

    @Test
    void aRuleUnderALineOfTextIsAHeadingAndANoBreakSpaceInsideASentenceIsProse() {

        String text = "A heading\n---\n\nTom&nbsp;Sawyer & Huck.\n\n```\n---\n```\n\n<!--\n&nbsp;\n-->\n";

        assertThat(BreakLines.of(text)).isEmpty();
    }

    @Test
    void theMenusLinesAreBreakLines() {

        String text = BreakLines.SCENE_BREAK + "\n\n" + BreakLines.BLANK_PARAGRAPH;

        assertThat(BreakLines.of(text)).containsExactly(new TextRange(0, 3), new TextRange(5, 11));
    }

    /** The range of the first {@code part} of {@code text}. */
    private static TextRange range(String text, String part) {

        int start = text.indexOf(part);
        return new TextRange(start, start + part.length());
    }
}
