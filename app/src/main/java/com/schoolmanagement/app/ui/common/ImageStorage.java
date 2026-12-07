package com.schoolmanagement.app.ui.common;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import com.schoolmanagement.app.R;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

public final class ImageStorage {
    public static final int MAX_BASE64_CHARS = 450_000;
    private static final int MAX_IMAGE_BYTES = 337_500;
    private static final int MAX_DIMENSION = 512;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private ImageStorage() { }

    public interface Callback {
        void onSuccess(String base64);
        void onFailure(Exception error);
    }

    public static void encodeImageAsync(Context context, Uri uri, Callback callback) {
        Context appContext = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                String encoded = encodeImage(appContext, uri);
                MAIN_HANDLER.post(() -> callback.onSuccess(encoded));
            } catch (IOException | IllegalArgumentException | SecurityException error) {
                MAIN_HANDLER.post(() -> callback.onFailure(error));
            }
        });
    }

    public static void showImage(ImageView imageView, String base64, int fallbackResource) {
        Bitmap bitmap = decodeImage(base64);
        if (bitmap == null) {
            imageView.setImageResource(fallbackResource);
        } else {
            imageView.clearColorFilter();
            imageView.setImageBitmap(bitmap);
        }
        imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
    }

    public static Task<Void> syncMembershipProfileImage(
            FirebaseFirestore db, String studentId, String profileImageBase64) {
        return db.collection("class_members").whereEqualTo("studentId", studentId).get()
                .continueWithTask(task -> {
                    if (!task.isSuccessful()) {
                        Exception error = task.getException();
                        return Tasks.forException(error == null
                                ? new IllegalStateException("Could not load class memberships")
                                : error);
                    }
                    QuerySnapshot memberships = task.getResult();
                    WriteBatch batch = db.batch();
                    int updates = 0;
                    for (com.google.firebase.firestore.DocumentSnapshot membership
                            : memberships.getDocuments()) {
                        if (!profileImageBase64.equals(
                                membership.getString("studentProfileImageBase64"))) {
                            batch.update(membership.getReference(),
                                    "studentProfileImageBase64", profileImageBase64);
                            updates++;
                        }
                    }
                    return updates == 0 ? Tasks.forResult(null) : batch.commit();
                });
    }

    public static void setCardImage(TextView card, String base64, int fallbackResource) {
        Context context = card.getContext();
        Bitmap bitmap = decodeImage(base64);
        Drawable drawable;
        if (bitmap == null) {
            drawable = ContextCompat.getDrawable(context, fallbackResource);
            if (drawable != null) {
                drawable = drawable.mutate();
                drawable.setTint(ContextCompat.getColor(context, R.color.primary));
            }
        } else {
            drawable = new BitmapDrawable(context.getResources(), bitmap);
        }
        if (drawable != null) {
            int size = Math.round(48 * context.getResources().getDisplayMetrics().density);
            drawable.setBounds(0, 0, size, size);
            card.setCompoundDrawablePadding(Math.round(
                    14 * context.getResources().getDisplayMetrics().density));
            card.setCompoundDrawablesRelative(drawable, null, null, null);
        }
    }

    private static String encodeImage(Context context, Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IOException("Could not open the selected image");
            BitmapFactory.decodeStream(input, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("The selected file is not a supported image");
        }

        int sampleSize = 1;
        while (Math.max(bounds.outWidth / sampleSize, bounds.outHeight / sampleSize)
                > MAX_DIMENSION * 2) {
            sampleSize *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize;
        Bitmap bitmap;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) throw new IOException("Could not open the selected image");
            bitmap = BitmapFactory.decodeStream(input, null, options);
        }
        if (bitmap == null) throw new IOException("Could not decode the selected image");

        try {
            while (true) {
                Bitmap resized = resize(bitmap, MAX_DIMENSION);
                if (resized != bitmap) {
                    bitmap.recycle();
                    bitmap = resized;
                }
                for (int quality = 85; quality >= 45; quality -= 10) {
                    ByteArrayOutputStream output = new ByteArrayOutputStream();
                    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                        throw new IOException("Could not compress the selected image");
                    }
                    byte[] bytes = output.toByteArray();
                    if (bytes.length <= MAX_IMAGE_BYTES) {
                        String base64 = Base64.encodeToString(bytes, Base64.NO_WRAP);
                        if (base64.length() <= MAX_BASE64_CHARS) return base64;
                    }
                }
                if (bitmap.getWidth() == 1 && bitmap.getHeight() == 1) {
                    throw new IOException("The selected image is too large to store");
                }
                Bitmap smaller = Bitmap.createScaledBitmap(bitmap,
                        Math.max(1, bitmap.getWidth() * 3 / 4),
                        Math.max(1, bitmap.getHeight() * 3 / 4), true);
                if (smaller != bitmap) {
                    bitmap.recycle();
                    bitmap = smaller;
                }
            }
        } finally {
            if (!bitmap.isRecycled()) bitmap.recycle();
        }
    }

    private static Bitmap resize(Bitmap bitmap, int maxDimension) {
        int largest = Math.max(bitmap.getWidth(), bitmap.getHeight());
        if (largest <= maxDimension) return bitmap;
        float ratio = (float) maxDimension / largest;
        return Bitmap.createScaledBitmap(bitmap,
                Math.max(1, Math.round(bitmap.getWidth() * ratio)),
                Math.max(1, Math.round(bitmap.getHeight() * ratio)), true);
    }

    private static Bitmap decodeImage(String base64) {
        if (base64 == null || base64.isEmpty() || base64.length() > MAX_BASE64_CHARS) {
            return null;
        }
        String value = base64.startsWith("data:image/") && base64.contains(",")
                ? base64.substring(base64.indexOf(',') + 1) : base64;
        try {
            byte[] bytes = Base64.decode(value, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
        } catch (IllegalArgumentException error) {
            return null;
        }
    }
}
