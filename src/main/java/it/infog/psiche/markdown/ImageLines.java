package it.infog.psiche.markdown;

import it.infog.psiche.markdown.model.ImageLine;

import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Image;
import org.commonmark.node.Paragraph;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * The images of a chapter, each a paragraph of its own, {@code ![caption](../media/<chapter>/<file>)}: finding them
 * in the text, and changing or removing them; see {@link Paragraphs#insert} for writing a new one in.
 */
public final class ImageLines {

    // A destination with a scheme, as https: or data:, which is no file of the book.
    private static final Pattern WEB_ADDRESS = Pattern.compile("[a-zA-Z][a-zA-Z0-9+.-]*:");
    // How every image's Markdown starts: a text without it has none, and need not be parsed.
    private static final String IMAGE_START = "![";

    private static final Parser PARSER = MarkdownSyntax.parser(IncludeSourceSpans.BLOCKS_AND_INLINES);

    private ImageLines() {
    }

    /** The paragraphs of {@code text} that are an image alone, in order. */
    public static List<ImageLine> of(String text) {

        List<ImageLine> lines = new ArrayList<>();
        if (!text.contains(IMAGE_START))
            return lines;

        PARSER.parse(text).accept(new AbstractVisitor() {
            @Override
            public void visit(Paragraph paragraph) {

                if (!paragraph.getSourceSpans().isEmpty())
                    figure(paragraph).ifPresent(image -> lines.add(new ImageLine(TextLinks.range(paragraph),
                            TextLinks.label(image, IMAGE_START), PlainText.of(image), image.getDestination())));
            }
        });

        return lines;
    }

    /** The image {@code paragraph} holds alone, a figure, as images are inserted; empty for any other paragraph. */
    public static Optional<Image> figure(Paragraph paragraph) {

        return paragraph.getFirstChild() instanceof Image image && image.getNext() == null
                ? Optional.of(image)
                : Optional.empty();
    }

    /** True if {@code destination} has a scheme, as https: or data:, and so is no file of the book. */
    public static boolean isWebAddress(String destination) {

        return WEB_ADDRESS.matcher(destination).lookingAt();
    }

    /**
     * The file an image's {@code destination} names, resolved against {@code chaptersDir}, however it is written: with
     * spaces, as Psiche writes it between angle brackets, or with percent escapes, as {@code %20}, as a browser reads
     * it. A percent sign that starts no escape is part of the name. Empty for a web address or no possible path.
     */
    public static Optional<Path> file(Path chaptersDir, String destination) {

        if (isWebAddress(destination))
            return Optional.empty();

        String path = TextLinks.decoded(destination).orElse(destination);
        try {
            return Optional.of(chaptersDir.resolve(path).normalize());
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }

    /** Where the image {@code fileName} of {@code chapter} is, written from a chapter's file in {@code chapters/}. */
    public static String destination(String chapter, String fileName) {

        return "../media/" + chapter + "/" + fileName;
    }

    /** The Markdown of an image with {@code caption}, found at {@code destination}. */
    public static String markdown(String caption, String destination) {

        return "!" + TextLinks.markdown(caption, destination);
    }

    /** {@code text} with every image found at {@code destination} given {@code caption}, as Edit caption does. */
    public static String withCaption(String text, String destination, String caption) {

        return rewrite(text, destination, line -> markdown(caption, destination));
    }

    /** {@code text} with every image found at {@code from} found at {@code to}, its caption kept. */
    public static String withDestination(String text, String from, String to) {

        return rewrite(text, from, line -> markdown(line.caption(), to));
    }

    /**
     * {@code text} with the image paragraph {@code line} written as {@code markdown}, as Modify image does; as it is
     * if {@code line} is no longer there, as found then.
     */
    public static String withLine(String text, ImageLine line, String markdown) {

        if (!of(text).contains(line))
            return text;

        return text.substring(0, line.range().start()) + markdown + text.substring(line.range().end());
    }

    /**
     * {@code text} without the image paragraph {@code line}, and without the blank line it leaves: the paragraphs
     * around it end up one blank line apart, as if it had never been inserted.
     */
    public static String without(String text, ImageLine line) {

        String before = stripTrailingLineEnds(text.substring(0, line.range().start()));
        String after = stripLeadingLineEnds(text.substring(line.range().end()));
        if (before.isEmpty())
            return after;
        if (after.isEmpty())
            return before + "\n";

        return before + Paragraphs.PARAGRAPH_BREAK + after;
    }

    /** {@code text} with each image paragraph found at {@code destination} written anew by {@code markdown}. */
    private static String rewrite(String text, String destination, Function<ImageLine, String> markdown) {

        StringBuilder rewritten = new StringBuilder(text);
        for (ImageLine line : of(text).reversed())
            if (line.destination().equals(destination))
                rewritten.replace(line.range().start(), line.range().end(), markdown.apply(line));

        return rewritten.toString();
    }

    private static String stripTrailingLineEnds(String text) {

        int end = text.length();
        while (end > 0 && text.charAt(end - 1) == '\n')
            end--;

        return text.substring(0, end);
    }

    private static String stripLeadingLineEnds(String text) {

        int start = 0;
        while (start < text.length() && text.charAt(start) == '\n')
            start++;

        return text.substring(start);
    }
}
