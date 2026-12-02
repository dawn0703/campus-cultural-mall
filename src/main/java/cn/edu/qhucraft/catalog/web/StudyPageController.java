package cn.edu.qhucraft.catalog.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Controller
public class StudyPageController {
    private static final List<StudyBook> BOOKS = List.of(
            new StudyBook("asc", "超算起跑线", "ASC 世界大学生超级计算机竞赛", "从并行效率、任务划分到性能分析，练习如何找到计算瓶颈。"),
            new StudyBook("acm", "算法进阶簿", "ACM / ICPC 算法竞赛", "从数据结构和图论题出发，练习把思路写成正确、够快的算法。"),
            new StudyBook("cet4", "四级稳步练", "CET-4 大学英语四级", "从短文理解和翻译入手，练习定位信息、读懂上下文和组织表达。"),
            new StudyBook("cet6", "六级深读册", "CET-6 大学英语六级", "用较长文段练习推断作者观点、辨析论据，并完成简洁准确的翻译。")
    );

    private static final String CET_OUTLINE = "https://cet.neea.edu.cn/xhtml1/folder/16113/1588-1.htm";
    private static final Map<String, List<StudyMaterial>> REFERENCES = Map.of(
            "acm", List.of(
                    new StudyMaterial("2024 ICPC 世界总决赛题册", "PDF · 官方站点", "https://icpc.global/worldfinals/problems/2024-ICPC-World-Finals/icpc2024.pdf"),
                    new StudyMaterial("2025 ICPC 世界总决赛正赛题", "题目目录 · 官方站点", "https://worldfinals.icpc.global/problems/2025/finals/index.html")),
            "cet4", List.of(new StudyMaterial("四级官方大纲及样卷", "官方样卷", CET_OUTLINE)),
            "cet6", List.of(new StudyMaterial("六级官方大纲及样卷", "官方样卷", CET_OUTLINE))
    );
    private static final List<AscPdf> ASC_PDFS = List.of(
            new AscPdf("2024", "2024 ASC 决赛任务说明", "PDF · 决赛任务"),
            new AscPdf("2025", "2025 ASC 决赛通知", "PDF · 赛务通知"),
            new AscPdf("2026", "2026 ASC 决赛小组任务说明", "PDF · 小组任务")
    );
    private final Path materialRoot;

    public StudyPageController(@Value("${study.material-root:runtime/study-materials}") String materialRoot) {
        this.materialRoot = Path.of(materialRoot);
    }

    @GetMapping("/products/study")
    public String study(Model model) {
        model.addAttribute("books", BOOKS);
        var asc = ASC_PDFS.stream().filter(pdf -> ascResource(pdf).isReadable())
                .map(pdf -> new StudyMaterial(pdf.title(), pdf.type(), "/products/study/files/asc/" + pdf.year() + ".pdf"))
                .toList();
        model.addAttribute("materials", Map.of("asc", asc, "acm", REFERENCES.get("acm"),
                "cet4", REFERENCES.get("cet4"), "cet6", REFERENCES.get("cet6")));
        return "catalog/study";
    }

    @GetMapping("/products/study/files/asc/{year}.pdf")
    public ResponseEntity<Resource> ascPdf(@PathVariable String year) {
        var pdf = ASC_PDFS.stream().filter(item -> item.year().equals(year)).findFirst();
        if (pdf.isEmpty()) return ResponseEntity.notFound().build();
        Resource file = ascResource(pdf.get());
        if (!file.isReadable()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(file.getFilename()).build().toString())
                .body(file);
    }

    private Resource ascResource(AscPdf pdf) {
        return new FileSystemResource(materialRoot.resolve("asc-" + pdf.year() + ".pdf"));
    }

    private record AscPdf(String year, String title, String type) {}
    public record StudyMaterial(String title, String type, String url) {}

    @GetMapping("/products/study/samples/{slug}")
    public ResponseEntity<Resource> sample(@PathVariable String slug) {
        var book = BOOKS.stream().filter(item -> item.slug().equals(slug)).findFirst();
        if (book.isEmpty()) return ResponseEntity.notFound().build();
        Resource sample = new ClassPathResource("static/study-samples/" + book.get().slug() + ".txt");
        if (!sample.isReadable()) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(book.get().slug() + "-sample.txt").build().toString())
                .body(sample);
    }

    public record StudyBook(String slug, String title, String subject, String description) {
        public String getSampleUrl() {
            return "/products/study/samples/" + slug;
        }
    }
}
