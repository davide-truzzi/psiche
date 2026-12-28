package it.infog.psiche.ui.common;

import javafx.scene.Node;
import javafx.scene.control.SplitPane;
import javafx.scene.input.MouseEvent;

import java.util.function.DoubleConsumer;

/**
 * Two parts side by side, split by a divider the author drags, each keeping its share of the width, as the author last
 * left it, while the window changes size.
 */
public final class KeptShareSplit {

    private final SplitPane split;
    private final DoubleConsumer saveShare;
    // The first part's share of the width, from 0 to 1, as last placed or dragged.
    private double share;

    private KeptShareSplit(Node first, Node second, double share, DoubleConsumer saveShare) {

        this.split = new SplitPane(first, second);
        this.share = share;
        this.saveShare = saveShare;
        split.setDividerPositions(share);
    }

    /**
     * The split pane, {@code first} beside {@code second}.
     *
     * @param share     the first part's share of the width, from 0 to 1, as the author last dragged it
     * @param saveShare remembers it, each time the author drags it
     */
    public static SplitPane of(Node first, Node second, double share, DoubleConsumer saveShare) {

        KeptShareSplit kept = new KeptShareSplit(first, second, share, saveShare);
        kept.saveOnRelease();

        return kept.split;
    }

    /** Remembers the first part's share each time the author lets the divider go somewhere new. */
    private void saveOnRelease() {

        // Caught on its way down: the divider consumes the release it was dragged with.
        split.addEventFilter(MouseEvent.MOUSE_RELEASED, event -> {
            double now = split.getDividerPositions()[0];
            if (Math.abs(now - share) >= 0.001) {
                share = now;
                saveShare.accept(now);
            }
        });
    }
}
