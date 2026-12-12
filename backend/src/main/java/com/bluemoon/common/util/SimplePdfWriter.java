package com.bluemoon.common.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.DeflaterOutputStream;

/**
 * Bộ ghi PDF tối giản (A4, thuần JDK, không cần thư viện ngoài) dùng cho bảng kê / thông báo thu phí (UC-FIN-008).
 * Nhúng font TrueType Unicode (DejaVu Sans, đặt trong resources/fonts) để hiển thị đúng tiếng Việt.
 * Hỗ trợ: đoạn văn, bảng có xuống dòng tự động, ngắt trang tự động.
 */
public final class SimplePdfWriter {

    public static final float PAGE_W = 595.28f;
    public static final float PAGE_H = 841.89f;
    public static final float MARGIN = 40f;

    private final TtfFont regular;
    private final TtfFont bold;
    private final List<StringBuilder> pages = new ArrayList<>();
    private StringBuilder cur;
    private float y; // khoảng cách từ mép trên trang

    public SimplePdfWriter() {
        this("/fonts/DejaVuSans.ttf", "/fonts/DejaVuSans-Bold.ttf");
    }

    public SimplePdfWriter(String regularResource, String boldResource) {
        this.regular = TtfFont.load(regularResource);
        this.bold = TtfFont.load(boldResource);
        newPage();
    }

    // ------------------------------------------------------------------ layout API

    public void newPage() {
        cur = new StringBuilder();
        pages.add(cur);
        y = MARGIN;
    }

    public void space(float h) {
        y += h;
    }

    public float remaining() {
        return PAGE_H - MARGIN - y;
    }

    /** Sang trang mới nếu không đủ chỗ cho h điểm. */
    public void ensureSpace(float h) {
        if (y + h > PAGE_H - MARGIN) newPage();
    }

    /** Ghi đoạn văn tự xuống dòng. align: 0 trái, 1 giữa, 2 phải. */
    public void paragraph(String text, float size, boolean isBold, int align) {
        float maxW = PAGE_W - 2 * MARGIN;
        float lineH = size * 1.35f;
        for (String line : wrap(text, maxW, size, isBold)) {
            ensureSpace(lineH);
            float w = width(line, size, isBold);
            float x = align == 1 ? (PAGE_W - w) / 2 : align == 2 ? PAGE_W - MARGIN - w : MARGIN;
            drawText(x, y + size, size, isBold, line);
            y += lineH;
        }
    }

    public void hr() {
        ensureSpace(6);
        y += 3;
        cur.append("0.5 w ").append(f(MARGIN)).append(' ').append(f(PAGE_H - y)).append(" m ")
                .append(f(PAGE_W - MARGIN)).append(' ').append(f(PAGE_H - y)).append(" l S\n");
        y += 3;
    }

    /**
     * Một dòng bảng. widths: độ rộng cột (tổng nên bằng PAGE_W - 2*MARGIN = 515).
     * rightAlign[i] = true để căn phải cột i. shaded = tô nền xám (dòng tiêu đề).
     */
    public void row(float[] widths, String[] cells, boolean[] rightAlign, boolean isBold, boolean shaded, float size) {
        float pad = 3f;
        float lineH = size * 1.3f;
        List<List<String>> wrapped = new ArrayList<>();
        int maxLines = 1;
        for (int i = 0; i < widths.length; i++) {
            String c = i < cells.length && cells[i] != null ? cells[i] : "";
            List<String> ls = wrap(c, widths[i] - 2 * pad, size, isBold);
            wrapped.add(ls);
            maxLines = Math.max(maxLines, ls.size());
        }
        float h = maxLines * lineH + 2 * pad;
        ensureSpace(h);
        float x = MARGIN;
        for (int i = 0; i < widths.length; i++) {
            if (shaded) {
                cur.append("0.9 g ").append(f(x)).append(' ').append(f(PAGE_H - y - h)).append(' ')
                        .append(f(widths[i])).append(' ').append(f(h)).append(" re f 0 g\n");
            }
            cur.append("0.5 w ").append(f(x)).append(' ').append(f(PAGE_H - y - h)).append(' ')
                    .append(f(widths[i])).append(' ').append(f(h)).append(" re S\n");
            float ty = y + pad + size;
            for (String line : wrapped.get(i)) {
                float lw = width(line, size, isBold);
                float tx = (rightAlign != null && i < rightAlign.length && rightAlign[i]) ? x + widths[i] - pad - lw : x + pad;
                drawText(tx, ty, size, isBold, line);
                ty += lineH;
            }
            x += widths[i];
        }
        y += h;
    }

    // ------------------------------------------------------------------ text utils

    public float width(String s, float size, boolean isBold) {
        return (isBold ? bold : regular).width(s) * size / 1000f;
    }

    public List<String> wrap(String text, float maxW, float size, boolean isBold) {
        List<String> out = new ArrayList<>();
        String src = text == null ? "" : text.replace("\r", "");
        for (String para : src.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ")) {
                String trial = line.length() == 0 ? word : line + " " + word;
                if (width(trial, size, isBold) <= maxW) {
                    line = new StringBuilder(trial);
                    continue;
                }
                if (line.length() > 0) {
                    out.add(line.toString());
                    line = new StringBuilder();
                }
                // từ quá dài: cắt theo ký tự
                StringBuilder piece = new StringBuilder();
                for (int cp : word.codePoints().toArray()) {
                    String t = piece.toString() + new String(Character.toChars(cp));
                    if (width(t, size, isBold) > maxW && piece.length() > 0) {
                        out.add(piece.toString());
                        piece = new StringBuilder();
                    }
                    piece.appendCodePoint(cp);
                }
                line = piece;
            }
            out.add(line.toString());
        }
        return out;
    }

    private void drawText(float x, float baselineFromTop, float size, boolean isBold, String s) {
        if (s.isEmpty()) return;
        TtfFont font = isBold ? bold : regular;
        cur.append("BT /").append(font.alias).append(' ').append(f(size)).append(" Tf ")
                .append(f(x)).append(' ').append(f(PAGE_H - baselineFromTop)).append(" Td <")
                .append(font.encode(s)).append("> Tj ET\n");
    }

    private static String f(float v) {
        return String.format(Locale.ROOT, "%.2f", v);
    }

    // ------------------------------------------------------------------ serialization

    public byte[] toBytes() {
        try {
            return build();
        } catch (IOException e) {
            throw new IllegalStateException("Không tạo được tệp PDF", e);
        }
    }

    private byte[] build() throws IOException {
        List<TtfFont> used = new ArrayList<>();
        if (regular.used()) used.add(regular);
        if (bold.used()) used.add(bold);
        if (used.isEmpty()) used.add(regular);

        // đánh số đối tượng: 1 Catalog, 2 Pages, mỗi font 5 đối tượng, sau đó (page, content) theo từng trang
        int next = 3;
        Map<TtfFont, Integer> fontBase = new LinkedHashMap<>();
        for (TtfFont t : used) {
            fontBase.put(t, next);
            next += 5;
        }
        int firstPageId = next;
        int total = firstPageId + pages.size() * 2 - 1;

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int[] offsets = new int[total + 1];
        write(out, "%PDF-1.5\n%\u00e2\u00e3\u00cf\u00d3\n");

        offsets[1] = out.size();
        write(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        StringBuilder kids = new StringBuilder();
        for (int i = 0; i < pages.size(); i++) kids.append(firstPageId + i * 2).append(" 0 R ");
        offsets[2] = out.size();
        write(out, "2 0 obj\n<< /Type /Pages /Count " + pages.size() + " /Kids [" + kids + "] >>\nendobj\n");

        for (TtfFont t : used) {
            int b = fontBase.get(t);
            offsets[b] = out.size();
            write(out, b + " 0 obj\n<< /Type /Font /Subtype /Type0 /BaseFont /" + t.psName
                    + " /Encoding /Identity-H /DescendantFonts [" + (b + 1) + " 0 R] /ToUnicode " + (b + 4) + " 0 R >>\nendobj\n");
            offsets[b + 1] = out.size();
            write(out, (b + 1) + " 0 obj\n<< /Type /Font /Subtype /CIDFontType2 /BaseFont /" + t.psName
                    + " /CIDSystemInfo << /Registry (Adobe) /Ordering (Identity) /Supplement 0 >> /FontDescriptor "
                    + (b + 2) + " 0 R /CIDToGIDMap /Identity /DW 600 /W [" + t.widthsArray() + "] >>\nendobj\n");
            offsets[b + 2] = out.size();
            write(out, (b + 2) + " 0 obj\n<< /Type /FontDescriptor /FontName /" + t.psName
                    + " /Flags 32 /FontBBox [" + t.bbox() + "] /ItalicAngle 0 /Ascent " + t.ascent() + " /Descent "
                    + t.descent() + " /CapHeight " + t.ascent() + " /StemV 80 /FontFile2 " + (b + 3) + " 0 R >>\nendobj\n");
            byte[] fontFile = deflate(t.data);
            offsets[b + 3] = out.size();
            write(out, (b + 3) + " 0 obj\n<< /Length " + fontFile.length + " /Length1 " + t.data.length
                    + " /Filter /FlateDecode >>\nstream\n");
            out.write(fontFile);
            write(out, "\nendstream\nendobj\n");
            byte[] tu = t.toUnicodeCMap().getBytes(StandardCharsets.US_ASCII);
            offsets[b + 4] = out.size();
            write(out, (b + 4) + " 0 obj\n<< /Length " + tu.length + " >>\nstream\n");
            out.write(tu);
            write(out, "\nendstream\nendobj\n");
        }

        StringBuilder fontRes = new StringBuilder();
        for (TtfFont t : used) fontRes.append("/").append(t.alias).append(' ').append(fontBase.get(t)).append(" 0 R ");

        for (int i = 0; i < pages.size(); i++) {
            int pid = firstPageId + i * 2;
            int cid = pid + 1;
            byte[] content = deflate(pages.get(i).toString().getBytes(StandardCharsets.ISO_8859_1));
            offsets[pid] = out.size();
            write(out, pid + " 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + f(PAGE_W) + " " + f(PAGE_H)
                    + "] /Resources << /Font << " + fontRes + ">> >> /Contents " + cid + " 0 R >>\nendobj\n");
            offsets[cid] = out.size();
            write(out, cid + " 0 obj\n<< /Length " + content.length + " /Filter /FlateDecode >>\nstream\n");
            out.write(content);
            write(out, "\nendstream\nendobj\n");
        }

        int xref = out.size();
        StringBuilder x = new StringBuilder("xref\n0 " + (total + 1) + "\n0000000000 65535 f \n");
        for (int i = 1; i <= total; i++) x.append(String.format(Locale.ROOT, "%010d 00000 n \n", offsets[i]));
        x.append("trailer\n<< /Size ").append(total + 1).append(" /Root 1 0 R >>\nstartxref\n").append(xref).append("\n%%EOF\n");
        write(out, x.toString());
        return out.toByteArray();
    }

    private static void write(ByteArrayOutputStream o, String s) throws IOException {
        o.write(s.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static byte[] deflate(byte[] in) throws IOException {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (DeflaterOutputStream d = new DeflaterOutputStream(bo)) {
            d.write(in);
        }
        return bo.toByteArray();
    }

    // ------------------------------------------------------------------ TrueType parsing

    private static final class TtfFont {
        private static int counter = 0;
        final byte[] data;
        final String alias;
        final String psName;
        private final ByteBuffer buf;
        private int unitsPerEm = 1000;
        private int numGlyphs;
        private int numHMetrics;
        private int hmtxOff;
        private int cmapOff = -1;
        private int cmapFormat;
        private short xMin, yMin, xMax, yMax;
        private short ascender, descender;
        private final Map<Integer, Integer> usedGlyphToCp = new TreeMap<>();

        private TtfFont(byte[] data, String psName) {
            this.data = data;
            this.buf = ByteBuffer.wrap(data);
            this.alias = "F" + (++counter);
            this.psName = psName;
            parse();
        }

        static TtfFont load(String resource) {
            try (InputStream in = SimplePdfWriter.class.getResourceAsStream(resource)) {
                if (in == null) throw new IllegalStateException("Không tìm thấy font: " + resource);
                String name = resource.substring(resource.lastIndexOf('/') + 1).replace(".ttf", "").replaceAll("[^A-Za-z0-9-]", "");
                return new TtfFont(in.readAllBytes(), name);
            } catch (IOException e) {
                throw new IllegalStateException("Không đọc được font: " + resource, e);
            }
        }

        private void parse() {
            int numTables = u16(4);
            Map<String, Integer> tables = new HashMap<>();
            for (int i = 0; i < numTables; i++) {
                int rec = 12 + i * 16;
                String tag = new String(data, rec, 4, StandardCharsets.US_ASCII);
                tables.put(tag, (int) (buf.getInt(rec + 8) & 0xFFFFFFFFL));
            }
            int head = tables.get("head");
            unitsPerEm = u16(head + 18);
            xMin = buf.getShort(head + 36);
            yMin = buf.getShort(head + 38);
            xMax = buf.getShort(head + 40);
            yMax = buf.getShort(head + 42);
            int hhea = tables.get("hhea");
            ascender = buf.getShort(hhea + 4);
            descender = buf.getShort(hhea + 6);
            numHMetrics = u16(hhea + 34);
            numGlyphs = u16(tables.get("maxp") + 4);
            hmtxOff = tables.get("hmtx");
            int cmap = tables.get("cmap");
            int n = u16(cmap + 2);
            int best = -1, bestScore = -1;
            for (int i = 0; i < n; i++) {
                int rec = cmap + 4 + i * 8;
                int plat = u16(rec), enc = u16(rec + 2);
                int off = cmap + buf.getInt(rec + 4);
                int fmt = u16(off);
                int score = (plat == 3 && enc == 10 && fmt == 12) ? 3 : (plat == 3 && enc == 1 && fmt == 4) ? 2
                        : (plat == 0 && (fmt == 4 || fmt == 12)) ? 1 : -1;
                if (score > bestScore) {
                    bestScore = score;
                    best = off;
                }
            }
            if (best < 0) throw new IllegalStateException("Font không có bảng cmap Unicode");
            cmapOff = best;
            cmapFormat = u16(best);
        }

        private int u16(int off) {
            return buf.getShort(off) & 0xFFFF;
        }

        int glyph(int cp) {
            if (cmapFormat == 12) {
                int nGroups = buf.getInt(cmapOff + 12);
                int lo = 0, hi = nGroups - 1;
                while (lo <= hi) {
                    int mid = (lo + hi) >>> 1;
                    int g = cmapOff + 16 + mid * 12;
                    long start = buf.getInt(g) & 0xFFFFFFFFL, end = buf.getInt(g + 4) & 0xFFFFFFFFL;
                    if (cp < start) hi = mid - 1;
                    else if (cp > end) lo = mid + 1;
                    else return (int) (buf.getInt(g + 8) + (cp - start));
                }
                return 0;
            }
            int segX2 = u16(cmapOff + 6);
            int endBase = cmapOff + 14, startBase = endBase + segX2 + 2, deltaBase = startBase + segX2, rangeBase = deltaBase + segX2;
            for (int i = 0; i < segX2 / 2; i++) {
                int end = u16(endBase + i * 2);
                if (cp > end) continue;
                int start = u16(startBase + i * 2);
                if (cp < start) return 0;
                int delta = buf.getShort(deltaBase + i * 2);
                int ro = u16(rangeBase + i * 2);
                if (ro == 0) return (cp + delta) & 0xFFFF;
                int gAddr = rangeBase + i * 2 + ro + (cp - start) * 2;
                int g = u16(gAddr);
                return g == 0 ? 0 : (g + delta) & 0xFFFF;
            }
            return 0;
        }

        int advance(int gid) {
            int idx = Math.min(gid, numHMetrics - 1);
            return Math.round(u16(hmtxOff + idx * 4) * 1000f / unitsPerEm);
        }

        float width(String s) {
            float w = 0;
            for (int cp : s.codePoints().toArray()) w += advance(glyph(cp));
            return w;
        }

        String encode(String s) {
            StringBuilder sb = new StringBuilder();
            for (int cp : s.codePoints().toArray()) {
                int g = glyph(cp);
                usedGlyphToCp.putIfAbsent(g, cp);
                sb.append(String.format("%04X", g));
            }
            return sb.toString();
        }

        boolean used() {
            return !usedGlyphToCp.isEmpty();
        }

        String widthsArray() {
            StringBuilder sb = new StringBuilder();
            for (int g : usedGlyphToCp.keySet()) sb.append(g).append(" [").append(advance(g)).append("] ");
            return sb.toString();
        }

        String bbox() {
            return scale(xMin) + " " + scale(yMin) + " " + scale(xMax) + " " + scale(yMax);
        }

        int ascent() { return scale(ascender); }

        int descent() { return scale(descender); }

        private int scale(int v) {
            return Math.round(v * 1000f / unitsPerEm);
        }

        String toUnicodeCMap() {
            StringBuilder sb = new StringBuilder("/CIDInit /ProcSet findresource begin 12 dict begin begincmap\n"
                    + "/CIDSystemInfo << /Registry (Adobe) /Ordering (UCS) /Supplement 0 >> def\n"
                    + "/CMapName /Adobe-Identity-UCS def /CMapType 2 def\n1 begincodespacerange <0000> <FFFF> endcodespacerange\n");
            List<Map.Entry<Integer, Integer>> es = new ArrayList<>(usedGlyphToCp.entrySet());
            for (int i = 0; i < es.size(); i += 100) {
                List<Map.Entry<Integer, Integer>> chunk = es.subList(i, Math.min(es.size(), i + 100));
                sb.append(chunk.size()).append(" beginbfchar\n");
                for (Map.Entry<Integer, Integer> e : chunk) {
                    StringBuilder u = new StringBuilder();
                    for (char c : Character.toChars(e.getValue())) u.append(String.format("%04X", (int) c));
                    sb.append(String.format("<%04X> <%s>\n", e.getKey(), u));
                }
                sb.append("endbfchar\n");
            }
            sb.append("endcmap CMapName currentdict /CMap defineresource pop end end\n");
            return sb.toString();
        }
    }
}
