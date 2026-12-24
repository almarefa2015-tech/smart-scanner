package com.nilesafe.smartscanner;

import android.app.Activity;
import android.content.Intent;
import android.content.IntentSender;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.window.OnBackInvokedDispatcher;

import androidx.core.content.FileProvider;
import androidx.webkit.WebViewAssetLoader;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.PendingPurchasesParams;
import com.android.billingclient.api.ProductDetails;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.QueryProductDetailsParams;
import com.android.billingclient.api.QueryPurchasesParams;
import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.RequestConfiguration;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.tasks.Tasks;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.nl.languageid.LanguageIdentification;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.nl.translate.Translation;
import com.google.mlkit.nl.translate.Translator;
import com.google.mlkit.nl.translate.TranslatorOptions;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanner;
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning;
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Smart Scanner: a native shell around the HTML interface in assets/.
 * JS -> native: window.Android.*   native -> JS: window.__xxx(...)
 */
public class MainActivity extends Activity {

    private static final String HOST = "appassets.androidplatform.net";
    private static final String START_URL = "https://" + HOST + "/assets/index.html";
    private static final int REQ_SCAN = 7101, REQ_IMPORT = 7102, REQ_SAVE = 7103;
    private static final String SUB_ID = "premium";   // subscription with base plans "monthly" and "yearly"
    public static final String SUPPORT_EMAIL = "eng.khaled.musician@gmail.com";

    private WebView web;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private Docs docs;
    private Ocr ocr;

    private TextToSpeech tts;
    private boolean ttsOk = false;

    private AdView banner;
    private InterstitialAd interstitial;
    private boolean adsStarted = false;

    private BillingClient billing;
    private ProductDetails subDetails;
    private boolean premium = false;

    private File pendingSave;   // file waiting for the "save to device" picker

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        docs = new Docs(this);
        ocr = new Ocr(this);
        setupWebView();
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B0E1F);
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1f));
        banner = new AdView(this);
        banner.setVisibility(android.view.View.GONE);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(banner, bp);
        setContentView(root);
        premium = prefs().getBoolean("prem", false);
        initBilling();
        if (!premium) startAds();
        initTts();
        registerBackHandler();
        web.loadUrl(START_URL);
    }

    private SharedPreferences prefs() { return getSharedPreferences("app", MODE_PRIVATE); }

    // ------------------------------------------------------------ Ads (no sexual or dating ads: content
    // rating capped here; also block those categories in the AdMob console)

    private void startAds() {
        final ConsentInformation ci = UserMessagingPlatform.getConsentInformation(this);
        ci.requestConsentInfoUpdate(this, new ConsentRequestParameters.Builder().build(),
                () -> UserMessagingPlatform.loadAndShowConsentFormIfRequired(this, err -> {
                    if (ci.canRequestAds()) initAds();
                }),
                err -> { if (ci.canRequestAds()) initAds(); });
        if (ci.canRequestAds()) initAds();
    }

    private void initAds() {
        if (adsStarted) return;
        adsStarted = true;
        MobileAds.setRequestConfiguration(new RequestConfiguration.Builder()
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_PG).build());
        MobileAds.initialize(this, st -> runOnUiThread(() -> { loadBanner(); loadInterstitial(); }));
    }

    private void loadBanner() {
        if (premium) return;
        DisplayMetrics dm = getResources().getDisplayMetrics();
        banner.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, (int) (dm.widthPixels / dm.density)));
        banner.setAdUnitId(BuildConfig.BANNER_ID);
        banner.setAdListener(new com.google.android.gms.ads.AdListener() {
            @Override public void onAdLoaded() { if (!premium) banner.setVisibility(android.view.View.VISIBLE); }
            @Override public void onAdFailedToLoad(LoadAdError e) { banner.setVisibility(android.view.View.GONE); }
        });
        banner.loadAd(new AdRequest.Builder().build());
    }

    private void loadInterstitial() {
        InterstitialAd.load(this, BuildConfig.INTERSTITIAL_ID, new AdRequest.Builder().build(),
                new InterstitialAdLoadCallback() {
                    @Override public void onAdLoaded(InterstitialAd ad) { interstitial = ad; }
                    @Override public void onAdFailedToLoad(LoadAdError e) { interstitial = null; }
                });
    }

    private long lastAdAt = 0;

    /** interstitial before scan/import and before translate/read aloud (free users, at most once a minute) */
    private void adThen(final String tag) {
        final String cb = "window.__adDone&&window.__adDone(" + q(tag) + ")";
        long now = System.currentTimeMillis();
        if (premium || interstitial == null || now - lastAdAt < 60_000) { js(cb); if (interstitial == null && !premium) loadInterstitial(); return; }
        final InterstitialAd ad = interstitial;
        interstitial = null;
        lastAdAt = now;
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override public void onAdDismissedFullScreenContent() { loadInterstitial(); js(cb); }
            @Override public void onAdFailedToShowFullScreenContent(AdError e) { loadInterstitial(); js(cb); }
        });
        ad.show(this);
    }

    @Override protected void onPause() { if (banner != null) banner.pause(); super.onPause(); }
    @Override protected void onResume() { super.onResume(); if (banner != null) banner.resume(); }

    // ------------------------------------------------------------ Billing

    private void setPremium(boolean p) {
        boolean changed = p != premium;
        premium = p;
        prefs().edit().putBoolean("prem", p).apply();
        runOnUiThread(() -> { if (banner != null && p) banner.setVisibility(android.view.View.GONE); });
        if (changed) js("window.__premium&&window.__premium(" + p + ")");
    }

    private void handlePurchases(List<Purchase> list, boolean full) {
        if (list == null) return;
        boolean has = false;
        for (Purchase pu : list) {
            if (pu.getPurchaseState() != Purchase.PurchaseState.PURCHASED || !pu.getProducts().contains(SUB_ID)) continue;
            has = true;
            if (!pu.isAcknowledged() && billing != null)
                billing.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(pu.getPurchaseToken()).build(), r -> { });
        }
        if (full) setPremium(has); else if (has) setPremium(true);
    }

    private void initBilling() {
        billing = BillingClient.newBuilder(this)
                .setListener((r, list) -> { if (r.getResponseCode() == BillingClient.BillingResponseCode.OK) handlePurchases(list, false); })
                .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
                .build();
        billing.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(BillingResult r) {
                if (r.getResponseCode() != BillingClient.BillingResponseCode.OK) return;
                billing.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
                        (br, list) -> { if (br.getResponseCode() == BillingClient.BillingResponseCode.OK) handlePurchases(list, true); });
                List<QueryProductDetailsParams.Product> ps = new ArrayList<>();
                ps.add(QueryProductDetailsParams.Product.newBuilder().setProductId(SUB_ID).setProductType(BillingClient.ProductType.SUBS).build());
                billing.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(ps).build(), (br, res) -> {
                    List<ProductDetails> d = res == null ? null : res.getProductDetailsList();
                    if (br.getResponseCode() == BillingClient.BillingResponseCode.OK && d != null && !d.isEmpty()) subDetails = d.get(0);
                });
            }
            @Override public void onBillingServiceDisconnected() { }
        });
    }

    private ProductDetails.SubscriptionOfferDetails offer(String plan) {
        if (subDetails == null || subDetails.getSubscriptionOfferDetails() == null) return null;
        for (ProductDetails.SubscriptionOfferDetails o : subDetails.getSubscriptionOfferDetails())
            if (plan.equals(o.getBasePlanId()) && o.getOfferId() == null) return o;
        return null;
    }

    private String price(String plan) {
        ProductDetails.SubscriptionOfferDetails o = offer(plan);
        if (o == null || o.getPricingPhases().getPricingPhaseList().isEmpty()) return "";
        List<ProductDetails.PricingPhase> ph = o.getPricingPhases().getPricingPhaseList();
        return ph.get(ph.size() - 1).getFormattedPrice();
    }

    // ------------------------------------------------------------ WebView

    private void setupWebView() {
        web = new WebView(this);
        web.setBackgroundColor(0xFF0B0E1F);
        web.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setSupportZoom(false);
        s.setTextZoom(100);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .setDomain(HOST)
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                .addPathHandler("/docs/", new WebViewAssetLoader.InternalStoragePathHandler(this, docs.root()))
                .build();
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if (HOST.equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "Android");
    }

    private void js(final String code) {
        runOnUiThread(() -> { if (web != null) web.evaluateJavascript(code, null); });
    }

    private static String q(String s) { return JSONObject.quote(s == null ? "" : s); }

    private void registerBackHandler() {
        if (Build.VERSION.SDK_INT >= 33)
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::onBackPressed);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() { js("window.__back&&window.__back()"); }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (banner != null) banner.destroy();
        try { if (tts != null) { tts.stop(); tts.shutdown(); } } catch (Exception ignored) { }
        ocr.close();
    }

    // ------------------------------------------------------------ TTS

    private void initTts() {
        tts = new TextToSpeech(this, status -> {
            ttsOk = status == TextToSpeech.SUCCESS;
            if (ttsOk) tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { }
                @Override public void onDone(String id) { js("window.__tts&&window.__tts('done'," + q(id) + ")"); }
                @Override public void onError(String id) { js("window.__tts&&window.__tts('error'," + q(id) + ")"); }
            });
        });
    }

    // ------------------------------------------------------------ results from scanner / pickers

    private String newTitle() {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(new Date());
    }

    @Override
    protected void onActivityResult(int req, int res, final Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_SCAN) {
            if (res != RESULT_OK || data == null) { js("window.__busy&&window.__busy(false)"); return; }
            final GmsDocumentScanningResult r = GmsDocumentScanningResult.fromActivityResultIntent(data);
            if (r == null || r.getPages() == null || r.getPages().isEmpty()) { js("window.__busy&&window.__busy(false)"); return; }
            js("window.__busy&&window.__busy(true)");
            work.execute(() -> {
                try {
                    JSONObject m = docs.create(newTitle());
                    for (GmsDocumentScanningResult.Page p : r.getPages()) docs.addPageFromUri(m, p.getImageUri());
                    docs.saveMeta(m);
                    js("window.__docAdded&&window.__docAdded(" + q(m.getString("id")) + ")");
                } catch (Throwable e) {
                    js("window.__err&&window.__err('scan')");
                }
            });
        } else if (req == REQ_IMPORT) {
            if (res != RESULT_OK || data == null || data.getData() == null) return;
            final Uri u = data.getData();
            js("window.__busy&&window.__busy(true)");
            work.execute(() -> importUri(u));
        } else if (req == REQ_SAVE) {
            final File f = pendingSave;
            pendingSave = null;
            if (res != RESULT_OK || data == null || data.getData() == null || f == null) return;
            final Uri u = data.getData();
            work.execute(() -> {
                try (OutputStream o = getContentResolver().openOutputStream(u)) {
                    o.write(Docs.readAll(new FileInputStream(f)));
                    js("window.__saved&&window.__saved(true)");
                } catch (Throwable e) {
                    js("window.__saved&&window.__saved(false)");
                }
            });
        }
    }

    private String displayName(Uri u) {
        try (android.database.Cursor c = getContentResolver().query(u, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) { }
        return "";
    }

    private void importUri(Uri u) {
        try {
            String name = displayName(u);
            String type = getContentResolver().getType(u);
            String low = name.toLowerCase(Locale.ROOT);
            String title = name.replaceAll("\\.[A-Za-z0-9]{1,5}$", "");
            if (title.isEmpty()) title = newTitle();
            JSONObject m = docs.create(title);
            String id = m.getString("id");
            if ((type != null && type.equals("application/pdf")) || low.endsWith(".pdf")) {
                docs.addPdfPages(m, u);
                docs.saveMeta(m);
                // PDFs that already have text: take it directly (much better than reading the images)
                try {
                    String t = pdfText(u);
                    if (t.replaceAll("\\s+", "").length() > 80) Docs.writeText(new File(docs.dir(id), "text.txt"), t);
                } catch (Throwable ignored) { }
            } else if ((type != null && type.startsWith("text/")) || low.endsWith(".txt")) {
                byte[] b = Docs.readAll(getContentResolver().openInputStream(u));
                String t = new String(b, StandardCharsets.UTF_8);
                if (t.contains("\uFFFD")) t = new String(b, Charset.forName("windows-1256"));
                Docs.writeText(new File(docs.dir(id), "text.txt"), t.replace("\uFEFF", "").trim());
                docs.saveMeta(m);
            } else {
                docs.addPageFromUri(m, u);
                docs.saveMeta(m);
            }
            js("window.__docAdded&&window.__docAdded(" + q(id) + ")");
        } catch (Throwable e) {
            js("window.__err&&window.__err('import')");
        }
    }

    private String pdfText(Uri u) throws Exception {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(getApplicationContext());
        byte[] data = Docs.readAll(getContentResolver().openInputStream(u));
        String t;
        try (com.tom_roush.pdfbox.pdmodel.PDDocument d = com.tom_roush.pdfbox.pdmodel.PDDocument.load(data)) {
            com.tom_roush.pdfbox.text.PDFTextStripper st = new com.tom_roush.pdfbox.text.PDFTextStripper();
            st.setSortByPosition(true);
            t = st.getText(d);
        }
        StringBuilder nb = new StringBuilder(t.length());
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if ((c >= '\uFE70' && c <= '\uFEFF') || (c >= '\uFB50' && c <= '\uFDCF'))
                nb.append(java.text.Normalizer.normalize(String.valueOf(c), java.text.Normalizer.Form.NFKC));
            else nb.append(c);
        }
        return Ocr.tidy(nb.toString().replace("\r", ""));
    }

    private void share(File f, String mime) {
        Uri u = FileProvider.getUriForFile(this, getPackageName() + ".files", f);
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType(mime);
        i.putExtra(Intent.EXTRA_STREAM, u);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(i, f.getName()));
    }

    private void saveAs(File f, String mime) {
        pendingSave = f;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mime);
        i.putExtra(Intent.EXTRA_TITLE, f.getName());
        startActivityForResult(i, REQ_SAVE);
    }

    // ------------------------------------------------------------ JS bridge

    public class Bridge {

        @JavascriptInterface public boolean isPremium() { return premium; }
        @JavascriptInterface public String pkg() { return getPackageName(); }
        @JavascriptInterface public String lang() { return Locale.getDefault().getLanguage(); }
        @JavascriptInterface public String supportEmail() { return SUPPORT_EMAIL; }

        @JavascriptInterface
        public void scan() {
            runOnUiThread(() -> {
                GmsDocumentScannerOptions o = new GmsDocumentScannerOptions.Builder()
                        .setGalleryImportAllowed(true)
                        .setPageLimit(50)
                        .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                        .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                        .build();
                GmsDocumentScanner sc = GmsDocumentScanning.getClient(o);
                sc.getStartScanIntent(MainActivity.this)
                        .addOnSuccessListener(is -> {
                            try { startIntentSenderForResult(is, REQ_SCAN, null, 0, 0, 0); }
                            catch (IntentSender.SendIntentException e) { js("window.__err&&window.__err('scan')"); }
                        })
                        .addOnFailureListener(e -> js("window.__err&&window.__err('scanner')"));
            });
        }

        @JavascriptInterface
        public void importFile() {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/pdf", "image/*", "text/plain"});
                try { startActivityForResult(i, REQ_IMPORT); } catch (Exception e) { js("window.__err&&window.__err('picker')"); }
            });
        }

        @JavascriptInterface public String listDocs() { return docs.list(); }
        @JavascriptInterface public String getDoc(String id) { return docs.get(id); }
        @JavascriptInterface public boolean deleteDoc(String id) { return docs.delete(id); }

        @JavascriptInterface
        public boolean renameDoc(String id, String title) {
            try { JSONObject m = docs.meta(id); m.put("title", title); docs.saveMeta(m); return true; }
            catch (Exception e) { return false; }
        }

        @JavascriptInterface
        public boolean saveText(String id, String kind, String text) {
            if (!kind.matches("text|tash|trans|sum")) return false;
            try { Docs.writeText(new File(docs.dir(id), kind + ".txt"), text); return true; }
            catch (Exception e) { return false; }
        }

        @JavascriptInterface
        public void pageOp(final String id, final String op, final int a, final int b) {
            work.execute(() -> {
                try {
                    if ("rotate".equals(op)) docs.rotatePage(id, a);
                    else if ("move".equals(op)) docs.movePage(id, a, b);
                    else if ("delete".equals(op)) docs.deletePage(id, a);
                    js("window.__pagesChanged&&window.__pagesChanged(" + q(id) + ")");
                } catch (Throwable e) { js("window.__err&&window.__err('page')"); }
            });
        }

        /** lang: "ar" = Arabic (Tesseract), anything else = Latin script (ML Kit) */
        @JavascriptInterface
        public void ocr(final String id, final String lang) {
            work.execute(() -> {
                try {
                    JSONObject m = docs.meta(id);
                    JSONArray ps = m.getJSONArray("pages");
                    StringBuilder all = new StringBuilder();
                    for (int i = 0; i < ps.length(); i++) {
                        js("window.__ocrProg&&window.__ocrProg(" + i + "," + ps.length() + ")");
                        Bitmap bmp = docs.pageBitmap(id, ps.getString(i), "ar".equals(lang) ? 2600 : 2000);
                        String t = "ar".equals(lang) ? Ocr.tidy(ocr.arabic(bmp)) : ocr.latin(bmp);
                        bmp.recycle();
                        if (t.trim().isEmpty()) continue;
                        if (all.length() > 0) all.append("\n\n");
                        all.append(t.trim());
                    }
                    Docs.writeText(new File(docs.dir(id), "text.txt"), all.toString());
                    m.put("lang", lang);
                    docs.saveMeta(m);
                    js("window.__ocrDone&&window.__ocrDone(" + q(id) + ",true)");
                } catch (Throwable e) {
                    js("window.__ocrDone&&window.__ocrDone(" + q(id) + ",false)");
                }
            });
        }

        @JavascriptInterface
        public void tashkeel(final String id, final String text) {
            work.execute(() -> {
                try (Tashkeel t = new Tashkeel(MainActivity.this)) {
                    String v = t.book(text, pct -> js("window.__tkProg&&window.__tkProg(" + pct + ")"));
                    Docs.writeText(new File(docs.dir(id), "tash.txt"), v);
                    js("window.__tkDone&&window.__tkDone(" + q(id) + ",true)");
                } catch (Throwable e) {
                    js("window.__tkDone&&window.__tkDone(" + q(id) + ",false)");
                }
            });
        }

        /** detects the language of the text, then calls __lang(code) ("und" if unknown) */
        @JavascriptInterface
        public void detectLang(final String text) {
            ui.post(() -> LanguageIdentification.getClient().identifyLanguage(text.length() > 2000 ? text.substring(0, 2000) : text)
                    .addOnSuccessListener(c -> js("window.__lang&&window.__lang(" + q(c) + ")"))
                    .addOnFailureListener(e -> js("window.__lang&&window.__lang('und')")));
        }

        /** translates paragraph by paragraph; downloads the language models the first time */
        @JavascriptInterface
        public void translate(final String id, final String text, final String src, final String dst) {
            work.execute(() -> {
                Translator tr = null;
                try {
                    String s = TranslateLanguage.fromLanguageTag(src), d = TranslateLanguage.fromLanguageTag(dst);
                    if (s == null || d == null) throw new Exception("lang");
                    tr = Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(s).setTargetLanguage(d).build());
                    js("window.__trProg&&window.__trProg(-1)");
                    Tasks.await(tr.downloadModelIfNeeded(new DownloadConditions.Builder().build()));
                    String[] paras = text.split("\n\n", -1);
                    StringBuilder out = new StringBuilder();
                    for (int i = 0; i < paras.length; i++) {
                        if (i > 0) out.append("\n\n");
                        if (!paras[i].trim().isEmpty()) out.append(Tasks.await(tr.translate(paras[i])));
                        js("window.__trProg&&window.__trProg(" + (i + 1) * 100 / paras.length + ")");
                    }
                    Docs.writeText(new File(docs.dir(id), "trans.txt"), out.toString());
                    js("window.__trDone&&window.__trDone(" + q(id) + ",true," + q(dst) + ")");
                } catch (Throwable e) {
                    js("window.__trDone&&window.__trDone(" + q(id) + ",false,'')");
                } finally {
                    if (tr != null) tr.close();
                }
            });
        }

        @JavascriptInterface public boolean ttsReady() { return ttsOk; }

        @JavascriptInterface
        public boolean speak(String uid, String text, float rate, String lang) {
            if (!premium || !ttsOk || tts == null) return false;
            try {
                tts.setLanguage(Locale.forLanguageTag(lang == null || lang.isEmpty() ? "en" : lang));
                tts.setSpeechRate(rate);
                return tts.speak(text, TextToSpeech.QUEUE_ADD, null, uid) == TextToSpeech.SUCCESS;
            } catch (Exception e) { return false; }
        }

        @JavascriptInterface
        public void stopSpeak() { try { if (tts != null) tts.stop(); } catch (Exception ignored) { } }

        @JavascriptInterface
        public void keepAwake(final boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        /** fmt: pdf | images | txt | docx ; part: text | tash | trans | sum ; mode: share | save */
        @JavascriptInterface
        public void export(final String id, final String fmt, final String part, final String mode) {
            js("window.__busy&&window.__busy(true)");
            work.execute(() -> {
                try {
                    JSONObject m = docs.meta(id);
                    String title = m.optString("title");
                    File f;
                    String mime;
                    if ("pdf".equals(fmt)) { f = docs.exportPdf(id); mime = "application/pdf"; }
                    else if ("images".equals(fmt)) { f = docs.exportImages(id); mime = f.getName().endsWith(".zip") ? "application/zip" : "image/jpeg"; }
                    else {
                        if (!part.matches("text|tash|trans|sum")) throw new Exception("part");
                        String t = Docs.readText(new File(docs.dir(id), part + ".txt"));
                        String suffix = "text".equals(part) ? "" : " - " + part;
                        if ("docx".equals(fmt)) { f = docs.exportDocx(title + suffix, t); mime = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"; }
                        else { f = docs.exportTxt(title + suffix, t); mime = "text/plain"; }
                    }
                    final File ff = f;
                    final String mm = mime;
                    runOnUiThread(() -> {
                        js("window.__busy&&window.__busy(false)");
                        if ("save".equals(mode)) saveAs(ff, mm); else share(ff, mm);
                        js("window.__exported&&window.__exported(true)");
                    });
                } catch (Throwable e) {
                    js("window.__busy&&window.__busy(false)");
                    js("window.__exported&&window.__exported(false)");
                }
            });
        }

        @JavascriptInterface
        public void copyText(final String text) {
            runOnUiThread(() -> {
                android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("text", text));
            });
        }

        @JavascriptInterface
        public void openUrl(final String url) {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void rate() {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + getPackageName()))); }
            catch (Exception e) { openUrl("https://play.google.com/store/apps/details?id=" + getPackageName()); }
        }

        @JavascriptInterface
        public void email() {
            try {
                Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + SUPPORT_EMAIL));
                i.putExtra(Intent.EXTRA_SUBJECT, "Smart Scanner");
                startActivity(i);
            } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void subInfo() {
            js("window.__subInfo&&window.__subInfo(" + q(price("monthly")) + "," + q(price("yearly")) + ")");
        }

        @JavascriptInterface
        public void subscribe(final String plan) {
            runOnUiThread(() -> {
                ProductDetails.SubscriptionOfferDetails o = offer(plan);
                if (o == null) { js("window.__subRes&&window.__subRes('unavailable')"); return; }
                List<BillingFlowParams.ProductDetailsParams> pl = new ArrayList<>();
                pl.add(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(subDetails).setOfferToken(o.getOfferToken()).build());
                billing.launchBillingFlow(MainActivity.this, BillingFlowParams.newBuilder().setProductDetailsParamsList(pl).build());
            });
        }

        @JavascriptInterface
        public void showAd(final String tag) { runOnUiThread(() -> adThen(tag)); }

        @JavascriptInterface
        public void exitApp() { runOnUiThread(MainActivity.this::finish); }
    }
}
