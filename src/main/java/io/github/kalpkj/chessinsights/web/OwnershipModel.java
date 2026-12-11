package io.github.kalpkj.chessinsights.web;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Every page knows who may write, for the header's sign-in link and the forms (#32). */
@ControllerAdvice
class OwnershipModel {

    private final Ownership ownership;

    OwnershipModel(Ownership ownership) {
        this.ownership = ownership;
    }

    @ModelAttribute("ownership")
    Ownership ownership() {
        return ownership;
    }
}
