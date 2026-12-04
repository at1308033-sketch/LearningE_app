package com.learninge.app.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.learninge.app.core.Result;

import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** BR-077: chỉ một lượt đồng bộ chạy cùng lúc; các yêu cầu trùng được gộp. */
public class SyncGateTest {

    @Test
    public void runExclusive_concurrentCalls_runOnlyOnePass() throws Exception {
        SyncGate gate = new SyncGate();
        AtomicInteger calls = new AtomicInteger();
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Result<Void> expected = Result.ok(null);

        Thread first = new Thread(() -> {
            gate.runExclusive(() -> {
                calls.incrementAndGet();
                entered.countDown();
                try {
                    release.await(2, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return expected;
            });
        });
        first.start();
        assertTrue(entered.await(2, TimeUnit.SECONDS));

        AtomicInteger secondCalls = new AtomicInteger();
        AtomicInteger observed = new AtomicInteger();
        CountDownLatch aboutToCall = new CountDownLatch(1);
        Thread second = new Thread(() -> {
            aboutToCall.countDown();
            Result<Void> result = gate.runExclusive(() -> {
                secondCalls.incrementAndGet();
                return Result.error(com.learninge.app.core.ErrorCode.IO);
            });
            observed.set(result.isOk() ? 1 : 0);
        });
        second.start();
        assertTrue(aboutToCall.await(2, TimeUnit.SECONDS));
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (second.getState() != Thread.State.WAITING && System.nanoTime() < deadline) {
            Thread.yield();
        }
        assertEquals("lời gọi thứ hai phải đang chờ khoá", Thread.State.WAITING, second.getState());
        release.countDown();
        first.join(2000);
        second.join(2000);

        assertFalse(first.isAlive());
        assertFalse(second.isAlive());
        assertEquals(1, calls.get());
        assertEquals(0, secondCalls.get());
        assertEquals("lời gọi trùng dùng lại kết quả lượt đầu", 1, observed.get());
    }

    @Test
    public void tryStart_whileRunning_mergesRepeatedRequestsIntoOnePass() {
        SyncGate gate = new SyncGate();
        assertTrue(gate.tryStart());
        assertFalse("yêu cầu trong lúc chạy được gộp", gate.tryStart());
        assertFalse("yêu cầu thứ hai vẫn chỉ gộp", gate.tryStart());

        assertFalse(gate.finishPass(Result.error(com.learninge.app.core.ErrorCode.IO)));
        assertFalse("lỗi thì dừng, không lặp lại", gate.tryStart() && gate.finishPass(Result.ok(null)));
    }

    @Test
    public void release_unblocksWaitingCaller() throws Exception {
        SyncGate gate = new SyncGate();
        assertTrue(gate.tryStart());
        CountDownLatch done = new CountDownLatch(1);
        Thread waiting = new Thread(() -> {
            gate.runExclusive(() -> Result.ok(null));
            done.countDown();
        });
        waiting.start();
        gate.release();
        assertTrue(done.await(2, TimeUnit.SECONDS));
    }
}
