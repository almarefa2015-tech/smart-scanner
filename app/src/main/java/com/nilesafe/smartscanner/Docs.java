package com.nilesafe.smartscanner;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Documents live in filesDir/docs/<id>/:
 *   meta.json  {id, title, created, pages:[file names], lang}
 *   p_xxx.jpg  page images (in the order of meta.pages)
 *   text.txt   recognised / edited text
 *   tash.txt   text with tashkeel, trans.txt translation, sum.txt summary
 */
public class Docs {

    private final Context ctx;

    public Docs(Context c) { ctx = c; }

    public File root() {
        File d = new File(ctx.getFilesDir(), "docs");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    public File dir(String id) { return new File(root(), safe(id)); }

    public static String safe(String id) { return id == null ? "x" : id.replaceAll("[^A-Za-z0-9_-]", ""); }

    // ------------------------------------------------------------ files

    public static byte[] readAll(InputStream in) throws Exception {
        try (InputStream i = in) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = i.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        }
    }

    public static String readText(File f) {
        try { return f.exists() ? new String(readAll(new FileInputStream(f)), StandardCharsets.UTF_8) : ""; }
        catch (Exception e) { return ""; }
    }

    public static void writeText(File f, String s) throws Exception {
        File tmp = new File(f.getPath() + ".tmp");
        try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(s.getBytes(StandardCharsets.UTF_8)); }
        if (!tmp.renameTo(f)) throw new Exception("rename");
    }

    public JSONObject meta(String id) {
        try { return new JSONObject(readText(new File(dir(id), "meta.json"))); }
        catch (Exception e) { return null; }
    }

    public void saveMeta(JSONObject m) throws Exception {
        writeText(new File(dir(m.getString("id")), "meta.json"), m.toString());
    }

    public JSONObject create(String title) throws Exception {
        String id = "d" + System.currentTimeMillis();
        File d = dir(id);
        d.mkdirs();
        JSONObject m = new JSONObject();
        m.put("id", id);
        m.put("title", title);
        m.put("created", System.currentTimeMillis());
        m.put("pages", new JSONArray());
        m.put("lang", "");
        saveMeta(m);
        return m;
    }

    /** list of documents, newest first, with the info the home screen needs */
    public String list() {
        JSONArray out = new JSONArray();
        File[] ds = root().listFiles();
        if (ds == null) return "[]";
        Arrays.sort(ds, (a, b) -> b.getName().compareTo(a.getName()));
        for (File d : ds) {
            JSONObject m = meta(d.getName());
            if (m == null) continue;
            try {
                m.put("hasText", new File(d, "text.txt").exists());
                out.put(m);
            } catch (Exception ignored) { }
        }
        return out.toString();
    }

    public String get(String id) {
        JSONObject m = meta(id);
        if (m == null) return "null";
        try {
            File d = dir(id);
            m.put("text", readText(new File(d, "text.txt")));
            m.put("tash", readText(new File(d, "tash.txt")));
            m.put("trans", readText(new File(d, "trans.txt")));
            m.put("sum", readText(new File(d, "sum.txt")));
            return m.toString();
        } catch (Exception e) { return "null"; }
    }

    public boolean delete(String id) {
        File d = dir(id);
        File[] fs = d.listFiles();
        if (fs != null) for (File f : fs) f.delete();
        return d.delete();
    }

    // ------------------------------------------------------------ pages

    /** saves an image as the next page (scaled down to at most 2400 px, JPEG 88) */
    public void addPage(JSONObject m, Bitmap bmp) throws Exception {
        Bitmap b = scaleDown(bmp, 2400);
        String name = "p_" + System.nanoTime() + ".jpg";
        try (FileOutputStream o = new FileOutputStream(new File(dir(m.getString("id")), name))) {
            b.compress(Bitmap.CompressFormat.JPEG, 88, o);
        }
        if (b != bmp) b.recycle();
        m.getJSONArray("pages").put(name);
    }

    public void addPageFromUri(JSONObject m, Uri u) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = ctx.getContentResolver().openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); }
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= 2400) s *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = s;
        Bitmap b;
        try (InputStream in = ctx.getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in, null, o2); }
        if (b == null) throw new Exception("image");
        addPage(m, b);
        b.recycle();
    }

    /** renders every page of a PDF to an image page (at most 60 pages) */
    public int addPdfPages(JSONObject m, Uri u) throws Exception {
        int n = 0;
        try (ParcelFileDescriptor pfd = ctx.getContentResolver().openFileDescriptor(u, "r");
             PdfRenderer r = new PdfRenderer(pfd)) {
            int count = Math.min(r.getPageCount(), 60);
            for (int i = 0; i < count; i++) {
                try (PdfRenderer.Page p = r.openPage(i)) {
                    float scale = 1600f / Math.max(p.getWidth(), p.getHeight());
                    int w = Math.max(1, (int) (p.getWidth() * scale)), h = Math.max(1, (int) (p.getHeight() * scale));
                    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    b.eraseColor(Color.WHITE);
                    p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    addPage(m, b);
                    b.recycle();
                    n++;
                }
            }
        }
        return n;
    }

    public static Bitmap scaleDown(Bitmap b, int max) {
        int m = Math.max(b.getWidth(), b.getHeight());
        if (m <= max) return b;
        float s = (float) max / m;
        return Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * s), Math.round(b.getHeight() * s), true);
    }

    public Bitmap pageBitmap(String id, String name, int max) {
        File f = new File(dir(id), name);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        int s = 1;
        while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= max) s *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = s;
        return BitmapFactory.decodeFile(f.getPath(), o2);
    }

    public void rotatePage(String id, int index) throws Exception {
        JSONObject m = meta(id);
        JSONArray ps = m.getJSONArray("pages");
        String old = ps.getString(index);
        Bitmap b = pageBitmap(id, old, 2400);
        Matrix mx = new Matrix();
        mx.postRotate(90);
        Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), mx, true);
        // new file name so the WebView does not show the cached old image
        String name = "p_" + System.nanoTime() + ".jpg";
        try (FileOutputStream o = new FileOutputStream(new File(dir(id), name))) { r.compress(Bitmap.CompressFormat.JPEG, 88, o); }
        b.recycle(); r.recycle();
        new File(dir(id), old).delete();
        ps.put(index, name);
        saveMeta(m);
    }

    public void movePage(String id, int from, int to) throws Exception {
        JSONObject m = meta(id);
        JSONArray ps = m.getJSONArray("pages");
        if (from < 0 || to < 0 || from >= ps.length() || to >= ps.length()) return;
        String[] a = new String[ps.length()];
        for (int i = 0; i < a.length; i++) a[i] = ps.getString(i);
        String x = a[from];
        if (from < to) System.arraycopy(a, from + 1, a, from, to - from);
        else System.arraycopy(a, to, a, to + 1, from - to);
        a[to] = x;
        JSONArray n = new JSONArray();
        for (String s : a) n.put(s);
        m.put("pages", n);
        saveMeta(m);
    }

    public void deletePage(String id, int index) throws Exception {
        JSONObject m = meta(id);
        JSONArray ps = m.getJSONArray("pages");
        new File(dir(id), ps.getString(index)).delete();
        ps.remove(index);
        saveMeta(m);
    }

    // ------------------------------------------------------------ export

    public File exportDir() {
        File d = new File(ctx.getCacheDir(), "exports");
        if (!d.exists()) d.mkdirs();
        File[] old = d.listFiles();
        if (old != null) for (File f : old) if (System.currentTimeMillis() - f.lastModified() > 3600_000L) f.delete();
        return d;
    }

    public static String fileName(String title) {
        String t = title == null ? "" : title.replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        if (t.isEmpty()) t = "document";
        if (t.length() > 40) t = t.substring(0, 40).trim();
        return t;
    }

    /** pages -> one PDF; each page keeps its own proportions, width 595 pt (A4 width) */
    public File exportPdf(String id) throws Exception {
        JSONObject m = meta(id);
        JSONArray ps = m.getJSONArray("pages");
        File out = new File(exportDir(), fileName(m.optString("title")) + ".pdf");
        PdfDocument doc = new PdfDocument();
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        for (int i = 0; i < ps.length(); i++) {
            Bitmap b = pageBitmap(id, ps.getString(i), 2000);
            if (b == null) continue;
            int w = 595, h = Math.max(1, Math.round(595f * b.getHeight() / b.getWidth()));
            PdfDocument.Page p = doc.startPage(new PdfDocument.PageInfo.Builder(w, h, i + 1).create());
            Canvas c = p.getCanvas();
            c.drawBitmap(b, null, new android.graphics.Rect(0, 0, w, h), paint);
            doc.finishPage(p);
            b.recycle();
        }
        try (FileOutputStream o = new FileOutputStream(out)) { doc.writeTo(o); }
        doc.close();
        return out;
    }

    /** pages -> JPG files packed in a zip (one page: a single JPG) */
    public File exportImages(String id) throws Exception {
        JSONObject m = meta(id);
        JSONArray ps = m.getJSONArray("pages");
        String base = fileName(m.optString("title"));
        if (ps.length() == 1) {
            File out = new File(exportDir(), base + ".jpg");
            copy(new File(dir(id), ps.getString(0)), out);
            return out;
        }
        File out = new File(exportDir(), base + " images.zip");
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(out))) {
            for (int i = 0; i < ps.length(); i++) {
                z.putNextEntry(new ZipEntry(String.format(java.util.Locale.US, "%s %02d.jpg", base, i + 1)));
                z.write(readAll(new FileInputStream(new File(dir(id), ps.getString(i)))));
                z.closeEntry();
            }
        }
        return out;
    }

    public File exportTxt(String title, String text) throws Exception {
        File out = new File(exportDir(), fileName(title) + ".txt");
        writeText(out, text);
        return out;
    }

    private static String xml(String s) {
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': b.append("&amp;"); break;
                case '<': b.append("&lt;"); break;
                case '>': b.append("&gt;"); break;
                case '"': b.append("&quot;"); break;
                default:
                    if (c >= 0x20 || c == '\t') b.append(c);
            }
        }
        return b.toString();
    }

    private static boolean isRtl(String s) {
        int ar = 0, lat = 0;
        for (int i = 0; i < Math.min(s.length(), 400); i++) {
            char c = s.charAt(i);
            if ((c >= '\u0590' && c <= '\u08FF')) ar++;
            else if (Character.isLetter(c)) lat++;
        }
        return ar > lat;
    }

    /** a minimal Word (.docx) file: one paragraph per line, right-to-left for Arabic text */
    public File exportDocx(String title, String text) throws Exception {
        File out = new File(exportDir(), fileName(title) + ".docx");
        StringBuilder body = new StringBuilder();
        for (String line : text.split("\n", -1)) {
            boolean rtl = isRtl(line);
            body.append("<w:p><w:pPr>").append(rtl ? "<w:bidi/><w:jc w:val=\"right\"/>" : "")
                .append("</w:pPr><w:r><w:rPr>").append(rtl ? "<w:rtl/>" : "")
                .append("<w:sz w:val=\"26\"/><w:szCs w:val=\"28\"/></w:rPr><w:t xml:space=\"preserve\">")
                .append(xml(line)).append("</w:t></w:r></w:p>");
        }
        String docXml = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>"
                + body + "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>"
                + "<w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\"/></w:sectPr></w:body></w:document>";
        String types = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"
                + "</Types>";
        String rels = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>"
                + "</Relationships>";
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(out))) {
            put(z, "[Content_Types].xml", types);
            put(z, "_rels/.rels", rels);
            put(z, "word/document.xml", docXml);
        }
        return out;
    }

    private static void put(ZipOutputStream z, String name, String s) throws Exception {
        z.putNextEntry(new ZipEntry(name));
        z.write(s.getBytes(StandardCharsets.UTF_8));
        z.closeEntry();
    }

    public static void copy(File a, File b) throws Exception {
        try (InputStream in = new FileInputStream(a); OutputStream o = new FileOutputStream(b)) {
            byte[] buf = new byte[1 << 16];
            int n;
            while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        }
    }
}
