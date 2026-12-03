package mirunq_png.perfumeapp.service;

import mirunq_png.perfumeapp.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.*;

class SeasonFinalEvalTest
{
    private static final Season[] ORDER = { Season.WINTER, Season.SPRING, Season.SUMMER, Season.FALL };

    @Test
    void run() throws Exception
    {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(
                System.getenv("DB_URL"), System.getenv("DB_USER"), System.getenv("DB_PASSWORD")));
        SeasonInferenceService svc = new SeasonInferenceService();

        // hand-labelled perfumes: seasons set by the user (inferred = FALSE), active only
        Map<Integer, String> names = new LinkedHashMap<>();
        jdbc.query("""
            SELECT DISTINCT p.parfum_id, p.nume_parfum
            FROM prfm_parfumuri p JOIN prfm_parfum_sezon s ON s.parfum_id = p.parfum_id
            WHERE p.activ = 1 AND s.inferred = FALSE
            ORDER BY p.parfum_id""",
                rs -> { names.put(rs.getInt(1), rs.getString(2)); });

        Map<Integer, Perfume> perfumes = new HashMap<>();
        Map<String, Note> noteCache = new HashMap<>();
        jdbc.query("""
            SELECT pn.parfum_id, n.nume_nota, pn.tip_nota
            FROM prfm_parfum_note pn JOIN prfm_note n ON n.nota_id = pn.nota_id""",
                rs -> {
                    if (!names.containsKey(rs.getInt(1))) return;
                    Perfume p = perfumes.computeIfAbsent(rs.getInt(1),
                            k -> new Perfume("x", new Brand("x"), 0, Type.EDP));
                    Note note = noteCache.computeIfAbsent(rs.getString(2), Note::new);
                    p.getNotes().add(new PerfumeNote(p, note, NoteLayer.valueOf(rs.getString(3))));
                });

        Map<Integer, Set<Season>> gold = new HashMap<>();
        jdbc.query("SELECT parfum_id, season FROM prfm_parfum_sezon WHERE inferred = FALSE",
                rs -> { gold.computeIfAbsent(rs.getInt(1), k -> new HashSet<>())
                        .add(Season.valueOf(rs.getString(2))); });

        int n = 0, covered = 0, exact = 0, top1 = 0;
        double predicted = 0;
        int[] tp = new int[4], fp = new int[4], fn = new int[4];
        System.out.println("\nperfume | gold | predicted");
        for (var e : names.entrySet())
        {
            Perfume p = perfumes.get(e.getKey());
            n++;
            if (p == null) { System.out.println(e.getValue() + " | no notes"); continue; }
            List<SeasonInferenceService.Inferred> inf = svc.infer(p);
            if (inf.isEmpty()) { System.out.println(e.getValue() + " | " + gold.get(e.getKey()) + " | not covered"); continue; }
            covered++;
            Set<Season> pred = new HashSet<>();
            Season best = inf.get(0).season();
            double bestScore = -1;
            for (var i : inf) { pred.add(i.season()); if (i.confidence() > bestScore) { bestScore = i.confidence(); best = i.season(); } }
            Set<Season> g = gold.get(e.getKey());
            predicted += pred.size();
            if (pred.equals(g)) exact++;
            if (g.contains(best)) top1++;
            for (int i = 0; i < 4; i++)
            {
                boolean a = pred.contains(ORDER[i]), b = g.contains(ORDER[i]);
                if (a && b) tp[i]++; else if (a) fp[i]++; else if (b) fn[i]++;
            }
            System.out.println(e.getValue() + " | " + g + " | " + pred);
        }
        System.out.printf("%nLabelled perfumes: %d, covered: %d%n", n, covered);
        System.out.printf("Exact match: %.1f%%   Top-1 in gold: %.1f%%   Avg predicted seasons: %.2f%n",
                100.0 * exact / covered, 100.0 * top1 / covered, predicted / covered);
        for (int i = 0; i < 4; i++)
        {
            double prec = tp[i] + fp[i] == 0 ? 0 : (double) tp[i] / (tp[i] + fp[i]);
            double rec  = tp[i] + fn[i] == 0 ? 0 : (double) tp[i] / (tp[i] + fn[i]);
            double f1   = prec + rec == 0 ? 0 : 2 * prec * rec / (prec + rec);
            System.out.printf("%-7s prec %.3f  rec %.3f  F1 %.3f%n", ORDER[i], prec, rec, f1);
        }
    }
}