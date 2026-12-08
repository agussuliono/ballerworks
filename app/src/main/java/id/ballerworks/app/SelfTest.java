package id.ballerworks.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class SelfTest {
    public static String run(Context ctx) {
        StringBuilder out = new StringBuilder(); out.append("{"); boolean first = true;
        try {
            Bitmap bmp = Bitmap.createBitmap(4, 2, Bitmap.Config.ARGB_8888); bmp.eraseColor(Color.RED);
            File exifFile = new File(ctx.getCacheDir(), "selftest-exif.jpg");
            try (FileOutputStream fos = new FileOutputStream(exifFile)) { bmp.compress(Bitmap.CompressFormat.JPEG, 95, fos); }
            ExifInterface exif = new ExifInterface(exifFile.getAbsolutePath());
            exif.setAttribute(ExifInterface.TAG_ORIENTATION, String.valueOf(ExifInterface.ORIENTATION_ROTATE_90)); exif.saveAttributes();
            int ori = new ExifInterface(exifFile.getAbsolutePath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            Matrix m = new Matrix(); if (ori == ExifInterface.ORIENTATION_ROTATE_90) m.postRotate(90);
            Bitmap rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), m, true);
            out.append("\"exifRotation\":").append(ori == ExifInterface.ORIENTATION_ROTATE_90 && rotated.getWidth() == 2 && rotated.getHeight() == 4); first = false;
            rotated.recycle(); bmp.recycle();
        } catch (Exception e) { out.append("\"exifRotation\":false"); first = false; }
        try {
            Bitmap bmp = Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888); bmp.eraseColor(Color.CYAN);
            File dir = new File(ctx.getCacheDir(), "shared"); if (!dir.exists()) dir.mkdirs();
            File f = new File(dir, "selftest.jpg");
            try (FileOutputStream fos = new FileOutputStream(f)) { bmp.compress(Bitmap.CompressFormat.JPEG, 95, fos); } bmp.recycle();
            Uri uri = new Uri.Builder().scheme("content").authority("id.ballerworks.app.share").appendPath("shared").appendPath("selftest.jpg").build();
            boolean ok = false;
            try (Cursor c = ctx.getContentResolver().query(uri, null, null, null, null)) { if (c != null && c.moveToFirst()) { int wi = c.getColumnIndex(MediaStore.MediaColumns.WIDTH); int hi = c.getColumnIndex(MediaStore.MediaColumns.HEIGHT); ok = wi >= 0 && hi >= 0 && c.getInt(wi) == 8 && c.getInt(hi) == 6; } }
            if (!first) out.append(","); out.append("\"shareProvider\":").append(ok); first = false;
        } catch (Exception e) { if (!first) out.append(","); out.append("\"shareProvider\":false"); first = false; }
        try {
            Bitmap bmp = Bitmap.createBitmap(8, 6, Bitmap.Config.ARGB_8888); bmp.eraseColor(Color.GREEN);
            ByteArrayOutputStream baos = new ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.JPEG, 95, baos); bmp.recycle();
            byte[] bytes = baos.toByteArray(); boolean ok = false;
            ContentValues values = new ContentValues(); values.put(MediaStore.Images.Media.DISPLAY_NAME, "ballerworks-selftest.jpg"); values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg"); values.put(MediaStore.Images.Media.WIDTH, 8); values.put(MediaStore.Images.Media.HEIGHT, 6); values.put(MediaStore.Images.Media.SIZE, bytes.length);
            if (Build.VERSION.SDK_INT >= 29) { values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/BallerWorks"); values.put(MediaStore.Images.Media.IS_PENDING, 1); }
            Uri uri = ctx.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri != null) { try (OutputStream os = ctx.getContentResolver().openOutputStream(uri)) { if (os != null) os.write(bytes); } if (Build.VERSION.SDK_INT >= 29) { values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0); ctx.getContentResolver().update(uri, values, null, null); } try (Cursor c = ctx.getContentResolver().query(uri, new String[]{MediaStore.Images.Media.WIDTH, MediaStore.Images.Media.HEIGHT}, null, null, null)) { if (c != null && c.moveToFirst()) ok = c.getInt(0) == 8 && c.getInt(1) == 6; } ctx.getContentResolver().delete(uri, null, null); }
            if (!first) out.append(","); out.append("\"downloadReadback\":").append(ok); first = false;
        } catch (Exception e) { if (!first) out.append(","); out.append("\"downloadReadback\":false"); first = false; }
        try { Bitmap bad = BitmapFactory.decodeByteArray(new byte[]{0,0,0,24,102,116,121,112,104,101,105,99}, 0, 12); if (!first) out.append(","); out.append("\"decodeFailureHandled\":").append(bad == null); first = false; if (bad != null) bad.recycle(); } catch (Exception e) { if (!first) out.append(","); out.append("\"decodeFailureHandled\":true"); first = false; }
        if (!first) out.append(",");
        boolean wa = false; try { ctx.getPackageManager().getPackageInfo("com.whatsapp", 0); wa = true; } catch (Exception e) { try { ctx.getPackageManager().getPackageInfo("com.whatsapp.w4b", 0); wa = true; } catch (Exception ignored) { } }
        out.append("\"whatsappInstalled\":").append(wa);
        out.append(",\"device\":\"").append(Build.MODEL.replace("\"", "")).append("\"");
        out.append(",\"android\":\"").append(Build.VERSION.RELEASE).append("\"");
        out.append("}"); return out.toString();
    }
    public static boolean save(Context ctx, String json) { return true; }
}
