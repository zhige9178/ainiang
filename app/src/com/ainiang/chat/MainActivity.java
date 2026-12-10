package com.ainiang.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import java.security.MessageDigest;
import android.graphics.Color;
import android.net.Uri;
import android.os.Environment;
import android.provider.Settings;
import java.io.FileInputStream;
import org.json.JSONObject;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import android.media.MediaPlayer;
import android.util.Base64;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;

public class MainActivity extends Activity {

    private static final int REQ_FILE = 1001;

    private WebView webView;
    private long lastBackAt = 0;   // 连按两次才退出，防误触
    private ValueCallback<Uri[]> filePathCallback;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private MediaPlayer player;
    private android.content.BroadcastReceiver updReceiver;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(Color.parseColor("#0f0f13"));
            getWindow().setNavigationBarColor(Color.parseColor("#0f0f13"));
        }

        if (!checkSignature()) {
            new AlertDialog.Builder(this)
                    .setTitle("版本已被修改")
                    .setMessage("这个安装包的签名和原版对不上，可能被人改过。出于安全考虑，程序会关闭。请安装原版。")
                    .setPositiveButton("退出", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) { finish(); }
                    })
                    .setCancelable(false)
                    .show();
            return;
        }

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#f7f8fc"));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);

        webView.setWebViewClient(new WebViewClient());

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsAlert(WebView view, String url, String message, final JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage(message)
                        .setPositiveButton("好", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { result.confirm(); }
                        })
                        .setCancelable(false)
                        .show();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, final JsPromptResult result) {
                final EditText input = new EditText(MainActivity.this);
                input.setText(defaultValue);
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(message)
                        .setView(input)
                        .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { result.confirm(input.getText().toString()); }
                        })
                        .setNegativeButton("取消", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) { result.cancel(); }
                        })
                        .show();
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                try {
                    Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    String[] accept = params != null ? params.getAcceptTypes() : null;
                    if (accept != null && accept.length > 0 && accept[0] != null && accept[0].length() > 0) {
                        String t = accept[0];
                        if (t.contains("image")) {
                            intent.setType("image/*");
                        } else {
                            intent.setType("*/*");
                        }
                    } else {
                        intent.setType("*/*");
                    }
                    startActivityForResult(Intent.createChooser(intent, "选择文件"), REQ_FILE);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }
        });

        tts = new TextToSpeech(this, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true;
                    try {
                        tts.setLanguage(Locale.SIMPLIFIED_CHINESE);
                    } catch (Exception e) {
                    }
                }
            }
        });

        webView.addJavascriptInterface(new TTSBridge(), "AndroidTTS");
        webView.addJavascriptInterface(new VoiceBridge(), "VoiceClone");
        webView.addJavascriptInterface(new SaveBridge(), "SaveBox");
        webView.addJavascriptInterface(new WebFetch(), "WebFetch");
        webView.addJavascriptInterface(new OpenLink(), "OpenLink");
        webView.addJavascriptInterface(new AppInfo(), "AppInfo");
        webView.addJavascriptInterface(new Vault(), "Vault");
        webView.addJavascriptInterface(new Updater(), "Updater");

        int deleted = 0;
        try {
            android.content.SharedPreferences sp = getSharedPreferences("upd", MODE_PRIVATE);
            int pend = sp.getInt("pending_vc", 0);
            int nowVc = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;

            // 1) 装成功了：把私有目录里那份安装包删掉
            if (pend > 0 && nowVc >= pend) {
                java.io.File old = new java.io.File(getFilesDir(), "update.apk");
                if (old.exists()) old.delete();
                sp.edit().remove("pending_vc").apply();
            }

            // 2) 不管装没装成功，下载目录里的更新包只留最新一个。
            //    装不上的时候也会越堆越多，所以这一步每次启动都跑。
            //    只碰「AI娘-1.2.3.apk」这种带三位版本号的；AI娘.apk / AI娘-自用.apk 不碰。
            try {
                java.io.File dir = android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_DOWNLOADS);
                if (dir != null && dir.isDirectory()) {
                    java.io.File[] fs = dir.listFiles();
                    if (fs != null) {
                        java.util.ArrayList<java.io.File> upd = new java.util.ArrayList<>();
                        for (java.io.File fx : fs) {
                            if (fx.getName().matches("^AI娘[\\u4e00-\\u9fa5]{0,4}-\\d+\\.\\d+\\.\\d+\\.apk$")) {
                                upd.add(fx);
                            }
                        }
                        if (upd.size() > 1) {
                            java.util.Collections.sort(upd, new java.util.Comparator<java.io.File>() {
                                public int compare(java.io.File a, java.io.File b) {
                                    return Long.compare(b.lastModified(), a.lastModified());
                                }
                            });
                            long nowMs = System.currentTimeMillis();
                            for (int i = 1; i < upd.size(); i++) {
                                if (nowMs - upd.get(i).lastModified() > 10 * 60 * 1000) {
                                    if (upd.get(i).delete()) deleted++;
                                }
                            }
                        }
                    }
                }
            } catch (Exception e9) {}

            if (deleted > 0) {
                final int dn = deleted;
                runOnUiThread(new Runnable() {
                    public void run() {
                        try {
                            webView.evaluateJavascript(
                                "setTimeout(function(){toast('清掉了 " + dn + " 个旧的安装包')},1800)", null);
                        } catch (Exception e8) {}
                    }
                });
            }
        } catch (Exception e) {}


        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }

    public class TTSBridge {
        @JavascriptInterface
        public boolean ready() {
            return tts != null && ttsReady;
        }

        @JavascriptInterface
        public void speak(String text, float pitch, float rate) {
            if (tts == null || text == null) return;
            try {
                tts.stop();
                tts.setPitch(Math.max(0.3f, Math.min(2.0f, pitch)));
                tts.setSpeechRate(Math.max(0.3f, Math.min(2.0f, rate)));
                tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "u" + System.currentTimeMillis());
            } catch (Exception e) {
            }
        }

        @JavascriptInterface
        public void stop() {
            try { if (tts != null) tts.stop(); } catch (Exception e) { }
        }

        @JavascriptInterface
        public String voices() {
            if (tts == null) return "[]";
            StringBuilder sb = new StringBuilder("[");
            try {
                Set<Voice> vs = tts.getVoices();
                boolean first = true;
                if (vs != null) {
                    for (Voice v : vs) {
                        if (v == null || v.getLocale() == null) continue;
                        String lang = v.getLocale().toString();
                        if (!lang.toLowerCase(Locale.ROOT).startsWith("zh")) continue;
                        if (v.getName() != null && v.getName().indexOf("network") >= 0) continue;
                        if (!first) sb.append(",");
                        first = false;
                        sb.append("{\"name\":\"").append(esc(v.getName())).append("\",\"lang\":\"").append(esc(lang)).append("\"}");
                    }
                }
            } catch (Exception e) {
            }
            sb.append("]");
            return sb.toString();
        }

        @JavascriptInterface
        public void setVoice(String name) {
            if (tts == null || name == null) return;
            try {
                Set<Voice> vs = tts.getVoices();
                if (vs == null) return;
                for (Voice v : vs) {
                    if (v != null && name.equals(v.getName())) { tts.setVoice(v); return; }
                }
            } catch (Exception e) {
            }
        }

        private String esc(String s) {
            if (s == null) return "";
            return s.replace("\\", "\\\\").replace("\"", "\\\"");
        }
    }

    /** 下载下来的安装包必须是我们自己签名的，否则拒装（防更新源被换包） */
    private boolean verifyApkSignature(String path) {
        try {
            Signature[] sigs = null;
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = getPackageManager().getPackageArchiveInfo(
                        path, PackageManager.GET_SIGNING_CERTIFICATES);
                if (pi != null && pi.signingInfo != null) {
                    sigs = pi.signingInfo.getApkContentsSigners();   // 同样只认当前签名者
                }
            } else {
                PackageInfo pi = getPackageManager().getPackageArchiveInfo(
                        path, PackageManager.GET_SIGNATURES);
                if (pi != null) sigs = pi.signatures;
            }
            if (sigs == null || sigs.length == 0) return false;
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (Signature sig : sigs) {
                byte[] hash = md.digest(sig.toByteArray());
                StringBuilder sb = new StringBuilder();
                for (byte b : hash) {
                    String h = Integer.toHexString(b & 0xff);
                    if (h.length() == 1) sb.append('0');
                    sb.append(h);
                }
                if (sb.toString().toLowerCase().equals(EXPECT_SHA256)) return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    private static final String EXPECT_SHA256 =
            "3fd2fa96512f4fb4e5d550fd22307b37fd51930f8711314e3dd7136c97271d50";

    /** 校验不了就当失败（fail-closed）。以前是 fail-open，等于没做。 */
    private boolean checkSignature() {
        try {
            Signature[] sigs = null;
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = getPackageManager().getPackageInfo(
                        getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                android.content.pm.SigningInfo si = pi.signingInfo;
                if (si != null) {
                    // 只认当前签名者。getSigningCertificateHistory 里含旧证书，
                    // 用它放行等于让轮换前的旧私钥继续有效。
                    sigs = si.getApkContentsSigners();
                }
            } else {
                PackageInfo pi = getPackageManager().getPackageInfo(
                        getPackageName(), PackageManager.GET_SIGNATURES);
                sigs = pi.signatures;
            }
            if (sigs == null || sigs.length == 0) return false;
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (Signature sig : sigs) {
                byte[] hash = md.digest(sig.toByteArray());
                StringBuilder sb = new StringBuilder();
                for (byte b : hash) {
                    String h = Integer.toHexString(b & 0xff);
                    if (h.length() == 1) sb.append('0');
                    sb.append(h);
                }
                if (sb.toString().toLowerCase().equals(EXPECT_SHA256)) return true;
            }
            return false;
        } catch (Exception e) {
            return false;   // 拿不到签名信息 = 不可信，直接拒绝
        }
    }

    public class AppInfo {
        /** 存文件到公共「下载」目录。WebView 里的 a.download 不生效，得走这里 */
        @JavascriptInterface
        public String saveToDownloads(String fileName, String base64) {
            try {
                byte[] data = Base64.decode(base64, Base64.DEFAULT);
                if (data.length == 0) return "";
                if (fileName == null || fileName.trim().length() == 0) {
                    fileName = "AI娘-" + System.currentTimeMillis();
                }
                // 去掉可能带路径的字符，防止写到别处
                fileName = fileName.replaceAll("[\\\\/:*?\"<>|]", "_");

                // Android 10+ 走 MediaStore：写公共「下载」不需要任何存储权限。
                // 正式版把存储权限全删了，老写法在这里会静默失败。
                if (Build.VERSION.SDK_INT >= 29) {
                    String mime = "application/octet-stream";
                    if (fileName.endsWith(".txt")) mime = "text/plain";
                    else if (fileName.endsWith(".png")) mime = "image/png";
                    else if (fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")) mime = "image/jpeg";
                    else if (fileName.endsWith(".json")) mime = "application/json";
                    android.content.ContentValues cv = new android.content.ContentValues();
                    cv.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName);
                    cv.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, mime);
                    cv.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                            android.os.Environment.DIRECTORY_DOWNLOADS);
                    android.net.Uri uri = getContentResolver().insert(
                            android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (uri == null) return "";
                    java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os == null) return "";
                    os.write(data);
                    os.flush();
                    os.close();
                    return fileName;
                }
                java.io.File dir = android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_DOWNLOADS);
                if (dir == null) return "";
                if (!dir.exists()) dir.mkdirs();
                java.io.File out = new java.io.File(dir, fileName);
                java.io.FileOutputStream fos = new java.io.FileOutputStream(out);
                fos.write(data);
                fos.flush();
                fos.close();
                return fileName;   // 存成功把最终文件名给前端
            } catch (Exception e) {
                return "";
            }
        }

        /** 解 zip：把里面的文本文件全部读出来，返回 {文件名: 内容} 的 JSON */
        @JavascriptInterface
        public String unzipToJson(String b64) {
            try {
                byte[] data = Base64.decode(b64, Base64.NO_WRAP);
                if (data.length > 4 * 1024 * 1024) return "{\"err\":\"压缩包太大（上限 4MB）\"}";
                java.util.zip.ZipInputStream zis =
                        new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(data));
                org.json.JSONObject out = new org.json.JSONObject();
                java.util.zip.ZipEntry e;
                int total = 0;
                while ((e = zis.getNextEntry()) != null) {
                    String name = e.getName();
                    if (e.isDirectory()) continue;
                    if (name.indexOf("__MACOSX") >= 0 || name.indexOf(".DS_Store") >= 0) continue;
                    // 只取文本类文件
                    String lower = name.toLowerCase();
                    if (!(lower.endsWith(".json") || lower.endsWith(".txt") || lower.endsWith(".md")
                            || lower.endsWith(".js") || lower.endsWith(".yaml") || lower.endsWith(".yml"))) {
                        continue;
                    }
                    java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = zis.read(buf)) > 0) {
                        bos.write(buf, 0, n);
                        total += n;
                        if (total > 3 * 1024 * 1024) break;
                    }
                    String key = name;
                    int slash = key.lastIndexOf('/');
                    if (slash >= 0) key = key.substring(slash + 1);
                    out.put(key, new String(bos.toByteArray(), "UTF-8"));
                }
                zis.close();
                return out.toString();
            } catch (Exception ex) {
                try { return new org.json.JSONObject().put("err", "解压失败：" + ex.getMessage()).toString(); }
                catch (Exception e2) { return "{\"err\":\"解压失败\"}"; }
            }
        }

        @JavascriptInterface
        public String packageName() {
            try { return getPackageName(); } catch (Exception e) { return ""; }
        }

        @JavascriptInterface
        public String versionCode() {
            try {
                return String.valueOf(getPackageManager().getPackageInfo(getPackageName(), 0).versionCode);
            } catch (Exception e) { return "?"; }
        }

        @JavascriptInterface
        public String version() {
            try {
                return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
            } catch (Exception e) {
                return "0";
            }
        }
    }

    public class OpenLink {
        @JavascriptInterface
        public void open(final String url) {
            if (url == null || url.length() < 8) return;
            if (!url.startsWith("http://") && !url.startsWith("https://")) return;
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(i);
                    } catch (Exception e) {
                    }
                }
            });
        }
    }

    /* 更新元数据验签用：version.json 里的 sig 必须能用这把公钥验过，
       私钥只在发布机上，指向别处的元数据一律不认。 */
    /* 两把公钥：主钥匙（现在用）和备用钥匙。任一把验过即可。
       主钥匙丢了或泄露，切到备用钥匙签一次就行，用户不用重新装 App。 */
    private static final String[] META_PUBKEYS = {
            "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA0w92zSMC0/0SowxfgmRpOitKXvJ6GCwWrxT/Dq2bFgzyV9qsIOwCZ+vr4Xwac9ElhsGrH7dk7FMZPiRmI0J7jUHMuDUbDvzV0WEYPS1GotCZoj59Tn6NaYCLS25qRsMUlG9wYhpBzs+Qp9Hya20FRsD3CU5PZgGgXU/LPtteQMkmkwCKE/6QZIuKoClvAJJLbpoc9AFmWGWnmm+ht+SrjRRvziMzPs3TTNewf6mP5O9uF7/0yb4fRi8arS8Na/OcK24BsxJkrjF7PtKwL7S/YHUwNX1U4j0f6t9D/Xc4zNnrblWIJa3Vj6acY+0W9irpWfVxqJ07KGLOnZ7lT7hZ6wIDAQAB",
            "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA32h+JlrBj5HfBB7DNF/d4QsApB6gCsR+8TgHTHLi6Fbtv7P2DNT39xom5ATuEc5gwy3ufnnN08Llce1XhLU4Lz0id8+3w+5/mY4/4IBbQGShLCbDQRXhxq0LcPoyA4brTgWLVlQilYBF4MiWdvsllTdFBl4dNpaspvLtHHQJpERrn1s/RIC3GBom+xXfYk0S2r8XL0pYo7KwTPmnlymMWjVsgXITaO286tx23cCx3OH+CLzDpop1pzSAM9ryRIpCxSEJHRjv0Q7qglERKqk5ILU3EIjpWNuMvKQv8BI3nKFsASQkoSILp84qJrs2y9lUKoijXFwlWEQxHCnE9h9trQIDAQAB"
    };

    @JavascriptInterface
    public boolean verifyMeta(String payload, String sigB64) {
        try {
            if (payload == null || sigB64 == null || sigB64.length() == 0) return false;
            byte[] sig = Base64.decode(sigB64, Base64.NO_WRAP);
            for (String pub : META_PUBKEYS) {
                try {
                    byte[] der = Base64.decode(pub, Base64.NO_WRAP);
                    java.security.spec.X509EncodedKeySpec spec =
                            new java.security.spec.X509EncodedKeySpec(der);
                    java.security.PublicKey pk =
                            java.security.KeyFactory.getInstance("RSA").generatePublic(spec);
                    java.security.Signature sg = java.security.Signature.getInstance("SHA256withRSA");
                    sg.initVerify(pk);
                    sg.update(payload.getBytes("UTF-8"));
                    if (sg.verify(sig)) return true;
                } catch (Exception e2) {}
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /* 抓网页只允许这些域名。协议白名单挡不住内网探测和提示词注入——那两种用的是合法 https。 */
    private static final String[] FETCH_HOSTS = {
            "raw.githubusercontent.com",
            "gcore.jsdelivr.net",
            "fastly.jsdelivr.net",
            "cdn.jsdelivr.net",
            "cdn.statically.io",
            "gh-proxy.com",
            "cn.bing.com",
            "www.sogou.com",
            "cnmeme.wiki"
    };

    private boolean hostAllowed(String url) {
        try {
            String h = new java.net.URL(url).getHost();
            if (h == null) return false;
            h = h.toLowerCase();
            for (int i = 0; i < FETCH_HOSTS.length; i++) {
                if (h.equals(FETCH_HOSTS[i]) || h.endsWith("." + FETCH_HOSTS[i])) return true;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public class WebFetch {
        @JavascriptInterface
        public void get(final String url, final String cb) {
            // 回调名白名单放在最前面，合法分支和拒绝分支共用同一个已校验的字符串
            final String safeCb = (cb != null && cb.matches("^[A-Za-z_$][A-Za-z0-9_$.]*$")) ? cb : null;
            if (safeCb == null) return;
            // 只认 https：http 会被中间人替换内容，而抓回的内容会进提示词。
            // 白名单里 8 个域名全都支持 https；用户自建的 http 接口走前端 fetch，不经过这里。
            if (url == null || !url.startsWith("https://") || !hostAllowed(url)) {
                runOnUiThread(new Runnable() {
                    public void run() {
                        try { webView.evaluateJavascript(safeCb + "('')", null); } catch (Exception e) {}
                    }
                });
                return;
            }
            new Thread(new Runnable() {
                public void run() {
                    String body = "";
                    try {
                        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                        c.setRequestMethod("GET");
                        c.setRequestProperty("User-Agent",
                                "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120 Mobile Safari/537.36");
                        c.setRequestProperty("Accept-Encoding", "identity");
                        c.setConnectTimeout(12000);
                        c.setReadTimeout(15000);
                        int code = c.getResponseCode();
                        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
                        if (in != null) {
                            ByteArrayOutputStream out = new ByteArrayOutputStream();
                            byte[] buf = new byte[8192];
                            int n;
                            while ((n = in.read(buf)) > 0) {
                                out.write(buf, 0, n);
                                if (out.size() >= 60000) break;   // 够用就停，避免大响应把内存吃光
                            }
                            in.close();
                            try { c.disconnect(); } catch (Exception e2) {}
                            body = new String(out.toByteArray(), "UTF-8");
                        }
                    } catch (Exception e) {
                        body = "";
                    }
                    final String result = body.length() > 60000 ? body.substring(0, 60000) : body;
                    runOnUiThread(new Runnable() {
                        public void run() {
                            try {
                                webView.evaluateJavascript(safeCb + "(" + JSONObject.quote(result) + ")", null);
                            } catch (Exception e) {
                            }
                        }
                    });
                }
            }).start();
        }
    }

    public class SaveBridge {
        private File statsFile() { return fileOf("stats.json"); }

        private File fileOf(String name) {
            File dir = new File(Environment.getExternalStorageDirectory(), "DSH-Go/ainiang");
            if (!dir.exists()) dir.mkdirs();
            return new File(dir, name);
        }

        @JavascriptInterface
        public String readFile(String name) {
            try {
                File f = fileOf(name);
                if (!f.exists()) return "";
                FileInputStream in = new FileInputStream(f);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close();
                return new String(out.toByteArray(), "UTF-8");
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public boolean writeFile(String name, String json) {
            try {
                File f = fileOf(name);
                FileOutputStream fo = new FileOutputStream(f);
                fo.write(json.getBytes("UTF-8"));
                fo.close();
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        @JavascriptInterface
        public boolean canWrite() {
            if (Build.VERSION.SDK_INT >= 30) {
                return Environment.isExternalStorageManager();
            }
            return true;
        }

        @JavascriptInterface
        public void askPermission() {
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        if (Build.VERSION.SDK_INT >= 30) {
                            Intent i = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                            i.setData(Uri.parse("package:" + getPackageName()));
                            startActivity(i);
                        }
                    } catch (Exception e) {
                    }
                }
            });
        }

        @JavascriptInterface
        public String read() {
            try {
                File f = statsFile();
                if (!f.exists()) return "";
                FileInputStream in = new FileInputStream(f);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close();
                return new String(out.toByteArray(), "UTF-8");
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public boolean write(String json) {
            try {
                File f = statsFile();
                FileOutputStream fo = new FileOutputStream(f);
                fo.write(json.getBytes("UTF-8"));
                fo.close();
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }

    public class VoiceBridge {
        private void done(final String json) {
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        webView.evaluateJavascript("window.__vc && window.__vc(" + json + ")", null);
                    } catch (Exception e) {
                    }
                }
            });
        }

        private String q(String v) {
            if (v == null) return "\"\"";
            return "\"" + v.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ") + "\"";
        }

        @JavascriptInterface
        public void cloneVoice(final String kind, final String apiKey, final String groupId,
                               final String voiceName, final String base64Audio) {
            new Thread(new Runnable() {
                public void run() {
                    try {
                        byte[] audio = Base64.decode(base64Audio, Base64.DEFAULT);
                        String vid;
                        if ("elevenlabs".equals(kind)) {
                            vid = elevenClone(apiKey, voiceName, audio);
                        } else {
                            vid = miniClone(apiKey, groupId, voiceName, audio);
                        }
                        done("{\"ok\":true,\"voiceId\":" + q(vid) + "}");
                    } catch (Exception e) {
                        done("{\"ok\":false,\"err\":" + q(String.valueOf(e.getMessage())) + "}");
                    }
                }
            }).start();
        }

        @JavascriptInterface
        public void say(final String kind, final String apiKey, final String groupId,
                        final String voiceId, final String text, final String speed, final String pitch) {
            new Thread(new Runnable() {
                public void run() {
                    try {
                        byte[] mp3;
                        if ("elevenlabs".equals(kind)) {
                            mp3 = elevenTts(apiKey, voiceId, text);
                        } else {
                            mp3 = miniTts(apiKey, groupId, voiceId, text, speed);
                        }
                        playBytes(mp3);
                    } catch (Exception e) {
                        done("{\"ok\":false,\"err\":" + q(String.valueOf(e.getMessage())) + "}");
                    }
                }
            }).start();
        }

        @JavascriptInterface
        public void stopPlay() {
            runOnUiThread(new Runnable() {
                public void run() {
                    try { if (player != null) { player.stop(); player.release(); player = null; } } catch (Exception e) { }
                }
            });
        }

        private void playBytes(byte[] data) throws Exception {
            File f = new File(getCacheDir(), "tts_" + System.currentTimeMillis() + ".mp3");
            FileOutputStream fo = new FileOutputStream(f);
            fo.write(data);
            fo.close();
            final String path = f.getAbsolutePath();
            runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        if (player != null) { player.stop(); player.release(); }
                        player = new MediaPlayer();
                        player.setDataSource(path);
                        player.prepare();
                        player.start();
                    } catch (Exception e) {
                    }
                }
            });
        }

        private String elevenClone(String key, String name, byte[] audio) throws Exception {
            String boundary = "----dsh" + UUID.randomUUID().toString().replace("-", "");
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            write(body, "--" + boundary + "\r\n");
            write(body, "Content-Disposition: form-data; name=\"name\"\r\n\r\n" + name + "\r\n");
            write(body, "--" + boundary + "\r\n");
            write(body, "Content-Disposition: form-data; name=\"files\"; filename=\"sample.mp3\"\r\n");
            write(body, "Content-Type: audio/mpeg\r\n\r\n");
            body.write(audio);
            write(body, "\r\n--" + boundary + "--\r\n");

            HttpURLConnection c = (HttpURLConnection) new URL("https://api.elevenlabs.io/v1/voices/add").openConnection();
            c.setRequestMethod("POST");
            c.setRequestProperty("xi-api-key", key);
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            c.setDoOutput(true);
            c.setConnectTimeout(30000);
            c.setReadTimeout(120000);
            OutputStream os = c.getOutputStream();
            os.write(body.toByteArray());
            os.flush();
            os.close();
            String resp = readAll(c);
            if (c.getResponseCode() >= 300) throw new Exception("克隆失败 " + c.getResponseCode() + " " + cut(resp));
            int i = resp.indexOf("\"voice_id\"");
            if (i < 0) throw new Exception("返回里没有 voice_id：" + cut(resp));
            int a = resp.indexOf("\"", i + 10) + 1;
            int b = resp.indexOf("\"", a);
            return resp.substring(a, b);
        }

        private byte[] elevenTts(String key, String voiceId, String text) throws Exception {
            String payload = "{\"text\":" + q(text) + ",\"model_id\":\"eleven_multilingual_v2\",\"voice_settings\":{\"stability\":0.5,\"similarity_boost\":0.85}}";
            HttpURLConnection c = (HttpURLConnection) new URL("https://api.elevenlabs.io/v1/text-to-speech/" + voiceId).openConnection();
            c.setRequestMethod("POST");
            c.setRequestProperty("xi-api-key", key);
            c.setRequestProperty("Content-Type", "application/json");
            c.setDoOutput(true);
            c.setConnectTimeout(30000);
            c.setReadTimeout(120000);
            OutputStream os = c.getOutputStream();
            os.write(payload.getBytes("UTF-8"));
            os.close();
            if (c.getResponseCode() >= 300) throw new Exception("合成失败 " + c.getResponseCode() + " " + cut(readAll(c)));
            return readBytes(c.getInputStream());
        }

        private String miniClone(String key, String groupId, String name, byte[] audio) throws Exception {
            String boundary = "----dsh" + UUID.randomUUID().toString().replace("-", "");
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            write(body, "--" + boundary + "\r\n");
            write(body, "Content-Disposition: form-data; name=\"purpose\"\r\n\r\nvoice_clone\r\n");
            write(body, "--" + boundary + "\r\n");
            write(body, "Content-Disposition: form-data; name=\"file\"; filename=\"sample.mp3\"\r\n");
            write(body, "Content-Type: audio/mpeg\r\n\r\n");
            body.write(audio);
            write(body, "\r\n--" + boundary + "--\r\n");

            HttpURLConnection c = (HttpURLConnection) new URL("https://api.minimax.chat/v1/files/upload?GroupId=" + groupId).openConnection();
            c.setRequestMethod("POST");
            c.setRequestProperty("Authorization", "Bearer " + key);
            c.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
            c.setDoOutput(true);
            c.setConnectTimeout(30000);
            c.setReadTimeout(120000);
            OutputStream os = c.getOutputStream();
            os.write(body.toByteArray());
            os.close();
            String up = readAll(c);
            if (c.getResponseCode() >= 300) throw new Exception("上传失败 " + c.getResponseCode() + " " + cut(up));
            String fid = pickNumber(up, "file_id");
            if (fid == null) throw new Exception("上传没返回 file_id：" + cut(up));

            String vid = "dsh" + System.currentTimeMillis();
            String payload = "{\"voice_id\":" + q(vid) + ",\"file_id\":" + fid + "}";
            HttpURLConnection c2 = (HttpURLConnection) new URL("https://api.minimax.chat/v1/voice_clone?GroupId=" + groupId).openConnection();
            c2.setRequestMethod("POST");
            c2.setRequestProperty("Authorization", "Bearer " + key);
            c2.setRequestProperty("Content-Type", "application/json");
            c2.setDoOutput(true);
            c2.setConnectTimeout(30000);
            c2.setReadTimeout(120000);
            OutputStream os2 = c2.getOutputStream();
            os2.write(payload.getBytes("UTF-8"));
            os2.close();
            String r2 = readAll(c2);
            if (c2.getResponseCode() >= 300) throw new Exception("克隆失败 " + c2.getResponseCode() + " " + cut(r2));
            if (r2.indexOf("base_resp") >= 0 && r2.indexOf("\"status_code\":0") < 0 && r2.indexOf("\"status_code\": 0") < 0) {
                throw new Exception("克隆被拒：" + cut(r2));
            }
            return vid;
        }

        private byte[] miniTts(String key, String groupId, String voiceId, String text, String speed) throws Exception {
            String payload = "{\"model\":\"speech-01-turbo\",\"text\":" + q(text) +
                    ",\"voice_setting\":{\"voice_id\":" + q(voiceId) + ",\"speed\":" + speed + ",\"vol\":1,\"pitch\":0}" +
                    ",\"audio_setting\":{\"format\":\"mp3\",\"sample_rate\":32000}}";
            HttpURLConnection c = (HttpURLConnection) new URL("https://api.minimax.chat/v1/t2a_v2?GroupId=" + groupId).openConnection();
            c.setRequestMethod("POST");
            c.setRequestProperty("Authorization", "Bearer " + key);
            c.setRequestProperty("Content-Type", "application/json");
            c.setDoOutput(true);
            c.setConnectTimeout(30000);
            c.setReadTimeout(120000);
            OutputStream os = c.getOutputStream();
            os.write(payload.getBytes("UTF-8"));
            os.close();
            String resp = readAll(c);
            if (c.getResponseCode() >= 300) throw new Exception("合成失败 " + c.getResponseCode() + " " + cut(resp));
            int i = resp.indexOf("\"audio\"");
            if (i < 0) throw new Exception("没有音频：" + cut(resp));
            int a = resp.indexOf("\"", i + 7) + 1;
            int b = resp.indexOf("\"", a);
            String hex = resp.substring(a, b);
            int n = hex.length() / 2;
            byte[] out = new byte[n];
            for (int k = 0; k < n; k++) {
                out[k] = (byte) Integer.parseInt(hex.substring(k * 2, k * 2 + 2), 16);
            }
            return out;
        }

        private String pickNumber(String json, String key) {
            int i = json.indexOf("\"" + key + "\"");
            if (i < 0) return null;
            int c = json.indexOf(":", i);
            if (c < 0) return null;
            StringBuilder sb = new StringBuilder();
            for (int k = c + 1; k < json.length(); k++) {
                char ch = json.charAt(k);
                if (ch == ' ' || ch == '\"' || ch == ',') continue;
                if (ch >= '0' && ch <= '9') sb.append(ch);
                else if (sb.length() > 0) break;
            }
            return sb.length() > 0 ? sb.toString() : null;
        }

        private void write(ByteArrayOutputStream o, String s) throws Exception {
            o.write(s.getBytes("UTF-8"));
        }

        private String readAll(HttpURLConnection c) throws Exception {
            InputStream in;
            try { in = c.getInputStream(); } catch (Exception e) { in = c.getErrorStream(); }
            if (in == null) return "";
            return new String(readBytes(in), "UTF-8");
        }

        private byte[] readBytes(InputStream in) throws Exception {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return out.toByteArray();
        }

        private String cut(String s) {
            if (s == null) return "";
            return s.length() > 180 ? s.substring(0, 180) : s;
        }
    }

    @Override
    protected void onDestroy() {
        try { if (tts != null) { tts.stop(); tts.shutdown(); } } catch (Exception e) { }
        try { if (player != null) { player.release(); player = null; } } catch (Exception e) { }
        try { if (updReceiver != null) { unregisterReceiver(updReceiver); updReceiver = null; } } catch (Exception e) { }
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_FILE) {
            if (filePathCallback != null) {
                Uri[] results = null;
                if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                    results = new Uri[]{ data.getData() };
                }
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        if (webView == null) {
            super.onBackPressed();
            return;
        }
        webView.evaluateJavascript(
                "(function(){try{return window.__handleBack?window.__handleBack():false}catch(e){return false}})()",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String value) {
                        if (!"true".equals(value)) {
                            if (webView.canGoBack()) {
                                webView.goBack();
                            } else {
                                long now = System.currentTimeMillis();
                                if (now - lastBackAt < 2000) {
                                    finish();
                                } else {
                                    lastBackAt = now;
                                    try {
                                        android.widget.Toast.makeText(MainActivity.this,
                                                "再按一次返回退出", android.widget.Toast.LENGTH_SHORT).show();
                                    } catch (Exception e) { }
                                }
                            }
                        }
                    }
                });
    }

    /* ================= 密钥保险箱：AES-GCM + Android Keystore ================= */
    /* 密钥由系统托管，存在 Keystore 里，导出存储文件也解不开 */
    public class Vault {
        private static final String ALIAS = "ainiang_vault_v1";

        private synchronized javax.crypto.SecretKey getKey() throws Exception {
            java.security.KeyStore ks = java.security.KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (!ks.containsAlias(ALIAS)) {
                javax.crypto.KeyGenerator kg = javax.crypto.KeyGenerator.getInstance(
                        android.security.keystore.KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
                android.security.keystore.KeyGenParameterSpec spec =
                        new android.security.keystore.KeyGenParameterSpec.Builder(ALIAS,
                                android.security.keystore.KeyProperties.PURPOSE_ENCRYPT
                              | android.security.keystore.KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build();
                kg.init(spec);
                kg.generateKey();
            }
            return (javax.crypto.SecretKey) ks.getKey(ALIAS, null);
        }

        @JavascriptInterface
        public String encrypt(String plain) {
            if (plain == null) return "";
            try {
                javax.crypto.Cipher c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
                c.init(javax.crypto.Cipher.ENCRYPT_MODE, getKey());
                byte[] iv = c.getIV();
                byte[] body = c.doFinal(plain.getBytes("UTF-8"));
                // 结构：[iv 长度 1 字节][iv][密文+16 字节 tag]
                byte[] all = new byte[1 + iv.length + body.length];
                all[0] = (byte) iv.length;
                System.arraycopy(iv, 0, all, 1, iv.length);
                System.arraycopy(body, 0, all, 1 + iv.length, body.length);
                return Base64.encodeToString(all, Base64.NO_WRAP);
            } catch (Exception e) {
                return "";   // 加密失败宁可空，也不退回明文
            }
        }

        @JavascriptInterface
        public String decrypt(String b64) {
            if (b64 == null || b64.length() == 0) return "";
            try {
                byte[] all = Base64.decode(b64, Base64.NO_WRAP);
                // 最短：1 字节长度 + 12 字节 IV + 16 字节 tag = 29
                if (all.length < 29) return "";
                int ivLen = all[0] & 0xff;
                if (ivLen < 12 || ivLen > 16 || all.length < 1 + ivLen + 16) return "";
                byte[] iv = new byte[ivLen];
                System.arraycopy(all, 1, iv, 0, ivLen);
                byte[] body = new byte[all.length - 1 - ivLen];
                System.arraycopy(all, 1 + ivLen, body, 0, body.length);
                javax.crypto.Cipher c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
                c.init(javax.crypto.Cipher.DECRYPT_MODE, getKey(),
                        new javax.crypto.spec.GCMParameterSpec(128, iv));
                return new String(c.doFinal(body), "UTF-8");
            } catch (Exception e) {
                return "";
            }
        }

        @JavascriptInterface
        public boolean ready() {
            try { return getKey() != null; } catch (Exception e) { return false; }
        }
    }

    /* ================= 应用内更新：下载 + 安装 ================= */

    // 把下载好的 APK 通过 content:// 暴露给系统安装器（Android 7+ 禁止 file://）
    public static class ApkProvider extends android.content.ContentProvider {
        public ApkProvider() { super(); }
        @Override public boolean onCreate() { return true; }
        @Override public android.database.Cursor query(android.net.Uri uri, String[] projection,
                String selection, String[] selectionArgs, String sortOrder) { return null; }
        @Override public String getType(android.net.Uri uri) { return "application/vnd.android.package-archive"; }
        @Override public android.net.Uri insert(android.net.Uri uri, android.content.ContentValues values) { return null; }
        @Override public int delete(android.net.Uri uri, String selection, String[] selectionArgs) { return 0; }
        @Override public int update(android.net.Uri uri, android.content.ContentValues values,
                String selection, String[] selectionArgs) { return 0; }
        @Override public android.os.ParcelFileDescriptor openFile(android.net.Uri uri, String mode)
                throws java.io.FileNotFoundException {
            // 只放行 update.apk / update_<数字>.apk，只读，别的一律拒绝
            if (mode != null && mode.indexOf('w') >= 0) throw new java.io.FileNotFoundException("只读");
            String seg = (uri == null) ? "" : uri.getLastPathSegment();
            if (seg == null || !seg.matches("^update(_\\d+)?\\.apk$")) {
                throw new java.io.FileNotFoundException("路径不允许");
            }
            java.io.File f = new java.io.File(getContext().getFilesDir(), seg);
            if (!f.exists()) throw new java.io.FileNotFoundException("没有这个文件");
            return android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY);
        }
    }

    public class Updater {
        private volatile int prog = -1;
        private long sysDownloadId = -1L;
        private String sysFileName = "";
        private volatile String state = "idle";
        private volatile boolean running = false;

        @JavascriptInterface
        public int progress() { return prog; }

        @JavascriptInterface
        public String state() { return state; }

        @JavascriptInterface
        public boolean canInstall() {
            try {
                if (Build.VERSION.SDK_INT >= 26) return getPackageManager().canRequestPackageInstalls();
                return true;
            } catch (Exception e) { return true; }
        }

        @JavascriptInterface
        public boolean download(final String url) {
            if (running) return false;
            // 更新包只认 https：明文链路能被中间人整包替换
            if (url == null || !url.startsWith("https://")) {
                state = "更新地址不是 https，已拒绝";
                return false;
            }
            running = true;
            prog = 0;
            state = "downloading";
            new Thread(new Runnable() {
                public void run() {
                    HttpURLConnection conn = null;
                    try {
                        java.io.File out = new java.io.File(getFilesDir(), "update.apk");
                        java.io.File tmp = new java.io.File(getFilesDir(), "update.tmp");
                        if (tmp.exists()) tmp.delete();
                        if (out.exists()) out.delete();   // 先清旧的，免得下载失败后点到上次那个装回过期版本
                        URL u = new URL(url);
                        for (int hop = 0; hop < 8; hop++) {
                            try { if (conn != null) conn.disconnect(); } catch (Exception e2) {}
                            conn = (HttpURLConnection) u.openConnection();
                            conn.setInstanceFollowRedirects(false);
                            conn.setConnectTimeout(20000);
                            conn.setReadTimeout(60000);
                            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Android) AI-Niang");
                            int code = conn.getResponseCode();
                            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                                String loc = conn.getHeaderField("Location");
                                if (loc == null || loc.length() == 0) throw new Exception("跳转地址是空的");
                                if (!loc.startsWith("http")) loc = new URL(u, loc).toString();
                                u = new URL(loc);
                                continue;
                            }
                            if (code != 200) throw new Exception("服务器返回 " + code);
                            break;
                        }
                        int len = conn.getContentLength();
                        InputStream in = conn.getInputStream();
                        FileOutputStream fos = new FileOutputStream(tmp);
                        byte[] buf = new byte[16384];
                        long got = 0;
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            fos.write(buf, 0, n);
                            got += n;
                            if (len > 0) prog = (int) (got * 100 / len);
                        }
                        fos.flush();
                        fos.close();
                        in.close();
                        conn.disconnect();
                        if (tmp.length() < 500000) throw new Exception("下下来的文件太小，可能不是安装包");
                        if (out.exists()) out.delete();
                        if (!tmp.renameTo(out)) throw new Exception("保存安装包失败");
                        prog = 100;
                        state = "done";
                    } catch (Exception e) {
                        prog = -2;
                        String m = e.getMessage();
                        state = (m == null || m.length() == 0) ? "下载失败，检查一下网络" : m;
                    } finally {
                        running = false;
                    }
                }
            }).start();
            return true;
        }

        @JavascriptInterface
        public String apkVersion() {
            try {
                java.io.File f = new java.io.File(getFilesDir(), "update.apk");
                if (!f.exists()) return "";
                PackageInfo pi = getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), 0);
                if (pi == null) return "";
                return pi.versionName + "|" + pi.versionCode;
            } catch (Exception e) { return ""; }
        }

        /** 不管包从哪来，先拷到私有目录验签，过了才交给安装器 */
        /** 清掉上次留下的 update*.apk，避免占地方也避免装到旧的 */
        private void cleanOldApks() {
            try {
                java.io.File[] fs = getFilesDir().listFiles();
                if (fs == null) return;
                for (java.io.File f : fs) {
                    if (f.getName().matches("^update_\\d+\\.apk$")) f.delete();
                }
            } catch (Exception e) {}
        }

        private boolean installVerified(Uri src) {
            try {
                // 每次换一个文件名：某些 ROM 的安装器会按路径缓存包信息，
                // 固定叫 update.apk 时第二次装可能读到上一次的内容，表现成「已安装更高版本」。
                cleanOldApks();
                final String apkName = "update_" + System.currentTimeMillis() + ".apk";
                java.io.File dst = new java.io.File(getFilesDir(), apkName);
                InputStream in = getContentResolver().openInputStream(src);
                if (in == null) { state = "读不到安装包"; return false; }
                FileOutputStream out = new FileOutputStream(dst);
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                out.flush();
                out.close();
                in.close();

                if (dst.length() < 500000) { dst.delete(); state = "下载的文件不完整"; return false; }
                if (!verifyApkSignature(dst.getAbsolutePath())) {
                    dst.delete();
                    state = "安装包签名对不上（不是我们发的），已经删掉了";
                    return false;
                }
                PackageInfo apkPi = getPackageManager().getPackageArchiveInfo(dst.getAbsolutePath(), 0);
                PackageInfo selfPi = getPackageManager().getPackageInfo(getPackageName(), 0);
                if (apkPi == null) { dst.delete(); state = "安装包解析失败"; return false; }
                String apkVer = apkPi.versionName + "(" + apkPi.versionCode + ")";
                if (!selfPi.packageName.equals(apkPi.packageName)) { dst.delete(); state = "包名不对"; return false; }
                if (apkPi.versionCode <= selfPi.versionCode) {
                    dst.delete();
                    state = "下到的包是 " + apkVer + "，不比现在的 " + selfPi.versionName
                          + "(" + selfPi.versionCode + ") 新，已删掉";
                    return false;
                }
                state = "准备安装 " + apkVer;

                final Uri apkUri = Uri.parse("content://" + getPackageName() + ".updater/" + apkName);
                runOnUiThread(new Runnable() {
                    public void run() {
                        // 先试专供安装的 ACTION_INSTALL_PACKAGE，不行再退回 ACTION_VIEW
                        try {
                            Intent i = new Intent(Intent.ACTION_INSTALL_PACKAGE);
                            i.setData(apkUri);
                            i.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                            return;
                        } catch (Exception e1) {}
                        try {
                            Intent i = new Intent(Intent.ACTION_VIEW);
                            i.setDataAndType(apkUri, "application/vnd.android.package-archive");
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } catch (Exception e) {
                            state = "打不开安装界面：" + e.getMessage();
                        }
                    }
                });
                state = "sys_installing";
                return true;
            } catch (Exception e) {
                state = "处理安装包失败：" + e.getMessage();
                return false;
            }
        }

        /** 告诉前端下载的文件名，方便提示用户去哪找 */
        @JavascriptInterface
        public String lastFileName() {
            return sysFileName == null ? "" : sysFileName;
        }

        /** 直接跳到「下载」目录。三层兜底，尽量让用户一眼看到安装包 */
        @JavascriptInterface
        public boolean openDownloadFolder() {
            // 1) 标准的系统文件选择器，直接定位到 Download
            try {
                Intent i = new Intent(Intent.ACTION_VIEW);
                i.setDataAndType(
                        Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload"),
                        "vnd.android.document/directory");
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(i);
                state = "已在下载目录";
                return true;
            } catch (Exception e1) {}

            // 2) 系统下载管理器：它列的就是下载过的文件，装包一定在里面
            try {
                Intent i2 = new Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS);
                i2.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i2);
                state = "已打开「下载」";
                return true;
            } catch (Exception e2) {}

            // 3) 再不行就给文件管理器根目录，至少别卡在原地
            try {
                Intent i3 = new Intent(Intent.ACTION_VIEW);
                i3.setDataAndType(Uri.parse("content://com.android.externalstorage.documents/root/primary"),
                        "vnd.android.document/root");
                i3.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i3);
                state = "已打开文件管理器";
                return true;
            } catch (Exception e3) {}

            state = "打不开文件管理器，去桌面上的「文件管理」自己找下载目录";
            return false;
        }

        /** 查系统下载器的进度：返回 "百分比|状态" */
        @JavascriptInterface
        public String sysProgress() {
            try {
                if (sysDownloadId < 0) return "-1|idle";
                android.app.DownloadManager dm =
                        (android.app.DownloadManager) getSystemService(android.content.Context.DOWNLOAD_SERVICE);
                if (dm == null) return "-1|noservice";
                android.database.Cursor c = dm.query(
                        new android.app.DownloadManager.Query().setFilterById(sysDownloadId));
                if (c == null) return "-1|noquery";
                try {
                    if (!c.moveToFirst()) return "-1|gone";
                    int st = c.getInt(c.getColumnIndex(android.app.DownloadManager.COLUMN_STATUS));
                    long done = c.getLong(c.getColumnIndex(
                            android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                    long total = c.getLong(c.getColumnIndex(
                            android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    if (st == android.app.DownloadManager.STATUS_SUCCESSFUL) return "100|done";
                    if (st == android.app.DownloadManager.STATUS_FAILED) {
                        int reason = c.getInt(c.getColumnIndex(android.app.DownloadManager.COLUMN_REASON));
                        String t = "下载失败(" + reason + ")";
                        if (reason == 1006) t = "没网络或者信号断了";
                        if (reason == 1009) t = "存储空间不够";
                        return "-2|" + t;
                    }
                    if (st == android.app.DownloadManager.STATUS_PAUSED) return "0|paused";
                    int p2 = total > 0 ? (int) (done * 100 / total) : 0;
                    return p2 + "|downloading";
                } finally {
                    c.close();
                }
            } catch (Exception e) {
                return "-1|" + e.getMessage();
            }
        }

        /** 手动点「安装」时走这里：从系统下载器拿文件再调安装 */
        @JavascriptInterface
        public boolean installSys() {
            try {
                android.app.DownloadManager dm =
                        (android.app.DownloadManager) getSystemService(android.content.Context.DOWNLOAD_SERVICE);
                if (dm == null || sysDownloadId < 0) { state = "还没开始下载"; return false; }
                final Uri uri = dm.getUriForDownloadedFile(sysDownloadId);
                if (uri == null) { state = "文件还没下好"; return false; }
                final boolean[] ok = new boolean[1];
                final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);
                new Thread(new Runnable() {
                    public void run() {
                        try { ok[0] = installVerified(uri); } finally { latch.countDown(); }
                    }
                }).start();
                latch.await(20, java.util.concurrent.TimeUnit.SECONDS);
                return ok[0];
            } catch (Exception e) {
                state = "调安装失败：" + e.getMessage();
                return false;
            }
        }

        /** 交给系统下载器下载，完成后再调安装。绕开自家 ContentProvider，MIUI 更认这条路 */
        @JavascriptInterface
        public boolean downloadBySystem(final String url, final String fileName) {
            try {
                final android.app.DownloadManager dm =
                        (android.app.DownloadManager) getSystemService(android.content.Context.DOWNLOAD_SERVICE);
                if (dm == null) { state = "系统下载服务不可用"; return false; }
                if (url == null || !url.startsWith("https://")) {
                    state = "更新地址不是 https，已拒绝";
                    return false;
                }
                android.app.DownloadManager.Request req =
                        new android.app.DownloadManager.Request(Uri.parse(url));
                req.setTitle(fileName);
                req.setDescription("AI娘 新版本");
                req.setMimeType("application/vnd.android.package-archive");
                req.setNotificationVisibility(
                        android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setAllowedOverMetered(true);
                req.setAllowedOverRoaming(true);
                try {
                    // 必须落在公共「下载」目录：装不上时用户要能在文件管理器里找到它
                    req.setDestinationInExternalPublicDir(
                            android.os.Environment.DIRECTORY_DOWNLOADS, fileName);
                } catch (Exception e2) {
                    state = "写不进下载目录：" + e2.getMessage();
                    return false;
                }
                sysDownloadId = dm.enqueue(req);
                sysFileName = fileName;

                try { if (updReceiver != null) unregisterReceiver(updReceiver); } catch (Exception e0) {}
                updReceiver = new android.content.BroadcastReceiver() {
                    public void onReceive(android.content.Context ctx, Intent it) {
                        long done = it.getLongExtra(android.app.DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                        if (done != sysDownloadId) return;
                        try { unregisterReceiver(updReceiver); updReceiver = null; } catch (Exception e3) {}
                        try {
                            Uri uri = dm.getUriForDownloadedFile(done);
                            if (uri == null) { state = "系统说下载完成了，但文件找不到"; return; }
                            final Uri _u = uri;
                            new Thread(new Runnable() {
                                public void run() { installVerified(_u); }
                            }).start();
                        } catch (Exception e4) {
                            state = "调安装失败：" + e4.getMessage();
                        }
                    }
                };
                android.content.IntentFilter filter =
                        new android.content.IntentFilter(android.app.DownloadManager.ACTION_DOWNLOAD_COMPLETE);
                if (Build.VERSION.SDK_INT >= 33) {
                    registerReceiver(updReceiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED);
                } else {
                    registerReceiver(updReceiver, filter);
                }
                state = "sys_downloading";
                return true;
            } catch (Exception e) {
                state = "交给系统下载失败：" + e.getMessage();
                return false;
            }
        }

        @JavascriptInterface
        public boolean install() {
            java.io.File f = new java.io.File(getFilesDir(), "update.apk");
            if (!f.exists() || f.length() < 500000) { state = "安装包还没下载好"; return false; }
            try {
                // 版本校验：绝不把旧包（或没下完整的包）交给安装器
                PackageInfo apkPi = getPackageManager().getPackageArchiveInfo(f.getAbsolutePath(), 0);
                PackageInfo selfPi = getPackageManager().getPackageInfo(getPackageName(), 0);
                if (apkPi == null) { state = "安装包坏了，请重新下载"; return false; }
                // 铁闸：包名必须和当前 App 一致，否则一定装错版本
                if (!selfPi.packageName.equals(apkPi.packageName)) {
                    f.delete();
                    state = "下到的是另一个版本（" + apkPi.packageName + "），"
                          + "和你现在装的不是同一个 App，已经删掉了。请重新点检查更新。";
                    return false;
                }
                if (!verifyApkSignature(f.getAbsolutePath())) {
                    f.delete();
                    state = "安装包签名对不上（不是我们发的），已经删掉了";
                    return false;
                }
                if (apkPi.versionCode <= selfPi.versionCode) {
                    f.delete();
                    state = "这个包是 " + apkPi.versionName + "，不比现在的 " + selfPi.versionName
                          + " 新，已经删掉了。请重新点检查更新。";
                    return false;
                }
                getSharedPreferences("upd", MODE_PRIVATE).edit()
                        .putInt("pending_vc", apkPi.versionCode).apply();
                if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                    state = "need_permission";
                    runOnUiThread(new Runnable() {
                        public void run() {
                            try {
                                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:" + getPackageName()));
                                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(i);
                            } catch (Exception e) {}
                        }
                    });
                    return false;
                }
                final Uri apkUri = Uri.parse("content://" + getPackageName() + ".updater/update.apk");
                state = "installing";
                runOnUiThread(new Runnable() {
                    public void run() {
                        try {
                            Intent i = new Intent(Intent.ACTION_VIEW);
                            i.setDataAndType(apkUri, "application/vnd.android.package-archive");
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } catch (Exception e) {
                            state = "打不开安装界面：" + e.getMessage();
                        }
                    }
                });
                return true;
            } catch (Exception e) {
                state = String.valueOf(e.getMessage());
                return false;
            }
        }
    }

}
