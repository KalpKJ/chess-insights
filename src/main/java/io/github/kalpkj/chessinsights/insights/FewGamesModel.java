package io.github.kalpkj.chessinsights.insights;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Puts the "few games" threshold into every insight page's model, so the
 * pages can say it ("fewer than 20 games") without a copy of the number:
 * templates can't read {@link Tally#FEW_GAMES} directly.
 */
@ControllerAdvice(basePackageClasses = FewGamesModel.class)
class FewGamesModel {

    @ModelAttribute("fewGames")
    int fewGames() {
        return Tally.FEW_GAMES;
    }
}
