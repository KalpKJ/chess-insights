package io.github.kalpkj.chessinsights.web;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Who may change data (#32). Online an owner is set, and only they, signed
 * in, may import games or have drill answers saved; visitors read. On the
 * laptop and in tests no owner is set, and anyone may, as before.
 */
public final class Ownership {

    /** The role the owner signs in with. */
    public static final String ROLE = "ROLE_OWNER";

    private final boolean ownerMode;

    public Ownership(boolean ownerMode) {
        this.ownerMode = ownerMode;
    }

    /** True if an owner is set: the app is online, with a sign-in. */
    public boolean ownerMode() {
        return ownerMode;
    }

    /** True if the owner is signed in for this request. */
    public boolean signedIn() {
        Authentication who = SecurityContextHolder.getContext().getAuthentication();
        return who != null && who.isAuthenticated()
                && who.getAuthorities().stream().anyMatch(authority -> ROLE.equals(authority.getAuthority()));
    }

    /** True if this request may change data. */
    public boolean mayWrite() {
        return !ownerMode || signedIn();
    }
}
