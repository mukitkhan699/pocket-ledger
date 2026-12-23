package com.pocketledger.utils;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public final class ImageLoader {

    private static final int MAX_CACHE_SIZE = 8 * 1024 * 1024; // 8 MB
    private static final int MAX_DIMENSION = 600;
    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024; // 5 MB cap

    private static volatile ImageLoader instance;

    private final LruCache<String, Bitmap> memoryCache;
    private final OkHttpClient client;

    private ImageLoader() {
        int maxMemory = (int) (Runtime.getRuntime().maxMemory() / 1024);
        int cacheSize = Math.min(maxMemory / 8, MAX_CACHE_SIZE / 1024);
        memoryCache = new LruCache<>(cacheSize);
        client = new OkHttpClient.Builder()
                .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .build();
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

    public void load(String url, ImageView imageView, int placeholderResId) {
        if (imageView == null) {
            return;
        }
        if (!ArticleUrls.isHttpUrl(url)) {
            imageView.setTag(null);
            setPlaceholder(imageView, placeholderResId);
            return;
        }

        Bitmap cached = memoryCache.get(url);
        if (cached != null) {
            imageView.setTag(url);
            imageView.setImageBitmap(cached);
            return;
        }

        imageView.setTag(url);
        setPlaceholder(imageView, placeholderResId);

        WeakReference<ImageView> viewRef = new WeakReference<>(imageView);
        String requestUrl = url.trim();
        Request request;
        try {
            request = new Request.Builder().url(requestUrl).build();
        } catch (IllegalArgumentException e) {
            imageView.setTag(null);
            setPlaceholder(imageView, placeholderResId);
            return;
        }
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                AppExecutors.main(() -> {
                    ImageView view = viewRef.get();
                    if (view != null && requestUrl.equals(view.getTag())) {
                        setPlaceholder(view, placeholderResId);
                    }
                });
            }

            @Override
            public void onResponse(Call call, Response response) {
                try {
                    if (!response.isSuccessful()) {
                        AppExecutors.main(() -> {
                            ImageView view = viewRef.get();
                            if (view != null && requestUrl.equals(view.getTag())) {
                                setPlaceholder(view, placeholderResId);
                            }
                        });
                        return;
                    }
                    ResponseBody body = response.body();
                    if (body == null) {
                        AppExecutors.main(() -> {
                            ImageView view = viewRef.get();
                            if (view != null && requestUrl.equals(view.getTag())) {
                                setPlaceholder(view, placeholderResId);
                            }
                        });
                        return;
                    }
                    byte[] data;
                    try {
                        data = readLimited(body, MAX_IMAGE_BYTES);
                    } catch (IOException e) {
                        data = null;
                    }
                    Bitmap bitmap = data == null ? null
                            : decodeSampledBitmap(data, MAX_DIMENSION, MAX_DIMENSION);
                    if (bitmap != null) {
                        memoryCache.put(requestUrl, bitmap);
                        AppExecutors.main(() -> {
                            ImageView view = viewRef.get();
                            if (view != null && requestUrl.equals(view.getTag())) {
                                view.setImageBitmap(bitmap);
                            }
                        });
                    } else {
                        AppExecutors.main(() -> {
                            ImageView view = viewRef.get();
                            if (view != null && requestUrl.equals(view.getTag())) {
                                setPlaceholder(view, placeholderResId);
                            }
                        });
                    }
                } finally {
                    response.close();
                }
            }
        });
    }

    private static byte[] readLimited(ResponseBody body, int maxBytes) throws IOException {
        long declared = body.contentLength();
        if (declared > maxBytes) {
            throw new IOException("Image exceeded size limit");
        }
        try (InputStream input = body.byteStream();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int read;
            int total = 0;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > maxBytes) {
                    throw new IOException("Image exceeded size limit");
                }
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private static Bitmap decodeSampledBitmap(byte[] data, int reqWidth, int reqHeight) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(data, 0, data.length, options);

        options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight);

        options.inJustDecodeBounds = false;
        options.inPreferredConfig = Bitmap.Config.RGB_565;
        try {
            return BitmapFactory.decodeByteArray(data, 0, data.length, options);
        } catch (Exception e) {
            return null;
        }
    }

    private static int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        if (options.outWidth == 0 || options.outHeight == 0) {
            return 1;
        }
        int height = options.outHeight;
        int width = options.outWidth;
        int inSampleSize = 1;
        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;
            while ((halfHeight / inSampleSize) >= reqHeight
                    && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    private void setPlaceholder(ImageView imageView, int resId) {
        Drawable drawable = imageView.getContext().getResources().getDrawable(resId, null);
        imageView.setImageDrawable(drawable);
    }

    public void clearCache() {
        memoryCache.evictAll();
    }
}
