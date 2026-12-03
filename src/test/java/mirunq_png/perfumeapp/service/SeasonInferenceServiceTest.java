package mirunq_png.perfumeapp.service;

import mirunq_png.perfumeapp.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SeasonInferenceServiceTest
{
    private final SeasonInferenceService svc = new SeasonInferenceService(Map.of(
            "VANILLA", new double[]{0.45, 0.05, 0.05, 0.45},
            "ROSE",    new double[]{0.10, 0.50, 0.30, 0.10},
            "MUSK",    new double[]{0.25, 0.25, 0.25, 0.25}));

    private Note note(int id, String name)
    {
        Note n = new Note(name);
        ReflectionTestUtils.setField(n, "id", id);
        return n;
    }

    private Perfume perfume(Object... notesAndLayers)
    {
        Perfume p = new Perfume("A", new Brand("B"), 50, Type.EDP);
        for (int i = 0; i < notesAndLayers.length; i += 2)
            p.getNotes().add(new PerfumeNote(p, (Note) notesAndLayers[i], (NoteLayer) notesAndLayers[i + 1]));
        return p;
    }

    @Test
    void distributionSumsToOne()
    {
        Perfume p = perfume(note(1, "vanilla"), NoteLayer.BASE, note(2, "rose"), NoteLayer.HEART,
                note(3, "musk"), NoteLayer.BASE);
        double[] d = svc.distribution(p);
        assertEquals(1.0, Arrays.stream(d).sum(), 1e-12);
    }

    @Test void tooFewKnownNotesGivesNothing()
    {
        Perfume p = perfume(note(1, "vanilla"), NoteLayer.BASE, note(9, "unknown"), NoteLayer.TOP);
        assertTrue(svc.infer(p).isEmpty());
    }

    @Test void lookupIgnoresCaseAndSpaces()
    {
        Perfume p = perfume(note(1, " Vanilla "), NoteLayer.BASE, note(2, "ROSE"), NoteLayer.HEART,
                note(3, "musk"), NoteLayer.BASE);
        assertNotNull(svc.distribution(p));
    }
}