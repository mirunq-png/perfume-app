package mirunq_png.perfumeapp.controller;

import mirunq_png.perfumeapp.model.User;
import mirunq_png.perfumeapp.service.StatsService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/stats")
public class StatsController
{
    private final StatsService stats;
    public StatsController(StatsService stats)
    {
        this.stats = stats;
    }
    @GetMapping("/me")
    public Map<String,Object> myStats(@AuthenticationPrincipal User user)
    {
        return stats.forUser(user);
    }
}
