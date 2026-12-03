package model;

import java.util.List;

/**
 * An original note together with every correction made to it (including corrections of corrections),
 * oldest correction first. The original is never modified (US-38).
 */
public record NoteThread(AccountNote original, List<AccountNote> corrections) {

    public NoteThread {
        corrections = corrections == null ? List.of() : List.copyOf(corrections);
    }

    public boolean isCorrected() {
        return !corrections.isEmpty();
    }

    /** The most recent version of the note: the newest correction, or the original if there is none. */
    public AccountNote latest() {
        return corrections.isEmpty() ? original : corrections.get(corrections.size() - 1);
    }
}
