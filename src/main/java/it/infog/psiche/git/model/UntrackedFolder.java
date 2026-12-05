package it.infog.psiche.git.model;

import java.nio.file.Path;

/**
 * A folder of the book whose files Git may not track on this computer yet while the remote's revisions bring them in,
 * as the notes of a book another computer has just started to synchronize. Before Synchronize writes such files where
 * this computer has its own, outside Git, {@code setAside} takes the folder out of the way; once Synchronize has
 * written the remote's, or failed to, {@code bringBack} merges what was set aside into what is there.
 *
 * @param folder    the folder, in the book
 * @param setAside  moves the whole folder out of the book; throws {@link java.io.UncheckedIOException} if it cannot,
 *                  leaving it where it was
 * @param bringBack merges what was set aside into the folder as Synchronize left it
 */
public record UntrackedFolder(Path folder,
                              Runnable setAside,
                              Runnable bringBack) {
}
