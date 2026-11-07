package mirunq_png.perfumeapp.controller;

import mirunq_png.perfumeapp.service.StatsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController
{
    private final StatsService stats;

    public AdminController(StatsService stats)
    {
        this.stats = stats;
    }

    @GetMapping("/stats")
    public Map<String, Object> stats()
    {
        return stats.global();
    }
}
