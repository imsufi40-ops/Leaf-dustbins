package com.leafdustbin.app;

import android.Manifest;
import android.app.PendingIntent;
import android.content.ContentUris;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import androidx.core.app.ActivityCompat;
import com.getcapacitor.BridgeActivity;
import com.getcapacitor.BridgeWebChromeClient;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MainActivity extends BridgeActivity {
    private final List<Uri> picked = new ArrayList<>();

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Block screenshots and screen recording
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);

        // Ask permissions on launch
        ActivityCompat.requestPermissions(this, new String[]{
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.POST_NOTIFICATIONS,
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.READ_EXTERNAL_STORAGE
        }, 1);

        // Remember which files the user picked, so the originals can be deleted later
        WebView wv = getBridge().getWebView();
        wv.setWebChromeClient(new BridgeWebChromeClient(getBridge()) {
            @Override
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, WebChromeClient.FileChooserParams p) {
                ValueCallback<Uri[]> wrap = uris -> {
                    picked.clear();
                    if (uris != null) picked.addAll(Arrays.asList(uris));
                    cb.onReceiveValue(uris);
                };
                return super.onShowFileChooser(w, wrap, p);
            }
        });
        wv.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public int count() { return picked.size(); }

            @JavascriptInterface
            public void deletePicked() { runOnUiThread(() -> doDelete()); }
        }, "LeafNative");
    }

    private Uri toMedia(Uri u) {
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                Uri m = MediaStore.getMediaUri(this, u);
                if (m != null) return m;
            }
            String auth = u.getAuthority();
            if ("com.android.providers.media.documents".equals(auth)) {
                String[] p = DocumentsContract.getDocumentId(u).split(":");
                long n = Long.parseLong(p[1]);
                switch (p[0]) {
                    case "image": return ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, n);
                    case "video": return ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, n);
                    case "audio": return ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, n);
                    default: return ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), n);
                }
            }
            if ("com.android.providers.downloads.documents".equals(auth)) {
                String id = DocumentsContract.getDocumentId(u);
                if (id.startsWith("msf:")) {
                    return ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), Long.parseLong(id.substring(4)));
                }
            }
            if ("media".equals(auth)) {
                return ContentUris.withAppendedId(MediaStore.Files.getContentUri("external"), ContentUris.parseId(u));
            }
        } catch (Exception e) { }
        return null;
    }

    private void doDelete() {
        List<Uri> targets = new ArrayList<>();
        for (Uri u : picked) {
            Uri m = toMedia(u);
            if (m != null) targets.add(m);
            else {
                try { DocumentsContract.deleteDocument(getContentResolver(), u); } catch (Exception e) { }
            }
        }
        picked.clear();
        if (targets.isEmpty()) return;
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                PendingIntent pi = MediaStore.createDeleteRequest(getContentResolver(), targets);
                startIntentSenderForResult(pi.getIntentSender(), 4242, null, 0, 0, 0);
            } else {
                for (Uri u : targets) {
                    try { getContentResolver().delete(u, null, null); } catch (Exception e) { }
                }
            }
        } catch (Exception e) { }
    }
}
