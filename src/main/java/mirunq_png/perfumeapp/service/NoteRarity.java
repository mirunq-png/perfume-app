package mirunq_png.perfumeapp.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
public class NoteRarity
{
    private final Map<Integer, Double> rarityByNoteId;
    private final double defaultRarity;

    @Autowired
    public NoteRarity(JdbcTemplate jdbc)
    {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM ctlg_parfumuri", Integer.class);
        double total = Math.max(n == null ? 1 : n, 2);
        Map<Integer, Double> map = new HashMap<>();
        jdbc.query("SELECT nota_id, COUNT(DISTINCT ctlg_parfum_id) AS df FROM ctlg_parfum_note GROUP BY nota_id",
                rs -> {
                    int df = Math.max(rs.getInt("df"), 1);
                    // IDF normalised to [0,1]: a note in every perfume -> 0, in one perfume -> 1
                    map.put(rs.getInt("nota_id"), Math.log(total / df) / Math.log(total));
                });
        this.rarityByNoteId = Map.copyOf(map);
        // notes not in the catalogue (user-typed) get the average rarity instead of the maximum
        this.defaultRarity = map.values().stream().mapToDouble(Double::doubleValue).average().orElse(0.5);
    }

    // for unit tests
    NoteRarity(Map<Integer, Double> map, double defaultRarity)
    {
        this.rarityByNoteId = map;
        this.defaultRarity = defaultRarity;
    }

    public double of(int noteId)
    {
        return rarityByNoteId.getOrDefault(noteId, defaultRarity);
    }
}