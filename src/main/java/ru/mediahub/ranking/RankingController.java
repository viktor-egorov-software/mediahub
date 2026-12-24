package ru.mediahub.ranking;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Рейтинг")
@RestController
class RankingController {
    private final ViewRanking ranking;

    RankingController(ViewRanking ranking) {
        this.ranking = ranking;
    }

    @Operation(summary = "Топ-10 материалов по просмотрам за час",
            description = "Учитываются текущая и 59 предыдущих минут. Рейтинг кешируется на 30 секунд.")
    @GetMapping("/api/rankings/views")
    List<ViewRanking.Entry> views() {
        return ranking.top();
    }
}
