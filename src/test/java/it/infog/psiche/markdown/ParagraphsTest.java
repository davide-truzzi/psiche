package it.infog.psiche.markdown;

import it.infog.psiche.markdown.model.TextEdit;
import it.infog.psiche.markdown.model.TextRange;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ParagraphsTest {

    private static final String MAP = "![Map of the coast](../media/01-departure/map.png)";

    @Test
    void aParagraphInsertedMidTextGetsABlankLineBeforeAndAfter() {

        String text = "First paragraph.\nSecond paragraph.";

        TextEdit edit = Paragraphs.insert(text, "First paragraph.\n".length(), MAP);

        assertThat(apply(text, edit)).isEqualTo("First paragraph.\n\n" + MAP + "\n\nSecond paragraph.");
        assertThat(edit.selectionStart()).isEqualTo(edit.selectionEnd())
                .isEqualTo("First paragraph.\n\n".length() + MAP.length());
    }

    @Test
    void aSceneBreakInsertedUnderALineOfTextStaysOffItSoItUnderlinesNoHeading() {

        String text = "The ship left.";

        assertThat(apply(text, Paragraphs.insert(text, text.length(), BreakLines.SCENE_BREAK)))
                .isEqualTo("The ship left.\n\n---\n");
    }

    @Test
    void blankLinesTheTextHasAlreadyAreNotDoubled() {

        String text = "First.\n\nSecond.";

        assertThat(apply(text, Paragraphs.insert(text, "First.\n\n".length(), MAP)))
                .isEqualTo("First.\n\n" + MAP + "\n\nSecond.");
    }

    @Test
    void atTheStartNothingComesBeforeAndAtTheEndOneLineEndFollows() {

        assertThat(apply("Text.", Paragraphs.insert("Text.", 0, MAP))).isEqualTo(MAP + "\n\nText.");
        assertThat(apply("Text.", Paragraphs.insert("Text.", 5, MAP))).isEqualTo("Text.\n\n" + MAP + "\n");
        assertThat(apply("", Paragraphs.insert("", 0, MAP))).isEqualTo(MAP + "\n");
        assertThat(apply("Text.\n", Paragraphs.insert("Text.\n", 2, MAP))).isEqualTo("Text.\n\n" + MAP + "\n");
    }

    @Test
    void aCaretInsideALinePutsTheParagraphAfterThatLine() {

        String text = "Anna wrote the date.\nAgain.\n\nNext.";

        assertThat(apply(text, Paragraphs.insert(text, "Anna wrote".length(), MAP)))
                .isEqualTo("Anna wrote the date.\n\n" + MAP + "\n\nAgain.\n\nNext.");
        assertThat(apply("Last line", Paragraphs.insert("Last line", 4, MAP))).isEqualTo("Last line\n\n" + MAP + "\n");
    }

    @Test
    void aParagraphIsFoundWithItsParagraphBreaksButNotTheBlankLinesBeyond() {

        String text = "One.\n\n\n\n" + MAP + "\n\n\nTwo.\n\n---";
        int map = text.indexOf(MAP);
        int rule = text.indexOf("---");

        assertThat(Paragraphs.withParagraphBreaks(text, List.of(new TextRange(map, map + MAP.length()),
                new TextRange(rule, rule + 3))))
                .containsExactly(new TextRange(map - 2, map + MAP.length() + 2), new TextRange(rule - 2, rule + 3));
    }

    @Test
    void aParagraphRightAfterAnotherSharesNoLineEndWithIt() {

        String text = "---\n\n&nbsp;\n";

        assertThat(Paragraphs.withParagraphBreaks(text, List.of(new TextRange(0, 3), new TextRange(5, 11))))
                .containsExactly(new TextRange(0, 5), new TextRange(5, 12));
    }

    private static String apply(String text, TextEdit edit) {

        return text.substring(0, edit.start()) + edit.replacement() + text.substring(edit.end());
    }
}
