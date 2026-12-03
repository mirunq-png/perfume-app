package mirunq_png.perfumeapp.service;

import mirunq_png.perfumeapp.model.*;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.*;

@Disabled() //"Run by hand: remove this line, set DB_URL / DB_USER / DB_PASSWORD, run, then put it back"
class SeasonTuningTest
{
    // same order as the distribution array returned by SeasonInferenceService
    private static final Season[] ORDER = { Season.WINTER, Season.SPRING, Season.SUMMER, Season.FALL };
    private static final double[] GRID = { 0.25, 0.28, 0.30, 0.33, 0.35, 0.40 };
    private static final double[] PRIOR = { 0.217, 0.292, 0.218, 0.273 }; // WINTER, SPRING, SUMMER, FALL

    @Test
    void run() throws Exception
    {
        DriverManagerDataSource ds = new DriverManagerDataSource(
                System.getenv("DB_URL"), System.getenv("DB_USER"), System.getenv("DB_PASSWORD"));
        JdbcTemplate jdbc = new JdbcTemplate(ds);
        SeasonInferenceService svc = new SeasonInferenceService(); // real lexicon from the classpath

        Map<Integer, Perfume> perfumes = new HashMap<>();
        Map<String, Note> noteCache = new HashMap<>();
        jdbc.query("""
            SELECT cpn.ctlg_parfum_id, n.nume_nota, cpn.tip_nota
            FROM ctlg_parfum_note cpn JOIN prfm_note n ON n.nota_id = cpn.nota_id""",
                rs -> {
                    Perfume p = perfumes.computeIfAbsent(rs.getInt(1),
                            k -> new Perfume("x", new Brand("x"), 0, Type.EDP));
                    Note note = noteCache.computeIfAbsent(rs.getString(2), Note::new);
                    p.getNotes().add(new PerfumeNote(p, note, NoteLayer.valueOf(rs.getString(3))));
                });

        Map<Integer, Set<Season>> ref = new HashMap<>();
        jdbc.query("SELECT ctlg_parfum_id, season FROM ctlg_parfum_sezon",
                rs -> { ref.computeIfAbsent(rs.getInt(1), k -> new HashSet<>())
                        .add(Season.valueOf(rs.getString(2))); });

        Map<Integer, double[]> dist = new HashMap<>();
        int withRef = 0;
        for (var e : perfumes.entrySet())
        {
            if (!ref.containsKey(e.getKey())) continue;
            withRef++;
            double[] d = svc.distribution(e.getValue());
            if (d != null) dist.put(e.getKey(), d);
        }
        System.out.printf("%nPerfumes with notes and a reference: %d%n", withRef);
        System.out.printf("Covered by the lexicon (distribution not null): %d (%.1f%%)%n%n",
                dist.size(), 100.0 * dist.size() / withRef);

        int top1 = 0;
        for (var e : dist.entrySet())
        {
            int best = 0;
            for (int i = 1; i < 4; i++) if (e.getValue()[i] > e.getValue()[best]) best = i;
            if (ref.get(e.getKey()).contains(ORDER[best])) top1++;
        }
        System.out.printf("Top-1 season is in the reference set: %.1f%%%n%n", 100.0 * top1 / dist.size());

        double[] RATIOS = { 0.60, 0.70, 0.75, 0.80, 0.85, 0.90, 0.95 };
        System.out.println("ratio | season  |  prec  |  rec   |   F1   ||  exact  | avg#seasons");
        for (double t : RATIOS)
        {
            int[] tp = new int[4], fp = new int[4], fn = new int[4];
            int exact = 0; double predicted = 0;
            for (var e : dist.entrySet())
            {
                //double[] d = e.getValue();
                double[] d = new double[4];
                for (int i = 0; i < 4; i++) d[i] = e.getValue()[i] / PRIOR[i];
                double max = Arrays.stream(d).max().getAsDouble();
                Set<Season> r = ref.get(e.getKey());
                Set<Season> pred = new HashSet<>();
                for (int i = 0; i < 4; i++) if (d[i] >= t * max) pred.add(ORDER[i]);
                predicted += pred.size();
                if (pred.equals(r)) exact++;
                for (int i = 0; i < 4; i++)
                {
                    boolean p = pred.contains(ORDER[i]), g = r.contains(ORDER[i]);
                    if (p && g) tp[i]++; else if (p) fp[i]++; else if (g) fn[i]++;
                }
            }
            for (int i = 0; i < 4; i++)
            {
                double prec = tp[i] + fp[i] == 0 ? 0 : (double) tp[i] / (tp[i] + fp[i]);
                double rec  = tp[i] + fn[i] == 0 ? 0 : (double) tp[i] / (tp[i] + fn[i]);
                double f1   = prec + rec == 0 ? 0 : 2 * prec * rec / (prec + rec);
                System.out.printf("  %.2f | %-7s | %.3f  | %.3f  | %.3f  ||", t, ORDER[i], prec, rec, f1);
                if (i == 0) System.out.printf("  %.1f%%  | %.2f", 100.0 * exact / dist.size(), predicted / dist.size());
                System.out.println();
            }
            System.out.println();
        }
    }
}
