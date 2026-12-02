package mirunq_png.perfumeapp.model.dto;

import mirunq_png.perfumeapp.model.Perfume;

public record PerfumeSummary (int id, String name, String brand, int ml, Double rating, String owner)
{
    public static PerfumeSummary from(Perfume p)
    {
        return new PerfumeSummary(
                p.getId(),
                p.getName(),
                p.getBrand().getName(),
                p.getMl(),
                p.getRating(),
                p.getUser().getUsername());
    }
}
