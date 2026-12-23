package com.nilesafe.smartscanner;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.LongBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

/**
 * On-device Arabic diacritization with the CATT encoder-only model
 * (Abjad AI, Apache-2.0, https://github.com/abjadai/catt), merged and int8-quantized.
 * Only Arabic letters are sent to the model; punctuation, digits, Latin text,
 * spaces and newlines are copied unchanged, so paragraphs and word counts stay the same.
 */
public class Tashkeel implements AutoCloseable {

    private static final String MODEL = "catt_eo.int8.onnx";
    private static final int MAX_LETTERS = 150;   // letters per model call
    private static final long SPACE = 3;

    // Buckwalter letter ids used by the model (index in its letters table)
    private static final Map<Character, Long> ID = new HashMap<>();
    static {
        String bw = " $&'*<>ADEHSTYZbdfghjklmnpqrstvwxyz|}";
        String ar = " \u0634\u0624\u0621\u0630\u0625\u0623\u0627\u0636\u0639\u062D\u0635\u0637\u0649\u0638"
                + "\u0628\u062F\u0641\u063A\u0647\u062C\u0643\u0644\u0645\u0646\u0629\u0642\u0631\u0633\u062A"
                + "\u062B\u0648\u062E\u064A\u0632\u0622\u0626";
        for (int i = 1; i < bw.length(); i++) ID.put(ar.charAt(i), (long) (i + 3));
    }
    // model tag index -> diacritics to add after the letter
    private static final String[] TAG = {
            "", "", "", "",
            "\u0651\u064F", "\u0651\u064C", "\u0651\u064E", "\u0651\u064B", "\u0651\u0650", "\u0651\u064D",
            "\u064B", "\u064D", "\u064C", "\u064E", "\u0650", "\u0652", "\u064F", "\u0651"
    };

    private final OrtEnvironment env;
    private final OrtSession session;

    public Tashkeel(Context ctx) throws Exception {
        env = OrtEnvironment.getEnvironment();
        byte[] model;
        try (InputStream in = ctx.getAssets().open(MODEL)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream(22 << 20);
            byte[] buf = new byte[1 << 16]; int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            model = bo.toByteArray();
        }
        OrtSession.SessionOptions so = new OrtSession.SessionOptions();
        so.setIntraOpNumThreads(Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() - 1)));
        session = env.createSession(model, so);
    }

    @Override
    public void close() {
        try { session.close(); } catch (Exception ignored) { }
    }

    private static boolean isDiacritic(char c) {
        return (c >= '\u064B' && c <= '\u065F') || c == '\u0670' || (c >= '\u0610' && c <= '\u061A')
                || (c >= '\u06D6' && c <= '\u06ED');
    }

    /** letters inside a word that must not split it */
    private static boolean transparent(char c) { return isDiacritic(c) || c == '\u0640'; }

    private static String normalize(String s) {
        StringBuilder b = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\uFE70' && c <= '\uFEFF') {
                b.append(java.text.Normalizer.normalize(String.valueOf(c), java.text.Normalizer.Form.NFKC));
            } else if (c == '\u0671') b.append('\u0627');
            else if (c == '\u06CC') b.append('\u064A');
            else if (c == '\u06A9') b.append('\u0643');
            else if (!isDiacritic(c)) b.append(c);
        }
        return b.toString();
    }

    /** true when the text is mostly Arabic and not already vocalized */
    public static boolean needs(String text) {
        int letters = 0, dia = 0, latin = 0, n = Math.min(text.length(), 20000);
        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            if (ID.containsKey(c)) letters++;
            else if (isDiacritic(c)) dia++;
            else if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) latin++;
        }
        return letters > 200 && letters >= latin && dia < letters * 0.25;
    }

    /** vocalize one paragraph (no blank lines inside) */
    public String paragraph(String p) throws Exception {
        String s = normalize(p);
        StringBuilder out = new StringBuilder(s.length() * 2);
        int start = 0;
        while (start < s.length()) {
            int end = cut(s, start);
            out.append(chunk(s.substring(start, end)));
            start = end;
        }
        return out.toString();
    }

    /** end index of a piece with at most MAX_LETTERS letters, cut after punctuation or a space */
    private static int cut(String s, int start) {
        int letters = 0, lastPunct = -1, lastSpace = -1;
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (ID.containsKey(c)) {
                if (++letters > MAX_LETTERS) {
                    if (lastPunct > start) return lastPunct;
                    if (lastSpace > start) return lastSpace;
                    return i;
                }
            } else if (".!?\u061F\u060C\u061B:\n".indexOf(c) >= 0) lastPunct = i + 1;
            else if (c == ' ') lastSpace = i + 1;
        }
        return s.length();
    }

    private String chunk(String s) throws Exception {
        List<Long> ids = new ArrayList<>();
        List<Integer> pos = new ArrayList<>();
        boolean gap = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            Long id = ID.get(c);
            if (id != null) {
                if (gap && !ids.isEmpty()) { ids.add(SPACE); pos.add(-1); }
                ids.add(id); pos.add(i); gap = false;
            } else if (!transparent(c)) gap = true;
        }
        if (ids.isEmpty()) return s;
        int L = ids.size();
        long[] arr = new long[L];
        for (int i = 0; i < L; i++) arr[i] = ids.get(i);
        boolean[][][][] mask = new boolean[1][1][L][L];
        for (boolean[] row : mask[0][0]) java.util.Arrays.fill(row, true);
        String[] add = new String[s.length()];
        try (OnnxTensor src = OnnxTensor.createTensor(env, LongBuffer.wrap(arr), new long[]{1, L});
             OnnxTensor m = OnnxTensor.createTensor(env, mask)) {
            Map<String, OnnxTensor> in = new HashMap<>();
            in.put("src", src); in.put("src_mask", m);
            try (OrtSession.Result r = session.run(in)) {
                float[][] logits = ((float[][][]) r.get(0).getValue())[0];
                for (int j = 0; j < L; j++) {
                    int p = pos.get(j);
                    if (p < 0) continue;
                    float[] row = logits[j]; int best = 0;
                    for (int k = 1; k < row.length; k++) if (row[k] > row[best]) best = k;
                    add[p] = best < TAG.length ? TAG[best] : "";
                }
            }
        }
        StringBuilder b = new StringBuilder(s.length() * 2);
        for (int i = 0; i < s.length(); i++) {
            b.append(s.charAt(i));
            if (add[i] != null) b.append(add[i]);
        }
        return b.toString();
    }

    public interface Progress { void at(int percent); }

    /** vocalize a whole book; paragraphs are separated by blank lines and kept as-is */
    public String book(String text, Progress pr) throws Exception {
        String[] paras = text.split("\n\n", -1);
        StringBuilder out = new StringBuilder(text.length() * 2);
        int last = -1;
        for (int i = 0; i < paras.length; i++) {
            if (i > 0) out.append("\n\n");
            out.append(paragraph(paras[i]));
            int pct = (int) ((i + 1) * 100L / paras.length);
            if (pr != null && pct != last) { pr.at(pct); last = pct; }
            if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
        }
        return out.toString();
    }
}
