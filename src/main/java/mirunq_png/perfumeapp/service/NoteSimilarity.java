package mirunq_png.perfumeapp.service;

import mirunq_png.perfumeapp.model.NoteLayer;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class NoteSimilarity
{
    public record Pair(int noteId, NoteLayer layer) {}

    private static final Map<NoteLayer, Double> LAYER_WEIGHT =
            Map.of(NoteLayer.TOP, 0.20, NoteLayer.HEART, 0.35, NoteLayer.BASE, 0.45);

    private final NoteRarity rarity;

    public NoteSimilarity(NoteRarity rarity) { this.rarity = rarity; }

    private double weight(Pair p) { return LAYER_WEIGHT.get(p.layer()) * rarity.of(p.noteId()); }

    /** Weighted Jaccard over (note, layer) pairs; 0 if there is nothing to compare. */
    public double jaccard(Set<Pair> a, Set<Pair> b)
    {
        double inter = 0, union = 0;
        for (Pair p : a) { double w = weight(p); union += w; if (b.contains(p)) inter += w; }
        for (Pair p : b) if (!a.contains(p)) union += weight(p);
        return union == 0 ? 0 : inter / union;
    }

    public List<Pair> shared(Set<Pair> a, Set<Pair> b)
    {
        List<Pair> out = new ArrayList<>();
        for (Pair p : a)
            if (b.contains(p))
                out.add(p);
        return out;
    }
}