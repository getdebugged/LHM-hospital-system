package lhm.report;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Bridge pattern - <b>ConcreteImplementor</b>.
 * <p>
 * Saves the report as a PDF file. A small PDF writer is included so the
 * program has no third-party dependencies: it lays the text out in Courier,
 * 60 lines per A4 page.
 */
public class PdfFileOutput implements ReportOutput {

    private static final int LINES_PER_PAGE = 60;
    private static final int FONT_SIZE = 9;
    private static final int LEADING = 12;

    private final Path filePath;

    public PdfFileOutput(Path filePath) {
        this.filePath = Objects.requireNonNull(filePath);
    }

    public Path getFilePath() {
        return filePath;
    }

    @Override
    public void write(String content) {
        try {
            Path parent = filePath.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(filePath, buildPdf(content.lines().toList()));
            System.out.println("      >> PDF saved to " + filePath);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write PDF " + filePath, e);
        }
    }

    /** The output is ready if the target folder exists or can be created. */
    @Override
    public boolean isReady() {
        Path parent = filePath.toAbsolutePath().getParent();
        return parent == null || Files.isDirectory(parent) || !Files.exists(parent);
    }

    @Override
    public String describe() {
        return "PDF file '" + filePath + "'";
    }

    /** Builds a minimal, valid PDF 1.4 document containing the given lines. */
    private byte[] buildPdf(List<String> lines) {
        List<List<String>> pages = new ArrayList<>();
        for (int i = 0; i < Math.max(1, lines.size()); i += LINES_PER_PAGE) {
            pages.add(lines.subList(Math.min(i, lines.size()), Math.min(i + LINES_PER_PAGE, lines.size())));
        }
        // Object numbers: 1 catalog, 2 pages, 3 font, then a page + content pair per page.
        List<String> objects = new ArrayList<>();
        StringBuilder kids = new StringBuilder();
        for (int p = 0; p < pages.size(); p++) {
            kids.append(4 + p * 2).append(" 0 R ");
        }
        objects.add("<< /Type /Catalog /Pages 2 0 R >>");
        objects.add("<< /Type /Pages /Kids [" + kids.toString().trim() + "] /Count " + pages.size() + " >>");
        objects.add("<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>");
        for (int p = 0; p < pages.size(); p++) {
            int contentObj = 5 + p * 2;
            objects.add("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] "
                    + "/Resources << /Font << /F1 3 0 R >> >> /Contents " + contentObj + " 0 R >>");
            String stream = pageStream(pages.get(p));
            objects.add("<< /Length " + stream.getBytes(StandardCharsets.ISO_8859_1).length + " >>\nstream\n"
                    + stream + "\nendstream");
        }
        StringBuilder pdf = new StringBuilder("%PDF-1.4\n");
        List<Integer> offsets = new ArrayList<>();
        for (int i = 0; i < objects.size(); i++) {
            offsets.add(pdf.toString().getBytes(StandardCharsets.ISO_8859_1).length);
            pdf.append(i + 1).append(" 0 obj\n").append(objects.get(i)).append("\nendobj\n");
        }
        int xref = pdf.toString().getBytes(StandardCharsets.ISO_8859_1).length;
        pdf.append("xref\n0 ").append(objects.size() + 1).append("\n0000000000 65535 f \n");
        for (int offset : offsets) {
            pdf.append(String.format("%010d 00000 n \n", offset));
        }
        pdf.append("trailer\n<< /Size ").append(objects.size() + 1).append(" /Root 1 0 R >>\nstartxref\n")
                .append(xref).append("\n%%EOF\n");
        return pdf.toString().getBytes(StandardCharsets.ISO_8859_1);
    }

    private String pageStream(List<String> lines) {
        StringBuilder s = new StringBuilder("BT /F1 " + FONT_SIZE + " Tf " + LEADING + " TL 40 800 Td\n");
        for (String line : lines) {
            s.append('(').append(escape(line)).append(") Tj T*\n");
        }
        return s.append("ET").toString();
    }

    /** Escapes PDF string delimiters and replaces characters Courier cannot show. */
    private static String escape(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c == '(' || c == ')' || c == '\\') {
                out.append('\\').append(c);
            } else if (c < 32 || c > 126) {
                out.append('?');
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
