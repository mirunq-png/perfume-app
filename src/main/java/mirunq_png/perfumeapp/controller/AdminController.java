package mirunq_png.perfumeapp.controller;

import mirunq_png.perfumeapp.model.StatType;
import mirunq_png.perfumeapp.service.StatsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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

    @GetMapping("/stats/perfumes")
    public ResponseEntity<?> allPerfumes(@RequestParam String type, @RequestParam String value)
    {
        try
        {
            StatType t = StatType.valueOf(type.trim().toUpperCase());
            return ResponseEntity.ok(stats.allPerfumes(t, value));
        }
        catch (IllegalArgumentException e)
        {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid type or value."));
        }
    }
}
