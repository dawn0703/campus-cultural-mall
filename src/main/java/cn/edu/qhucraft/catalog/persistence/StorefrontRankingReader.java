package cn.edu.qhucraft.catalog.persistence;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
@Profile("mysql")
public class StorefrontRankingReader {
    private final JdbcTemplate jdbc;
    private final Path demoFile;

    public StorefrontRankingReader(JdbcTemplate jdbc, @Value("${ranking.demo-file:runtime/ranking-demo.tsv}") String demoFile) {
        this.jdbc = jdbc;
        this.demoFile = Path.of(demoFile);
    }

    public Rankings read(boolean demoRequested) {
        var sample = demoRequested ? demoCounts() : Map.<Long, Counts>of();
        var rows = jdbc.query("""
                SELECT p.id, p.name, COALESCE(f.total, 0) AS favorites, COALESCE(s.total, 0) AS sales
                FROM product p
                LEFT JOIN (SELECT product_id, COUNT(*) AS total FROM favorite GROUP BY product_id) f ON f.product_id = p.id
                LEFT JOIN (SELECT sku.product_id, SUM(i.quantity) AS total
                           FROM order_item i JOIN mall_order o ON o.id = i.order_id
                           JOIN product_sku sku ON sku.id = i.sku_id
                           WHERE o.status = 'COMPLETED' GROUP BY sku.product_id) s ON s.product_id = p.id
                WHERE p.status = 'ON_SALE'
                """, (rs, i) -> {
            long id = rs.getLong("id");
            Counts counts = sample.isEmpty() ? new Counts(rs.getLong("favorites"), rs.getLong("sales"))
                    : sample.getOrDefault(id, new Counts(0, 0));
            return new RankedProduct(id, rs.getString("name"), counts.favorites(), counts.sales());
        });
        return new Rankings(rows.stream().filter(p -> p.favorites() > 0)
                .sorted(Comparator.comparingLong(RankedProduct::favorites).reversed().thenComparingLong(RankedProduct::id)).limit(10).toList(),
                rows.stream().filter(p -> p.sales() > 0)
                .sorted(Comparator.comparingLong(RankedProduct::sales).reversed().thenComparingLong(RankedProduct::id)).limit(10).toList(),
                !sample.isEmpty(), Files.isRegularFile(demoFile));
    }

    private Map<Long, Counts> demoCounts() {
        if (!Files.isRegularFile(demoFile)) return Map.of();
        Map<Long, Counts> result = new HashMap<>();
        try (var lines = Files.lines(demoFile)) {
            lines.filter(line -> !line.isBlank() && !line.startsWith("#")).limit(1000).forEach(line -> {
                var fields = line.split("\\t");
                if (fields.length != 3) return;
                try {
                    long id = Long.parseLong(fields[0]), favorites = Long.parseLong(fields[1]), sales = Long.parseLong(fields[2]);
                    if (id > 0 && favorites >= 0 && sales >= 0) result.put(id, new Counts(favorites, sales));
                } catch (NumberFormatException ignored) { /* A malformed preview entry is not data. */ }
            });
        } catch (IOException | java.io.UncheckedIOException ignored) {
            return Map.of();
        }
        return result;
    }

    private record Counts(long favorites, long sales) {}
    public record RankedProduct(long id, String name, long favorites, long sales) {}
    public record Rankings(List<RankedProduct> favorites, List<RankedProduct> sales, boolean demo, boolean demoAvailable) {}
}
