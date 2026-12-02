package mirunq_png.perfumeapp.service;

import org.springframework.transaction.annotation.Transactional;
import mirunq_png.perfumeapp.db.PerfumeNoteRepository;
import mirunq_png.perfumeapp.db.PerfumeRepository;
import mirunq_png.perfumeapp.model.Perfume;
import mirunq_png.perfumeapp.model.Season;
import mirunq_png.perfumeapp.model.StatType;
import mirunq_png.perfumeapp.model.User;
import mirunq_png.perfumeapp.model.dto.BrandCount;
import mirunq_png.perfumeapp.model.dto.NoteCount;
import mirunq_png.perfumeapp.model.dto.PerfumeSummary;
import mirunq_png.perfumeapp.model.dto.SeasonCount;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class StatsService
{
    private final PerfumeRepository perfumeRepository;
    private final PerfumeNoteRepository perfumeNoteRepository;

    public StatsService(PerfumeRepository perfumeRepository,
                        PerfumeNoteRepository perfumeNoteRepository)
    {
        this.perfumeRepository = perfumeRepository;
        this.perfumeNoteRepository = perfumeNoteRepository;
    }

    public List<NoteCount> notes() { return perfumeNoteRepository.countByNote(); }
    public List<SeasonCount> seasons() { return perfumeRepository.countBySeason(); }
    public List<BrandCount> brands() { return perfumeRepository.countByBrand(); }

    public Map<String, Object> forUser(User user)
    {
        return Map.of(
                "notes", perfumeNoteRepository.countByNoteForUser(user),
                "seasons", perfumeRepository.countBySeasonForUser(user),
                "brands", perfumeRepository.countByBrandForUser(user)
        );
    }
    public Map<String, Object> global() {
        return Map.of(
                "notes", notes(),
                "seasons", seasons(),
                "brands", brands()
        );
    }
    @Transactional(readOnly = true)
    public List<PerfumeSummary> perfumesFor(User user, StatType type, String value)
    {
        List<Perfume> list = switch (type)
        {
            case SEASON -> perfumeRepository.listBySeasonForUser(parseSeason(value), user);
            case BRAND  -> perfumeRepository.listByBrandForUser(value, user);
            case NOTE   -> perfumeRepository.listByNoteForUser(value, user);
        };
        return list.stream().map(PerfumeSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public List<PerfumeSummary> allPerfumes(StatType type, String value)
    {
        List<Perfume> list = switch (type)
        {
            case SEASON -> perfumeRepository.listBySeason(parseSeason(value));
            case BRAND  -> perfumeRepository.listByBrand(value);
            case NOTE   -> perfumeRepository.listByNote(value);
        };
        return list.stream().map(PerfumeSummary::from).toList();
    }

    private Season parseSeason(String value)
    {
        return Season.valueOf(value.trim().toUpperCase()); // throws IllegalArgumentException on bad input
    }
}
