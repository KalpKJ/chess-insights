package io.github.kalpkj.chessinsights.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/** Who may change data (#32): anyone with no owner set; else only the signed-in owner. */
class OwnershipTest {

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void letsAnyoneWriteWhenNoOwnerIsSet() {
        Ownership open = new Ownership(false);

        assertThat(open.mayWrite()).isTrue();
        assertThat(open.ownerMode()).isFalse();
    }

    @Test
    void letsOnlyTheSignedInOwnerWriteWhenOneIsSet() {
        Ownership owned = new Ownership(true);
        assertThat(owned.mayWrite()).isFalse();
        assertThat(owned.signedIn()).isFalse();

        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "owner", null, List.of(new SimpleGrantedAuthority(Ownership.ROLE))));

        assertThat(owned.mayWrite()).isTrue();
        assertThat(owned.signedIn()).isTrue();
    }
}
