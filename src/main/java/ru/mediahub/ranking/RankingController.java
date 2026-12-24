package ru.mediahub.ranking;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
class RankingController {
    private final ViewRanking ranking;

    RankingController(ViewRanking ranking) {
        this.ranking = ranking;
    }

    @GetMapping("/api/rankings/views")
    List<ViewRanking.Entry> views() {
        return ranking.top();
    }
}
