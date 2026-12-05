package mirunq_png.perfumeapp.controller;

import mirunq_png.perfumeapp.db.PerfumeRepository;
import mirunq_png.perfumeapp.db.UserRepository;
import mirunq_png.perfumeapp.model.*;
import mirunq_png.perfumeapp.service.RecommendationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/recommendation")
public class RecommendationController
{
    private final RecommendationService recommendationService;
    private final PerfumeRepository perfumeRepository;
    private final UserRepository userRepository;

    public RecommendationController(RecommendationService recommendationService,
                                    PerfumeRepository perfumeRepository, UserRepository userRepository)
    {
        this.recommendationService = recommendationService;
        this.perfumeRepository = perfumeRepository;
        this.userRepository = userRepository;
    }

    @GetMapping
    public ResponseEntity<?> get(@RequestParam(defaultValue="similar") String mode,
                                 @RequestParam(required=false) String season,
                                 @RequestParam(required=false) String gender,
                                 @RequestParam(required=false) List<String> notes,
                                 @RequestParam(defaultValue="5") int limit)
    {
        if (!mode.equals("similar") && !mode.equals("new"))
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid mode."));

        Season s = null;
        if (season != null && !season.isBlank())
        {
            try
            {
                s = Season.valueOf(season.trim().toUpperCase());
            } catch (IllegalArgumentException e)
            {
                return ResponseEntity.badRequest().body(Map.of("error", "Invalid season."));
            }
        }

        String g = gender == null || gender.isBlank() ? null : gender.trim().toLowerCase();
        if (g != null && !Set.of("male", "female", "unisex").contains(g))
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid gender."));
        List<String> noteList = notes == null ? List.of() : notes.stream()
                .map(n -> n.trim().toUpperCase()).filter(n -> !n.isEmpty()).distinct().limit(5).toList();
        User user = getCurrentUser();
        List<Perfume> owned = perfumeRepository.findByActivAndUser(1, user);
        limit = Math.min(Math.max(limit, 1), 20);
        return ResponseEntity.ok(recommendationService.recommend(user, owned, mode.equals("new"), s, g, noteList, limit));
    }

    private User getCurrentUser()
    {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        if (principal instanceof User user)
        {
            return user;
        }
        else if (principal instanceof org.springframework.security.core.userdetails.UserDetails userDetails)
        {
            return userRepository.findByUsername(userDetails.getUsername())
                    .orElseThrow(() -> new RuntimeException("User not found"));
        }
        else if (principal instanceof String username)
        {
            return userRepository.findByUsername(username)
                    .orElseThrow(() -> new RuntimeException("User not found"));
        }

        throw new IllegalStateException("Unexpected principal type: " + principal.getClass());
    }
}