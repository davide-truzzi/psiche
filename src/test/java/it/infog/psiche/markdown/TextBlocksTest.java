package it.infog.psiche.markdown;

import it.infog.psiche.markdown.model.TextLink;
import it.infog.psiche.markdown.model.TextRange;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TextBlocksTest {

    // "See [the map](map.md) today.\n\n![Dusk](dusk.png)\n": a link from 4 to 21, an image line from 30 to 48.
    private static final TextRange LINK = new TextRange(4, 21);
    private static final TextRange IMAGE = new TextRange(30, 48);
    private static final List<TextRange> BLOCKS = List.of(LINK, IMAGE);
    // Prose without line ends, which only a block's own paragraph breaks have.
    private static final String TEXT = "x".repeat(60);
    // The link's text, "the map", from 5 to 12.
    private static final List<TextLink> LINKS =
            List.of(new TextLink(LINK, new TextRange(5, 12), "the map", "map.md", ""));
    private static final List<TextRange> IMAGES = List.of(IMAGE);

    @Test
    void typingInsideABlockIsRefused() {

        assertThat(TextBlocks.edit(TEXT, BLOCKS, 10, 10)).isEmpty();
        assertThat(TextBlocks.edit(TEXT, BLOCKS, 47, 47)).isEmpty();
    }

    @Test
    void typingRightBeforeOrAfterABlockOrInTheProseGoesAsItIs() {

        assertThat(TextBlocks.edit(TEXT, BLOCKS, 4, 4)).contains(new TextRange(4, 4));
        assertThat(TextBlocks.edit(TEXT, BLOCKS, 21, 21)).contains(new TextRange(21, 21));
        assertThat(TextBlocks.edit(TEXT, BLOCKS, 0, 3)).contains(new TextRange(0, 3));
    }

    @Test
    void backspaceAfterABlockOrDeleteBeforeOneTakesTheWholeBlock() {

        assertThat(TextBlocks.edit(TEXT, BLOCKS, 20, 21)).contains(LINK);
        assertThat(TextBlocks.edit(TEXT, BLOCKS, 30, 31)).contains(IMAGE);
    }

    @Test
    void removingABlockKeepsTheParagraphBreakItStartsOrEndsWithThatTheEditDoesNotReach() {

        String text = "One.\n\n---\n\nTwo.";
        List<TextRange> sceneBreak = List.of(new TextRange(4, 11));

        // Backspace at the start of Two. and Delete at the end of One. leave One. and Two. a paragraph apart
        assertThat(TextBlocks.edit(text, sceneBreak, 10, 11)).contains(new TextRange(6, 11));
        assertThat(TextBlocks.edit(text, sceneBreak, 4, 5)).contains(new TextRange(4, 9));
        // a selection of the line alone, typed over, leaves both
        assertThat(TextBlocks.edit(text, sceneBreak, 7, 8)).contains(new TextRange(6, 9));
        // a selection across it takes it whole
        assertThat(TextBlocks.edit(text, sceneBreak, 2, 13)).contains(new TextRange(2, 13));
    }

    @Test
    void aSelectionOverPartOfABlockWidensToTheWholeOfIt() {

        assertThat(TextBlocks.edit(TEXT, BLOCKS, 0, 8)).contains(new TextRange(0, 21));
        assertThat(TextBlocks.edit(TEXT, BLOCKS, 9, 12)).contains(LINK);
        assertThat(TextBlocks.edit(TEXT, BLOCKS, 15, 35)).contains(new TextRange(4, 48));
    }

    @Test
    void aSelectionOfWholeBlocksGoesAsItIs() {

        assertThat(TextBlocks.edit(TEXT, BLOCKS, 4, 21)).contains(LINK);
        assertThat(TextBlocks.edit(TEXT, BLOCKS, 0, 48)).contains(new TextRange(0, 48));
    }

    @Test
    void aCaretInsideABlockGoesToTheEdgeItMovesTowards() {

        assertThat(TextBlocks.caret(BLOCKS, 5, true)).isEqualTo(21);
        assertThat(TextBlocks.caret(BLOCKS, 20, false)).isEqualTo(4);
    }

    @Test
    void aCaretOutsideABlockOrAtItsEdgeStays() {

        assertThat(TextBlocks.caret(BLOCKS, 2, true)).isEqualTo(2);
        assertThat(TextBlocks.caret(BLOCKS, 4, true)).isEqualTo(4);
        assertThat(TextBlocks.caret(BLOCKS, 21, false)).isEqualTo(21);
        assertThat(TextBlocks.nearestEdge(BLOCKS, 25)).isEqualTo(25);
    }

    @Test
    void aClickInsideABlockPutsTheCaretAtTheNearerEdge() {

        assertThat(TextBlocks.nearestEdge(BLOCKS, 8)).isEqualTo(4);
        assertThat(TextBlocks.nearestEdge(BLOCKS, 17)).isEqualTo(21);
    }

    @Test
    void nothingTouchingAnImageLineCanBeFormattedNotEvenItsCaption() {

        assertThat(TextBlocks.formattable(IMAGES, LINKS, 32, 36)).isFalse();
        assertThat(TextBlocks.formattable(IMAGES, LINKS, 22, 35)).isFalse();
        assertThat(TextBlocks.formattable(IMAGES, LINKS, 30, 48)).isFalse();
        assertThat(TextBlocks.formattable(IMAGES, LINKS, 48, 48)).isFalse();
    }

    @Test
    void aLinksTextOrAStretchCoveringWholeLinksCanBeFormatted() {

        assertThat(TextBlocks.formattable(IMAGES, LINKS, 9, 12)).isTrue();
        assertThat(TextBlocks.formattable(IMAGES, LINKS, 0, 27)).isTrue();
        assertThat(TextBlocks.formattable(IMAGES, LINKS, 22, 27)).isTrue();
    }

    @Test
    void aSelectionCuttingAcrossALinksEdgeOrIntoItsAddressCannotBeFormatted() {

        assertThat(TextBlocks.formattable(IMAGES, LINKS, 0, 8)).isFalse();
        assertThat(TextBlocks.formattable(IMAGES, LINKS, 9, 16)).isFalse();
        assertThat(TextBlocks.formattable(IMAGES, LINKS, 15, 15)).isFalse();
    }
}
