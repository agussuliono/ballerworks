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
    @Override public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            ContentResolver resolver = getTargetContext().getContentResolver();
            Uri collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
            for (int i = 0; i < 6; i++) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, "seed-" + i + ".png");
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_DCIM + "/BWQA");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
                Uri uri = Objects.requireNonNull(resolver.insert(collection, values));
                boolean published = false;
                Bitmap bitmap = Bitmap.createBitmap(200, 160, Bitmap.Config.ARGB_8888);
                try {
                    bitmap.eraseColor(Color.rgb(25 * i, 110, 180));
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
            result.putString("stream", "Published six synthetic MediaStore images\n");
            finish(Activity.RESULT_OK, result);
        } catch (Exception error) {
            result.putString("stream", "Media fixture failed: " + error);
            finish(Activity.RESULT_CANCELED, result);
        }
    }
}
