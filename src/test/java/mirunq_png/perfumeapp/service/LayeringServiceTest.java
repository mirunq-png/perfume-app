package mirunq_png.perfumeapp.service;

import mirunq_png.perfumeapp.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LayeringServiceTest
{
    private final NoteRarity rarity = new NoteRarity(Map.of(1, 0.9, 2, 0.5, 3, 0.2), 0.5);
    private final LayeringService svc = new LayeringService(new NoteSimilarity(rarity));

    private Note note(int id, String name)
    {
        Note n = new Note(name);
        ReflectionTestUtils.setField(n, "id", id); // ids are DB-generated, so set them manually
        return n;
    }

    private Perfume perfume(String name, Object... notesAndLayers)
    {
        Perfume p = new Perfume(name, new Brand("B"), 50, Type.EDP);
        for (int i = 0; i < notesAndLayers.length; i += 2)
            p.getNotes().add(new PerfumeNote(p, (Note) notesAndLayers[i], (NoteLayer) notesAndLayers[i + 1]));
        return p;
    }

    @Test void symmetry()
    {
        Perfume a = perfume("A", note(1, "vanilla"), NoteLayer.BASE, note(2, "rose"), NoteLayer.HEART);
        Perfume b = perfume("B", note(1, "vanilla"), NoteLayer.BASE, note(3, "lemon"), NoteLayer.TOP);
        assertEquals(svc.calculateScore(a, b), svc.calculateScore(b, a), 1e-12);
    }

    @Test void rangeIsZeroToOne()
    {
        Perfume a = perfume("A", note(1, "vanilla"), NoteLayer.BASE);
        Perfume b = perfume("B", note(3, "lemon"), NoteLayer.TOP);
        double s = svc.calculateScore(a, b);
        assertTrue(s >= 0 && s <= 1);
    }

    @Test void identicalNotesGiveFullNoteOverlap()
    {
        Perfume a = perfume("A", note(1, "vanilla"), NoteLayer.BASE, note(2, "rose"), NoteLayer.HEART);
        Perfume b = perfume("B", note(1, "vanilla"), NoteLayer.BASE, note(2, "rose"), NoteLayer.HEART);
        assertEquals(1.0, svc.score(a, b).sharedNotes(), 1e-12);
    }

    @Test void nullRatingDoesNotThrowAndIsSkipped()
    {
        Perfume a = perfume("A", note(1, "vanilla"), NoteLayer.BASE);
        Perfume b = perfume("B", note(1, "vanilla"), NoteLayer.BASE);
        a.setRating(null);
        assertNull(svc.score(a, b).rating());
    }

    @Test void sameNoteInDifferentLayerIsNotShared()
    {
        Perfume a = perfume("A", note(1, "vanilla"), NoteLayer.BASE);
        Perfume b = perfume("B", note(1, "vanilla"), NoteLayer.TOP);
        assertEquals(0.0, svc.score(a, b).sharedNotes(), 1e-12);
    }
}