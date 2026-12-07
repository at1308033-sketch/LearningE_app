package com.learninge.app.data.io;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;

import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.Result;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * Đọc/ghi tệp người dùng chọn qua Storage Access Framework. Gọi trên luồng {@code io}.
 */
public final class SafFiles {
    private static final int BUFFER = 8192;

    private final Context context;

    public SafFiles(Context context) {
        this.context = context.getApplicationContext();
    }

    /**
     * Nội dung UTF-8 của tệp; không đọc quá {@code maxBytes} byte.
     */
    public Result<String> readText(Uri uri, int maxBytes) {
        try (InputStream in = resolver().openInputStream(uri)) {
            if (in == null) {
                return Result.error(ErrorCode.IO);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[BUFFER];
            for (int n = in.read(buffer); n > 0; n = in.read(buffer)) {
                out.write(buffer, 0, n);
                if (out.size() > maxBytes) {
                    return Result.error(ErrorCode.FILE_TOO_LARGE);
                }
            }
            return Result.ok(decode(out.toByteArray()));
        } catch (CharacterCodingException notUtf8) {
            return Result.error(ErrorCode.FILE_FORMAT, "tệp không phải UTF-8");
        } catch (IOException | RuntimeException failed) {
            // Một số trình quản lý tệp ném lỗi runtime (quyền, URI hết hạn): báo lỗi thay vì làm văng app.
            return Result.error(ErrorCode.IO, failed.getMessage());
        }
    }

    // Excel "Unicode Text" và Quizlet trên Windows lưu UTF-16 có BOM; còn lại phải là UTF-8.
    private static String decode(byte[] bytes) throws CharacterCodingException {
        boolean isUtf16Le = bytes.length >= 2 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xFE;
        boolean isUtf16Be = bytes.length >= 2 && (bytes[0] & 0xFF) == 0xFE && (bytes[1] & 0xFF) == 0xFF;
        if (isUtf16Le || isUtf16Be) {
            return new String(bytes, 2, bytes.length - 2,
                    isUtf16Le ? StandardCharsets.UTF_16LE : StandardCharsets.UTF_16BE);
        }
        return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
    }

    /**
     * Ghi tệp vừa tạo; lỗi giữa chừng thì xóa để không còn tệp dở dang.
     */
    public Result<Void> writeText(Uri uri, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        try {
            return write(uri, "wt", bytes);
        } catch (IllegalArgumentException | UnsupportedOperationException | IOException noTruncate) {
            // Google Drive và vài trình quản lý tệp không hỗ trợ chế độ "wt"; tệp vừa tạo còn trống nên "w" đủ.
            try {
                return write(uri, "w", bytes);
            } catch (IOException | RuntimeException failed) {
                deleteQuietly(uri);
                return Result.error(ErrorCode.IO, failed.getMessage());
            }
        } catch (RuntimeException failed) {
            deleteQuietly(uri);
            return Result.error(ErrorCode.IO, failed.getMessage());
        }
    }

    private Result<Void> write(Uri uri, String mode, byte[] bytes) throws IOException {
        try (OutputStream out = resolver().openOutputStream(uri, mode)) {
            if (out == null) {
                return Result.error(ErrorCode.IO);
            }
            out.write(bytes);
            return Result.ok(null);
        }
    }

    public String displayName(Uri uri) {
        try (Cursor cursor = resolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) {
                return cursor.getString(0);
            }
        } catch (RuntimeException noName) {
            // Trình quản lý tệp không trả tên: dùng đoạn cuối của URI.
        }
        String last = uri.getLastPathSegment();
        return last == null ? "" : last;
    }

    private void deleteQuietly(Uri uri) {
        try {
            DocumentsContract.deleteDocument(resolver(), uri);
        } catch (IOException | RuntimeException cannotDelete) {
            // Nơi lưu không cho xóa: người dùng vẫn thấy thông báo lỗi xuất tệp.
            android.util.Log.w("SafFiles", "cannot delete partial file: " + cannotDelete.getClass().getSimpleName());
        }
    }

    private ContentResolver resolver() {
        return context.getContentResolver();
    }
}
