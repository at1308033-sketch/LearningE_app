package com.learninge.app.sync;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.work.ListenableWorker;
import androidx.work.NetworkType;
import androidx.work.WorkInfo;
import androidx.work.WorkManager;
import androidx.work.testing.TestListenableWorkerBuilder;
import androidx.work.testing.WorkManagerTestInitHelper;

import com.learninge.app.LearningEApp;
import com.learninge.app.core.ErrorCode;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

@RunWith(AndroidJUnit4.class)
public class SyncWorkTest {
    private Context context;
    private SyncWork work;

    @Before
    public void open() {
        context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        WorkManagerTestInitHelper.initializeTestWorkManager(context);
        work = new SyncWork(context);
    }

    @Test
    public void enqueuedTwice_isOneWorkWaitingForNetwork() throws Exception {
        work.enqueuePending();
        work.enqueuePending();
        WorkInfo info = only(SyncWork.PENDING);
        assertEquals(WorkInfo.State.ENQUEUED, info.getState());
        assertEquals(NetworkType.CONNECTED, info.getConstraints().getRequiredNetworkType());
    }

    @Test
    public void periodic_isKeptUntilCancelled() throws Exception {
        work.ensurePeriodic();
        WorkInfo first = only(SyncWork.PERIODIC);
        work.ensurePeriodic();
        assertEquals(first.getId(), only(SyncWork.PERIODIC).getId());
        work.cancelPeriodic();
        assertEquals(WorkInfo.State.CANCELLED, only(SyncWork.PERIODIC).getState());
    }

    @Test
    public void worker_withoutSession_endsAndStopsSchedule() throws Exception {
        LearningEApp.services(context).sessionStore().signOut();
        work.ensurePeriodic();
        SyncWorker worker = TestListenableWorkerBuilder.from(context, SyncWorker.class).build();
        assertEquals(ListenableWorker.Result.success(), worker.startWork().get());
        assertEquals(WorkInfo.State.CANCELLED, only(SyncWork.PERIODIC).getState());
    }

    @Test
    public void onlyTemporaryErrors_areRetried() {
        assertTrue(SyncWorker.isTemporary(ErrorCode.SERVER_UNAVAILABLE));
        assertTrue(SyncWorker.isTemporary(ErrorCode.NETWORK_OFFLINE));
        assertFalse(SyncWorker.isTemporary(ErrorCode.UNAUTHENTICATED));
        assertFalse(SyncWorker.isTemporary(ErrorCode.UPGRADE_REQUIRED));
    }

    private WorkInfo only(String name) throws Exception {
        List<WorkInfo> infos = WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get();
        assertEquals(1, infos.size());
        return infos.get(0);
    }
}
