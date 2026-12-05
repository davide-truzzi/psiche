package it.infog.psiche.git.exceptions;

/** A commit asked for with nothing changed since the last one: nothing was recorded. */
public class NothingToCommitException extends GitCommandException {

    private static final long serialVersionUID = 1L;
    private static final String MESSAGE = "Nothing to commit: no changes since the last commit";

    public NothingToCommitException() {

        super(MESSAGE);
    }

    public NothingToCommitException(Throwable cause) {

        super(MESSAGE, cause);
    }
}
