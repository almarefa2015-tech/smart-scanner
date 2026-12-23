package com.nilesafe.smartscanner;

import android.content.Context;
import android.graphics.Bitmap;

import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import com.googlecode.tesseract.android.TessBaseAPI;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Text from page images, fully on the device.
 *  - Arabic (and Arabic mixed with English): Tesseract with the "ara+eng" fast models (Apache-2.0)
 *  - Latin-script languages: Google ML Kit text recognition (bundled model)
 * Call from a background thread.
 */
public class Ocr {

    private final Context ctx;
    private TextRecognizer latin;

    public Ocr(Context c) { ctx = c; }

    /** copies the tessdata files from the assets once, returns the folder that holds "tessdata" */
    private File tessDir() throws Exception {
        File base = new File(ctx.getFilesDir(), "tess");
        File td = new File(base, "tessdata");
        if (!td.exists()) td.mkdirs();
        for (String n : new String[]{"ara.traineddata", "eng.traineddata"}) {
            File f = new File(td, n);
            if (f.exists() && f.length() > 0) continue;
            File tmp = new File(td, n + ".tmp");
            try (InputStream in = ctx.getAssets().open("tessdata/" + n); FileOutputStream o = new FileOutputStream(tmp)) {
                byte[] buf = new byte[1 << 16];
                int k;
                while ((k = in.read(buf)) > 0) o.write(buf, 0, k);
            }
            if (!tmp.renameTo(f)) throw new Exception("tessdata");
        }
        return base;
    }

    public String arabic(Bitmap b) throws Exception {
        TessBaseAPI t = new TessBaseAPI();
        try {
            if (!t.init(tessDir().getAbsolutePath(), "ara+eng")) throw new Exception("tess init");
            t.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO);
            t.setImage(b);
            String s = t.getUTF8Text();
            return s == null ? "" : s;
        } finally {
            t.recycle();
        }
    }

    public String latin(Bitmap b) throws Exception {
        if (latin == null) latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        Text r = Tasks.await(latin.process(InputImage.fromBitmap(b, 0)));
        StringBuilder sb = new StringBuilder();
        for (Text.TextBlock blk : r.getTextBlocks()) {
            if (sb.length() > 0) sb.append("\n\n");
            // join the lines of a block into one paragraph
            StringBuilder p = new StringBuilder();
            for (Text.Line ln : blk.getLines()) {
                if (p.length() > 0) p.append(' ');
                p.append(ln.getText());
            }
            sb.append(p);
        }
        return sb.toString();
    }

    /** Tesseract keeps line breaks of the page; join lines into paragraphs where a blank line separates them */
    public static String tidy(String s) {
        String[] lines = s.replace("\r", "").split("\n");
        StringBuilder out = new StringBuilder(), para = new StringBuilder();
        for (String raw : lines) {
            String ln = raw.trim();
            if (ln.isEmpty()) {
                if (para.length() > 0) { out.append(para).append("\n\n"); para.setLength(0); }
                continue;
            }
            if (para.length() > 0) para.append(' ');
            para.append(ln);
        }
        if (para.length() > 0) out.append(para);
        return out.toString().trim();
    }

    public void close() {
        try { if (latin != null) latin.close(); } catch (Exception ignored) { }
    }
}
