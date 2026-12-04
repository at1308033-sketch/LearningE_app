package com.learninge.app.sync;

import com.learninge.app.core.ErrorCode;
import com.learninge.app.core.Result;

import java.util.function.Supplier;

/**
 * BR-077: tối đa một lượt đồng bộ chạy cùng lúc. Mọi đường vào (đồng bộ nền và đồng bộ trước khi
 * đăng xuất) dùng chung khoá này; lời gọi trùng chờ lượt đang chạy rồi dùng lại kết quả.
 */
final class SyncGate {
    private final Object lock = new Object();
    private boolean running;
    private boolean requestedAgain;
    private Result<Void> lastResult = Result.ok(null);

    /**
     * Giành quyền chạy nền. Trả {@code false} nếu đang có lượt chạy; khi đó yêu cầu được gộp vào lượt đó.
     */
    boolean tryStart() {
        synchronized (lock) {
            if (running) {
                requestedAgain = true;
                return false;
            }
            running = true;
            return true;
        }
    }

    /**
     * Ghi kết quả một lượt (đang giữ quyền chạy) và cho biết có phải lặp tiếp không.
     * Chỉ giữ khoá lại nếu lượt vừa rồi thành công và có yêu cầu mới.
     */
    boolean finishPass(Result<Void> result) {
        synchronized (lock) {
            lastResult = result;
            boolean repeat = requestedAgain && result.isOk();
            requestedAgain = false;
            running = repeat;
            if (!repeat) {
                lock.notifyAll();
            }
            return repeat;
        }
    }

    /**
     * Chạy một lượt ngay trên luồng hiện tại. Nếu lượt khác đang chạy thì chờ và trả lại kết quả của
     * lượt đó thay vì chạy chồng.
     */
    Result<Void> runExclusive(Supplier<Result<Void>> pass) {
        boolean waited = false;
        synchronized (lock) {
            while (running) {
                waited = true;
                try {
                    lock.wait();
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return Result.error(ErrorCode.IO);
                }
            }
            // Đã chờ lượt khác: dùng lại kết quả của lượt đó thay vì chạy lượt mới.
            if (waited) {
                return lastResult;
            }
            running = true;
        }
        try {
            while (true) {
                Result<Void> result;
                try {
                    result = pass.get();
                } catch (RuntimeException failed) {
                    result = Result.error(ErrorCode.DB, failed.getMessage());
                }
                if (!finishPass(result)) {
                    return result;
                }
            }
        } catch (RuntimeException unexpected) {
            release();
            throw unexpected;
        }
    }

    /** Nhả khoá khi luồng chạy gặp lỗi ngoài dự kiến, để lần sau không bị kẹt. */
    void release() {
        synchronized (lock) {
            running = false;
            requestedAgain = false;
            lock.notifyAll();
        }
    }
}
