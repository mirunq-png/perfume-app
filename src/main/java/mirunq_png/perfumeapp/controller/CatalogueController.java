package mirunq_png.perfumeapp.controller;

import jakarta.transaction.Transactional;
import mirunq_png.perfumeapp.db.BrandRepository;
import mirunq_png.perfumeapp.db.NoteRepository;
import mirunq_png.perfumeapp.db.PerfumeRepository;
import mirunq_png.perfumeapp.db.UserRepository;
import mirunq_png.perfumeapp.model.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/catalogue")
public class CatalogueController
{
    private final JdbcTemplate jdbc;
    private final PerfumeRepository perfumeRepository;
    private final BrandRepository brandRepository;
    private final NoteRepository noteRepository;
    private final UserRepository userRepository;

    public CatalogueController(JdbcTemplate jdbc, PerfumeRepository perfumeRepository, BrandRepository brandRepository, NoteRepository noteRepository, UserRepository userRepository) {
        this.jdbc = jdbc;
        this.perfumeRepository = perfumeRepository;
        this.brandRepository = brandRepository;
        this.noteRepository = noteRepository;
        this.userRepository = userRepository;
    }

    @GetMapping
    public List<Map<String, Object>> search(@RequestParam String q,
                                            @RequestParam(defaultValue="0") int page,
                                            @RequestParam(defaultValue="20") int size)
    {
        User user = getCurrentUser();
        size = Math.min(Math.max(size, 1), 50);
        String pattern = "%" + q.trim().replace(' ', '%') + "%";
        return jdbc.queryForList("""
            SELECT c.ctlg_parfum_id AS id, c.nume_parfum AS name, b.nume_brand AS brand,
                   c.gender, c.is_body_mist AS "bodyMist", c.source_rating AS rating,
                   EXISTS (SELECT 1 FROM prfm_parfumuri p
                           WHERE p.ctlg_parfum_id = c.ctlg_parfum_id
                             AND p.user_id = ? AND p.activ = 1) AS owned
            FROM ctlg_parfumuri c JOIN ctlg_branduri b ON b.ctlg_brand_id = c.ctlg_brand_id
            WHERE (b.nume_brand || ' ' || c.nume_parfum) ILIKE ?
            ORDER BY c.rating_count DESC NULLS LAST, c.nume_parfum
            LIMIT ? OFFSET ?
            """, user.getId(), pattern, size, page * size);
    }

    @PostMapping("/{id}/add")
    @Transactional
    public ResponseEntity<?> add(@PathVariable int id)
    {
        User user = getCurrentUser();
        List<Map<String, Object>> rows = jdbc.queryForList("""
            SELECT c.nume_parfum, c.is_body_mist, c.ctlg_brand_id, b.nume_brand, b.prfm_brand_id
            FROM ctlg_parfumuri c JOIN ctlg_branduri b ON b.ctlg_brand_id = c.ctlg_brand_id
            WHERE c.ctlg_parfum_id = ?""", id);
        if (rows.isEmpty()) return ResponseEntity.notFound().build();
        Map<String, Object> row = rows.get(0);
        String name = (String) row.get("nume_parfum");
        String brandName = ((String) row.get("nume_brand")).trim();

        // brand: use the stored link, otherwise match/create by name and store the link
        Brand brand;
        Integer linked = (Integer) row.get("prfm_brand_id");
        if (linked != null)
            brand = brandRepository.findById(linked).orElseThrow();
        else
        {
            brand = brandRepository.findFirstByNameIgnoreCase(brandName)
                    .orElseGet(() -> brandRepository.save(new Brand(brandName)));
            jdbc.update("UPDATE ctlg_branduri SET prfm_brand_id = ? WHERE ctlg_brand_id = ?",
                    brand.getId(), row.get("ctlg_brand_id"));
        }

        // already owned? (same rule as addPerfume)
        Optional<Perfume> existing = perfumeRepository
                .findByNameIgnoreCaseAndBrand_NameIgnoreCaseAndUser(name, brand.getName(), user);
        if (existing.isPresent())
        {
            Perfume e = existing.get();
            if (e.getActiv() == 1)
                return ResponseEntity.badRequest().body(Map.of("error", "This perfume is already in your collection."));
            e.setActiv(1);
            perfumeRepository.save(e);
            return ResponseEntity.ok(Map.of("message", "Perfume re-enabled successfully!"));
        }

        Type type = (Boolean) row.get("is_body_mist") ? Type.BM : Type.EDP;
        Perfume p = new Perfume(name, brand, null, type); // ml and rating stay null
        p.setUser(user);
        p.setCatalogueId(id);

        jdbc.query("SELECT nota_id, tip_nota FROM ctlg_parfum_note WHERE ctlg_parfum_id = ?",
                rs -> {
                    Note note = noteRepository.findById(rs.getInt("nota_id")).orElseThrow();
                    p.getNotes().add(new PerfumeNote(p, note, NoteLayer.valueOf(rs.getString("tip_nota"))));
                }, id);
        perfumeRepository.save(p);

        jdbc.update("""
            INSERT INTO prfm_parfum_sezon (parfum_id, season, inferred, confidence)
            SELECT ?, season, TRUE, confidence FROM ctlg_parfum_sezon WHERE ctlg_parfum_id = ?""",
                p.getId(), id);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "Perfume added successfully!"));
    }

    // maybe move to shared helper later; taken from PerfumeController
    private User getCurrentUser()
    {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();

        if (principal instanceof User user) {
            return user;
        } else if (principal instanceof org.springframework.security.core.userdetails.UserDetails userDetails) {
            return userRepository.findByUsername(userDetails.getUsername())
                    .orElseThrow(() -> new RuntimeException("User not found"));
        } else if (principal instanceof String username) {
            return userRepository.findByUsername(username)
                    .orElseThrow(() -> new RuntimeException("User not found"));
        }

        throw new IllegalStateException("Unexpected principal type: " + principal.getClass());
    }
}