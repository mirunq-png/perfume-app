package mirunq_png.perfumeapp.service;

import mirunq_png.perfumeapp.model.NoteLayer;
import mirunq_png.perfumeapp.model.Perfume;
import mirunq_png.perfumeapp.model.PerfumeNote;
import mirunq_png.perfumeapp.model.Season;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component
public class SeasonInferenceService
{
    public record Inferred(Season season, double confidence) {}

    // fixed order, so the CSV columns never depend on the enum's declaration order
    private static final Season[] ORDER = { Season.WINTER, Season.SPRING, Season.SUMMER, Season.FALL };
    private static final Map<NoteLayer, Double> LAYER_WEIGHT =
            Map.of(NoteLayer.TOP, 0.20, NoteLayer.HEART, 0.35, NoteLayer.BASE, 0.45);

    static final double RATIO = 0.75;   // tuned on ctlg_parfum_sezon
    static final int MIN_NOTES = 3;            // fewer matched notes -> no inference
    static final double MIN_COVERAGE = 0.5;    // matched weight / total weight

    private static final Logger log = (Logger) LoggerFactory.getLogger(SeasonInferenceService.class);
    private final Map<String, double[]> lexicon;

    public SeasonInferenceService() throws IOException
    {
        Map<String, double[]> map = new HashMap<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                new ClassPathResource("season-lexicon.csv").getInputStream(), StandardCharsets.UTF_8)))
        {
            r.readLine(); // header
            String line;
            while ((line = r.readLine()) != null)
            {
                if (line.isBlank()) continue;
                // the last four fields are numbers, everything before them is the note name
                String[] f = line.split(",");
                int n = f.length;
                String name = String.join(",", Arrays.copyOfRange(f, 0, n - 4)).replace("\"", "").trim().toUpperCase();

                double[] d = new double[4];
                for (int i = 0; i < 4; i++) d[i] = Double.parseDouble(f[n - 4 + i].trim());
                map.put(name, d);
            }
        }
        this.lexicon = Map.copyOf(map);
        log.info("Season lexicon loaded: {} notes");
    }

    // for unit tests
    SeasonInferenceService(Map<String, double[]> lexicon) { this.lexicon = lexicon; }

    /** Season distribution (sums to 1), or null if too little of the perfume is covered by the lexicon. */
    public double[] distribution(Perfume p)
    {
        double[] sum = new double[4];
        double found = 0, total = 0;
        int matched = 0;
        for (PerfumeNote pn : p.getNotes())
        {
            double w = LAYER_WEIGHT.get(pn.getLayer());
            total += w;
            double[] d = lexicon.get(pn.getNote().getName().trim().toUpperCase());
            if (d == null) continue;
            matched++;
            found += w;
            for (int i = 0; i < 4; i++) sum[i] += w * d[i];
        }
        if (matched < MIN_NOTES || total == 0 || found / total < MIN_COVERAGE) return null;
        for (int i = 0; i < 4; i++) sum[i] /= found;
        return sum;
    }

    public List<Inferred> infer(Perfume p)
    {
        double[] dist = distribution(p);
        if (dist == null) return List.of();
        double max = Arrays.stream(dist).max().getAsDouble();
        List<Inferred> out = new ArrayList<>();
        for (int i = 0; i < 4; i++)
            if (dist[i] >= RATIO * max)
                out.add(new Inferred(ORDER[i], Math.round(dist[i] * 1000) / 1000.0));
        return out;
    }
}
