package id.ballerworks.qa.mediafixture;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.OutputStream;
import java.util.Objects;

/** Creates only synthetic test images in MediaStore on the disposable CI emulator. */
public final class SeedInstrumentation extends Instrumentation {
    private int photoCount = 6;
    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        if (arguments != null && "360".equals(arguments.getString("count"))) photoCount = 360;
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            ContentResolver resolver = getTargetContext().getContentResolver();
            Uri collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            for (int i = 0; i < photoCount; i++) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, photoCount == 6 ? "seed-" + i + ".png" : String.format(java.util.Locale.ROOT, "stress-%03d.png", i));
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_DCIM + (photoCount == 6 ? "/BWQA" : "/BWQA-" + (char)('A' + i % 3)));
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
                Uri uri = Objects.requireNonNull(resolver.insert(collection, values));
                boolean published = false;
                int w = photoCount == 6 ? 200 : i % 12 == 0 ? 1920 : 640;
                int h = photoCount == 6 ? 160 : i % 12 == 0 ? 1440 : 480;
                Bitmap bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                try {
                    bitmap.eraseColor(Color.rgb((25 * i) % 256, 110, 180));
                    if (photoCount > 6) {
                        android.graphics.Canvas canvas = new android.graphics.Canvas(bitmap);
                        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                        paint.setColor(Color.WHITE);
                        paint.setTextSize(w / 8f);
                        canvas.drawText("QA " + i, w / 8f, h / 2f, paint);
                    }
                    try (OutputStream out = Objects.requireNonNull(resolver.openOutputStream(uri, "w"))) {
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                            throw new IllegalStateException("PNG compression failed");
                        }
                    }
                    values.clear();
                    values.put(MediaStore.Images.Media.IS_PENDING, 0);
                    if (resolver.update(uri, values, null, null) != 1) {
                        throw new IllegalStateException("MediaStore failed to publish " + uri);
                    }
                    published = true;
                } finally {
                    bitmap.recycle();
                    if (!published) resolver.delete(uri, null, null);
                }
            }
            result.putString("stream", photoCount == 6 ? "Published six synthetic MediaStore images\n" : "Published 360 synthetic MediaStore images\n");
            finish(Activity.RESULT_OK, result);
        } catch (Exception error) {
            result.putString("stream", "Media fixture failed: " + error);
            finish(Activity.RESULT_CANCELED, result);
        }
    }
}
