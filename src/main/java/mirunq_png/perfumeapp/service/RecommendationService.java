package mirunq_png.perfumeapp.service;

import mirunq_png.perfumeapp.model.*;
import mirunq_png.perfumeapp.service.NoteSimilarity.Pair;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class RecommendationService
{
    private static final double LAMBDA = 0.7; // relevance vs diversity in MMR
    private static final double MIN_RATING = 3.0; // catalogue scale, 1-5
    private static final int POOL = 1000; // candidates kept before MMR
    private static final double DUPLICATE_SIM = 0.95; // note sets this similar = usually same perfume

    public record Result(int id, String name, String brand, String gender,
                         double rating, int score, String explanation) {}

    private static class Cand
    {
        int id; String name, brand, gender; double rating;
        Set<Pair> notes = new HashSet<>();
        double maxSim, relevance;
        String closest;
        List<Pair> shared = List.of();
    }

    private final JdbcTemplate jdbc;
    private final NoteSimilarity sim;

    public RecommendationService(JdbcTemplate jdbc, NoteSimilarity sim)
    {
        this.jdbc = jdbc;
        this.sim = sim;
    }

    public List<Result> recommend(User user, List<Perfume> owned, boolean novel,
                                  Season season, String gender, List<String> notes, int limit)
    {
        // 1. the user's collection as sets of (note, layer) pairs
        Map<Integer, String> noteNames = new HashMap<>();
        List<String> ownedNames = new ArrayList<>();
        List<Set<Pair>> ownedSets = new ArrayList<>();
        for (Perfume p : owned)
        {
            Set<Pair> s = new HashSet<>();
            for (PerfumeNote pn : p.getNotes())
            {
                s.add(new Pair(pn.getNote().getId(), pn.getLayer()));
                noteNames.put(pn.getNote().getId(), pn.getNote().getName());
            }
            ownedSets.add(s);
            ownedNames.add(p.getBrand().getName() + " " + p.getName());
        }

        // 2. prefilter in SQL: rating, gender, season, not owned, no duplicate listings
//        StringBuilder sql = new StringBuilder("""
//            SELECT DISTINCT ON (regexp_replace(UPPER(b.nume_brand), '[^[:alnum:]]', '', 'g'),
//                                regexp_replace(UPPER(c.nume_parfum), '[^[:alnum:]]', '', 'g'))
//                   c.ctlg_parfum_id, c.nume_parfum, b.nume_brand, c.gender, c.source_rating
//            FROM ctlg_parfumuri c JOIN ctlg_branduri b ON b.ctlg_brand_id = c.ctlg_brand_id
//            WHERE c.source_rating >= ?
//              AND NOT EXISTS (
//                  SELECT 1 FROM prfm_parfumuri p JOIN prfm_branduri pb ON pb.brand_id = p.brand_id
//                  WHERE p.user_id = ? AND p.activ = 1
//                    AND (p.ctlg_parfum_id = c.ctlg_parfum_id
//                         OR (regexp_replace(UPPER(p.nume_parfum), '[^[:alnum:]]', '', 'g')
//                             = regexp_replace(UPPER(c.nume_parfum), '[^[:alnum:]]', '', 'g')
//                             AND regexp_replace(UPPER(pb.nume_brand), '[^[:alnum:]]', '', 'g')
//                             = regexp_replace(UPPER(b.nume_brand), '[^[:alnum:]]', '', 'g'))))
//            """);
        StringBuilder sql = new StringBuilder("""
            SELECT DISTINCT ON (regexp_replace(UPPER(b.nume_brand), '[^[:alnum:]]', '', 'g'),
                                regexp_replace(UPPER(c.nume_parfum), '[^[:alnum:]]', '', 'g'))
                   c.ctlg_parfum_id, c.nume_parfum, b.nume_brand, c.gender, c.source_rating
            FROM ctlg_parfumuri c JOIN ctlg_branduri b ON b.ctlg_brand_id = c.ctlg_brand_id
            WHERE c.source_rating >= ?
              AND NOT EXISTS (
                  SELECT 1 FROM prfm_parfumuri p JOIN prfm_branduri pb ON pb.brand_id = p.brand_id
                  WHERE p.user_id = ? AND p.activ = 1
                    AND (p.ctlg_parfum_id = c.ctlg_parfum_id
                         OR (regexp_replace(UPPER(pb.nume_brand), '[^[:alnum:]]', '', 'g')
                             = regexp_replace(UPPER(b.nume_brand), '[^[:alnum:]]', '', 'g')
                             AND (regexp_replace(UPPER(p.nume_parfum), '[^[:alnum:]]', '', 'g')
                                  = regexp_replace(UPPER(c.nume_parfum), '[^[:alnum:]]', '', 'g')
                                  OR (LENGTH(regexp_replace(UPPER(p.nume_parfum), '[^[:alnum:]]', '', 'g')) >= 6
                                      AND regexp_replace(UPPER(c.nume_parfum), '[^[:alnum:]]', '', 'g')
                                          LIKE '%' || regexp_replace(UPPER(p.nume_parfum), '[^[:alnum:]]', '', 'g'))))))
            """);
        List<Object> args = new ArrayList<>(List.of(MIN_RATING, user.getId()));

        List<String> genders = gender == null ? List.of() : switch (gender)
        {
            case "male" -> List.of("men", "unisex");
            case "female" -> List.of("women", "unisex");
            case "unisex" -> List.of("unisex");
            default -> List.of();
        };
        if (!genders.isEmpty())
        {
            sql.append(" AND c.gender IN (")
                    .append(genders.stream().map(g -> "?").collect(Collectors.joining(",")))
                    .append(")");
            args.addAll(genders);
        }
        if (season != null)
        {
            sql.append(" AND EXISTS (SELECT 1 FROM ctlg_parfum_sezon s"
                    + " WHERE s.ctlg_parfum_id = c.ctlg_parfum_id AND s.season = ?)");
            args.add(season.name());
        }
        for (String n : notes)
        {
            sql.append(" AND EXISTS (SELECT 1 FROM ctlg_parfum_note fn JOIN prfm_note fnn ON fnn.nota_id = fn.nota_id"
                    + " WHERE fn.ctlg_parfum_id = c.ctlg_parfum_id AND UPPER(TRIM(fnn.nume_nota)) = ?)");
            args.add(n);
        }
        sql.append(" ORDER BY regexp_replace(UPPER(b.nume_brand), '[^[:alnum:]]', '', 'g'),"
                + " regexp_replace(UPPER(c.nume_parfum), '[^[:alnum:]]', '', 'g'),"
                + " c.rating_count DESC NULLS LAST");

        List<Cand> cands = jdbc.query(sql.toString(), (rs, i) ->
        {
            Cand c = new Cand();
            c.id = rs.getInt(1);
            c.name = rs.getString(2);
            c.brand = rs.getString(3);
            c.gender = rs.getString(4);
            c.rating = rs.getDouble(5);
            return c;
        }, args.toArray());
        if (cands.isEmpty()) return List.of();

        // 3. notes of all candidates in one query
        Map<Integer, Cand> byId = new HashMap<>();
        for (Cand c : cands) byId.put(c.id, c);
        jdbc.query(con ->
        {
            var ps = con.prepareStatement("""
                SELECT cpn.ctlg_parfum_id, cpn.nota_id, cpn.tip_nota, n.nume_nota
                FROM ctlg_parfum_note cpn JOIN prfm_note n ON n.nota_id = cpn.nota_id
                WHERE cpn.ctlg_parfum_id = ANY (?)""");
            ps.setArray(1, con.createArrayOf("integer", byId.keySet().toArray()));
            return ps;
        }, rs ->
        {
            Cand c = byId.get(rs.getInt(1));
            int noteId = rs.getInt(2);
            c.notes.add(new Pair(noteId, NoteLayer.valueOf(rs.getString(3))));
            noteNames.put(noteId, rs.getString(4));
        });

        // 4. similarity to the collection
        for (Cand c : cands)
        {
            int best = -1;
            for (int i = 0; i < ownedSets.size(); i++)
            {
                double s = sim.jaccard(c.notes, ownedSets.get(i));
                if (s > c.maxSim)
                {
                    c.maxSim = s; best = i;
                }
            }
            if (best >= 0)
            {
                c.closest = ownedNames.get(best);
                c.shared = sim.shared(c.notes, ownedSets.get(best));
            }
            c.relevance = novel ? 1 - c.maxSim : c.maxSim;
        }
        if (!novel) cands.removeIf(c -> c.maxSim == 0);
        cands.removeIf(c -> c.maxSim >= DUPLICATE_SIM);

        // 5. pool: best relevance first, catalogue rating breaks ties
        cands.sort(Comparator.comparingDouble((Cand c) -> c.relevance).reversed()
                .thenComparing(Comparator.comparingDouble((Cand c) -> c.rating).reversed()));
        List<Cand> rest = new ArrayList<>(cands.subList(0, Math.min(POOL, cands.size())));

        // 6. MMR
        List<Cand> chosen = new ArrayList<>();
        while (chosen.size() < limit && !rest.isEmpty())
        {
            Cand best = null;
            double bestVal = -Double.MAX_VALUE;
            for (Cand c : rest)
            {
                double redundancy = 0;
                for (Cand s : chosen)
                    redundancy = Math.max(redundancy, sim.jaccard(c.notes, s.notes));
                double v = LAMBDA * c.relevance - (1 - LAMBDA) * redundancy;
                if (v > bestVal)
                {
                    bestVal = v;
                    best = c;
                }
            }
            chosen.add(best);
            rest.remove(best);
        }

        List<Result> out = new ArrayList<>();
        for (Cand c : chosen)
            out.add(new Result(c.id, c.name, c.brand, c.gender, c.rating,
                    (int) Math.round(c.relevance * 100), explain(c, novel, noteNames)));
        return out;
    }

    private String explain(Cand c, boolean novel, Map<Integer, String> names)
    {
        String shared = c.shared.stream()
                .map(p -> names.get(p.noteId()) + " (" + p.layer().name().toLowerCase() + ")")
                .collect(Collectors.joining(", "));
        if (!novel)
            return "Closest to " + c.closest + ". Shared notes: " + shared + ".";
        if (c.closest == null)
            return "Shares no notes with anything you own.";
        return "Different from your collection; closest is " + c.closest + ", sharing " + shared + ".";
    }
}