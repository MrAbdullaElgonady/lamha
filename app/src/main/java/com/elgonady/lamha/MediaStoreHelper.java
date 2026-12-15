package com.elgonady.lamha;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** الحفظ في استوديو الصور والقراءة من ألبوم «لمحة». */
public final class MediaStoreHelper {

    public static class Shot {
        public final long id;
        public final Uri uri;
        public final long dateAdded;

        Shot(long id, Uri uri, long dateAdded) {
            this.id = id;
            this.uri = uri;
            this.dateAdded = dateAdded;
        }
    }

    private MediaStoreHelper() {
    }

    /** يحفظ صورة في استوديو الصور جوه ألبوم «لمحة». بيرجع الـUri أو null. */
    public static Uri saveImage(Context context, Bitmap bitmap, Prefs prefs) {
        String name = "LAMHA_" + new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date()) + ".jpg";
        String base = prefs.isDcim() ? Environment.DIRECTORY_DCIM : Environment.DIRECTORY_PICTURES;
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            values.put(MediaStore.Images.Media.DATE_TAKEN, System.currentTimeMillis());

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH, base + "/" + Prefs.ALBUM);
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(base), Prefs.ALBUM);
                if (!dir.exists() && !dir.mkdirs()) {
                    return null;
                }
                values.put(MediaStore.Images.Media.DATA, new File(dir, name).getAbsolutePath());
            }

            ContentResolver resolver = context.getContentResolver();
            Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                return null;
            }
            OutputStream out = resolver.openOutputStream(uri);
            if (out == null) {
                return null;
            }
            boolean ok;
            try {
                ok = bitmap.compress(Bitmap.CompressFormat.JPEG, prefs.getQuality(), out);
                out.flush();
            } finally {
                out.close();
            }
            if (!ok) {
                resolver.delete(uri, null, null);
                return null;
            }
            return uri;
        } catch (Exception e) {
            return null;
        }
    }

    /** كل صور ألبوم «لمحة»، الأحدث الأول. */
    public static List<Shot> queryAlbum(Context context) {
        List<Shot> shots = new ArrayList<>();
        try {
            Uri collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
            String[] projection = {
                    MediaStore.Images.Media._ID,
                    MediaStore.Images.Media.DATE_ADDED
            };
            String selection = MediaStore.Images.Media.BUCKET_DISPLAY_NAME + "=?";
            String[] args = new String[]{Prefs.ALBUM};
            String order = MediaStore.Images.Media.DATE_ADDED + " DESC";

            android.database.Cursor cursor = context.getContentResolver()
                    .query(collection, projection, selection, args, order);
            if (cursor != null) {
                int idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID);
                int dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED);
                while (cursor.moveToNext()) {
                    long id = cursor.getLong(idCol);
                    Uri uri = Uri.withAppendedPath(collection, String.valueOf(id));
                    shots.add(new Shot(id, uri, cursor.getLong(dateCol)));
                }
                cursor.close();
            }
        } catch (Exception ignored) {
        }
        return shots;
    }

    /** يفك الصورة بمقاس مصغّر للعرض في الشبكة. */
    public static Bitmap decode(Context context, Uri uri, int maxSize) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            InputStream in = context.getContentResolver().openInputStream(uri);
            if (in == null) {
                return null;
            }
            BitmapFactory.decodeStream(in, null, bounds);
            in.close();

            int sample = 1;
            int longest = Math.max(bounds.outWidth, bounds.outHeight);
            while (longest / sample > maxSize) {
                sample *= 2;
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            InputStream in2 = context.getContentResolver().openInputStream(uri);
            if (in2 == null) {
                return null;
            }
            Bitmap bitmap = BitmapFactory.decodeStream(in2, null, opts);
            in2.close();
            return bitmap;
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean delete(Context context, Uri uri) {
        try {
            return context.getContentResolver().delete(uri, null, null) > 0;
        } catch (Exception e) {
            return false;
        }
    }

    public static Intent shareIntent(Uri uri) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("image/jpeg");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return Intent.createChooser(intent, "مشاركة الصورة");
    }

    /** حفظ احتياطي على التخزين القديم (أندرويد ٩ وأقدم) — ملف مباشر لو MediaStore فشل. */
    public static boolean saveToAppStorage(Context context, Bitmap bitmap, Prefs prefs) {
        try {
            File dir = new File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), Prefs.ALBUM);
            if (!dir.exists() && !dir.mkdirs()) {
                return false;
            }
            String name = "LAMHA_" + new SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(new Date()) + ".jpg";
            File file = new File(dir, name);
            FileOutputStream out = new FileOutputStream(file);
            try {
                bitmap.compress(Bitmap.CompressFormat.JPEG, prefs.getQuality(), out);
            } finally {
                out.close();
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
