package com.zunari.pocketledger.utils;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;

import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Simple asynchronous image loader for article thumbnails. Loads images off
 * the main thread and caches decoded bitmaps in memory. All network access is
 * over HTTPS only; invalid or non-image responses are silently ignored.
 */
public class ImageLoader {

    private static final int MAX_CACHE_BITMAPS = 64;
    private static final int IO_THREAD_POOL = 4;

    private static volatile ImageLoader instance;

    private final ExecutorService ioExecutor;
    private final Handler mainHandler;
    private final Map<String, Bitmap> memoryCache;
    private final Map<ImageView, String> imageViews;

    private ImageLoader() {
        ioExecutor = Executors.newFixedThreadPool(IO_THREAD_POOL);
        mainHandler = new Handler(Looper.getMainLooper());
        memoryCache = Collections.synchronizedMap(
                new LRUCache<>(MAX_CACHE_BITMAPS));
        imageViews = Collections.synchronizedMap(new WeakHashMap<>());
    }

    public static ImageLoader get() {
        if (instance == null) {
            synchronized (ImageLoader.class) {
                if (instance == null) {
                    instance = new ImageLoader();
                }
            }
        }
        return instance;
    }

    public void load(String url, ImageView imageView, int placeholderRes) {
        if (url == null || url.isEmpty() || imageView == null) {
            return;
        }
        imageViews.put(imageView, url);

        Context context = imageView.getContext();
        if (placeholderRes != 0) {
            imageView.setImageDrawable(context.getResources().getDrawable(placeholderRes));
        }

        Bitmap cached = memoryCache.get(url);
        if (cached != null) {
            mainHandler.post(() -> {
                if (url.equals(imageViews.get(imageView))) {
                    imageView.setImageBitmap(cached);
                }
            });
            return;
        }

        ioExecutor.execute(() -> {
            try {
                Bitmap bitmap = downloadBitmap(url);
                if (bitmap != null) {
                    memoryCache.put(url, bitmap);
                    final Bitmap finalBitmap = bitmap;
                    mainHandler.post(() -> {
                        if (url.equals(imageViews.get(imageView))) {
                            imageView.setImageBitmap(finalBitmap);
                        }
                    });
                }
            } catch (Exception ignored) {
                // Silently ignore failed image loads; article text remains usable.
            }
        });
    }

    private Bitmap downloadBitmap(String urlString) throws IOException {
        URL url = new URL(urlString);
        String protocol = url.getProtocol().toLowerCase(Locale.ROOT);
        if (!"https".equals(protocol)) {
            return null;
        }
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        try {
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(15000);
            conn.setInstanceFollowRedirects(true);
            int status = conn.getResponseCode();
            if (status < 200 || status >= 300) {
                return null;
            }
            String contentType = conn.getContentType();
            if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("image/")) {
                return null;
            }
            try (InputStream in = conn.getInputStream()) {
                return BitmapFactory.decodeStream(in);
            }
        } finally {
            conn.disconnect();
        }
    }

    public void cancel(ImageView imageView) {
        if (imageView == null) {
            return;
        }
        imageViews.remove(imageView);
    }

    @SuppressWarnings("serial")
    private static class LRUCache<K, V> extends java.util.LinkedHashMap<K, V> {
        private final int maxEntries;

        LRUCache(int maxEntries) {
            super(maxEntries + 1, 0.75f, true);
            this.maxEntries = maxEntries;
        }

        @Override
        protected boolean removeEldestEntry(java.util.Map.Entry<K, V> eldest) {
            return size() > maxEntries;
        }
    }
}
