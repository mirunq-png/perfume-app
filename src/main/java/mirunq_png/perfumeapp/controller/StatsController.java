package mirunq_png.perfumeapp.controller;

import mirunq_png.perfumeapp.model.StatType;
import mirunq_png.perfumeapp.model.User;
import mirunq_png.perfumeapp.service.StatsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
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

    @GetMapping("/me/perfumes")
    public ResponseEntity<?> myPerfumes(@AuthenticationPrincipal User user,
                                        @RequestParam String type,
                                        @RequestParam String value)
    {
        try
        {
            StatType t = StatType.valueOf(type.trim().toUpperCase());
            return ResponseEntity.ok(stats.perfumesFor(user, t, value));
        } catch (IllegalArgumentException e)
        {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid type or value."));
        }
    }
}
