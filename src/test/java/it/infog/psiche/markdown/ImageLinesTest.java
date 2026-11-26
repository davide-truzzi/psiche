package it.infog.psiche.markdown;

import it.infog.psiche.markdown.model.ImageLine;
import it.infog.psiche.markdown.model.TextRange;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ImageLinesTest {

    private static final String MAP = "![Map of the coast](../media/01-departure/map.png)";

    @Test
    void findsEachParagraphThatIsAnImageAloneWithItsRangeCaptionAndDestination() {

        String text = "# Departure\n\nAnna kept the office.\n\n" + MAP + "\n\nThe end.\n";

        int start = text.indexOf(MAP);
        assertThat(ImageLines.of(text)).containsExactly(new ImageLine(new TextRange(start, start + MAP.length()),
                new TextRange(start + 2, start + 18), "Map of the coast", "../media/01-departure/map.png"));
    }

    @Test
    void anImageInsideASentenceOrACommentIsNoImageLine() {

        String text = "She looked at ![the map](map.png) and sighed.\n\n<!--\n" + MAP + "\n-->\n";

        assertThat(ImageLines.of(text)).isEmpty();
    }

    @Test
    void theCaptionIsReadAsTheReaderSeesIt() {

        String text = ImageLines.markdown("The [old] harbour \\ dawn", "../media/03-harbour/old harbour.jpg");

        assertThat(ImageLines.of(text)).singleElement().satisfies(line -> {
            assertThat(line.caption()).isEqualTo("The [old] harbour \\ dawn");
            assertThat(line.destination()).isEqualTo("../media/03-harbour/old harbour.jpg");
        });
    }

    @Test
    void theMarkersAreTheMarkdownAroundTheCaptionAsWritten() {

        String text = "Before.\n\n![The *old* harbour](<../media/03-harbour/old harbour.jpg>)\n\n![](map.png)\n";

        assertThat(ImageLines.of(text)).satisfiesExactly(
                line -> assertThat(written(text, line.markers()))
                        .containsExactly("![", "](<../media/03-harbour/old harbour.jpg>)"),
                line -> assertThat(written(text, line.markers())).containsExactly("![", "](map.png)"));
    }

    @Test
    void modifyingAnImageRewritesItsLineInPlaceOnlyIfItIsStillThere() {

        String text = "Before.\n\n" + MAP + "\n\nAfter.\n";
        ImageLine line = ImageLines.of(text).getFirst();
        String modified = ImageLines.markdown("The coast", "../media/01-departure/coast.png");

        assertThat(ImageLines.withLine(text, line, modified))
                .isEqualTo("Before.\n\n![The coast](../media/01-departure/coast.png)\n\nAfter.\n");
        String moved = "Now. " + text;
        assertThat(ImageLines.withLine(moved, line, modified)).isEqualTo(moved);
    }

    @Test
    void aDestinationWithSpacesOrParenthesesGoesInAngleBrackets() {

        assertThat(ImageLines.markdown("Map", ImageLines.destination("01 (draft)", "map.png")))
                .isEqualTo("![Map](<../media/01 (draft)/map.png>)");
        assertThat(ImageLines.markdown(" Map ", ImageLines.destination("01-departure", "map.png")))
                .isEqualTo(MAP.replace("Map of the coast", "Map"));
    }

    @Test
    void editCaptionRewritesEveryParagraphOfThatImageOnly() {

        String other = "![Anna](../media/01-departure/anna.jpg)";
        String text = MAP + "\n\nText.\n\n" + other + "\n\n" + MAP + "\n";

        assertThat(ImageLines.withCaption(text, "../media/01-departure/map.png", "The coast [1921]"))
                .isEqualTo(("![The coast \\[1921\\]](../media/01-departure/map.png)\n\nText.\n\n" + other
                        + "\n\n![The coast \\[1921\\]](../media/01-departure/map.png)\n"));
    }

    @Test
    void anImageCanBeFoundElsewhereKeepingItsCaption() {

        String text = "Text.\n\n" + MAP + "\n";

        assertThat(ImageLines.withDestination(text, "../media/01-departure/map.png", "../media/01 (new)/map-2.png"))
                .isEqualTo("Text.\n\n![Map of the coast](<../media/01 (new)/map-2.png>)\n");
    }

    @Test
    void removingAnImageLeavesOneBlankLineBetweenTheParagraphsAround() {

        String text = "First.\n\n" + MAP + "\n\nSecond.\n";
        String atStart = MAP + "\n\nFirst.\n";
        String atEnd = "First.\n\n" + MAP + "\n";

        assertThat(ImageLines.without(text, ImageLines.of(text).getFirst())).isEqualTo("First.\n\nSecond.\n");
        assertThat(ImageLines.without(atStart, ImageLines.of(atStart).getFirst())).isEqualTo("First.\n");
        assertThat(ImageLines.without(atEnd, ImageLines.of(atEnd).getFirst())).isEqualTo("First.\n");
    }

    @Test
    void anImagesFileIsFoundWithSpacesOrPercentEscapesAndAPercentSignAloneIsPartOfTheName() {

        Path chapters = Path.of("/books/Lantern/chapters");
        Path file = Path.of("/books/Lantern/media/Chapter three/map.png");

        assertThat(ImageLines.file(chapters, "../media/Chapter three/map.png")).contains(file);
        assertThat(ImageLines.file(chapters, "../media/Chapter%20three/map.png")).contains(file);
        assertThat(ImageLines.file(chapters, "../media/50%off.png"))
                .contains(Path.of("/books/Lantern/media/50%off.png"));
    }

    @Test
    void anImageOnTheWebIsNoFile() {

        assertThat(ImageLines.file(Path.of("/books/Lantern/chapters"), "https://example.com/map.png")).isEmpty();
    }

    private static List<String> written(String text, List<TextRange> ranges) {

        return ranges.stream().map(range -> text.substring(range.start(), range.end())).toList();
    }
}
