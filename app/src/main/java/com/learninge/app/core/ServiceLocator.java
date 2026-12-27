package com.learninge.app.core;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.VisibleForTesting;

import com.learninge.app.data.db.AppDatabase;
import com.learninge.app.data.db.SeedLoader;
import com.learninge.app.data.io.SafFiles;
import com.learninge.app.data.remote.AuthRemote;
import com.learninge.app.data.remote.ContentRemote;
import com.learninge.app.data.remote.GrpcClient;
import com.learninge.app.data.remote.LeaderboardRemote;
import com.learninge.app.data.remote.NetworkMonitor;
import com.learninge.app.data.remote.ServerConfig;
import com.learninge.app.data.remote.SyncRemote;
import com.learninge.app.data.remote.TokenStore;
import com.learninge.app.data.repo.AccountRepository;
import com.learninge.app.data.repo.AssetPhoneticDataSource;
import com.learninge.app.data.repo.ContentRepository;
import com.learninge.app.data.repo.DeckRepository;
import com.learninge.app.data.repo.ExamRepository;
import com.learninge.app.data.repo.ProgressRepository;
import com.learninge.app.data.repo.StudyRepository;
import com.learninge.app.data.repo.SyncRepository;
import com.learninge.app.domain.AuthService;
import com.learninge.app.domain.ContentService;
import com.learninge.app.domain.DeckEditor;
import com.learninge.app.domain.DeckService;
import com.learninge.app.domain.ExamService;
import com.learninge.app.domain.ImportExportService;
import com.learninge.app.domain.LanguageRegistry;
import com.learninge.app.domain.LeaderboardService;
import com.learninge.app.domain.ProgressService;
import com.learninge.app.domain.StatisticsService;
import com.learninge.app.domain.StudyService;
import com.learninge.app.domain.XpService;
import com.learninge.app.sync.SyncManager;
import com.learninge.app.sync.SyncScheduler;
import com.learninge.app.sync.SyncWork;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Nơi duy nhất tạo đối tượng dùng chung. Mọi thứ được tạo một lần khi ứng dụng khởi động.
 */
public final class ServiceLocator {
    private final Context context;
    private final AppExecutors executors = new AppExecutors();
    private final Clock fixedClock;
    private final SessionStore sessionStore;
    private final AppDatabase database;
    private final LanguageRegistry languages;
    private final TokenStore tokenStore;
    private final NetworkMonitor networkMonitor;
    private final SessionEvents sessionEvents = new SessionEvents();
    private final SyncRepository syncRepository;
    private final SyncManager syncManager;
    private final SyncScheduler syncScheduler;
    private final SyncWork syncWork;
    private final AssetPhoneticDataSource assetPhonetics;
    private GrpcClient grpcClient;

    public ServiceLocator(Context context) {
        this(context, AppDatabase.create(context), null);
        syncScheduler.start();
    }

    private ServiceLocator(Context context, AppDatabase database, Clock fixedClock) {
        this.context = context.getApplicationContext();
        this.fixedClock = fixedClock;
        sessionStore = new SessionStore(context);
        // Chỉ mở tệp CSDL ở lần truy vấn đầu tiên, trên luồng nền.
        this.database = database;
        assetPhonetics = new AssetPhoneticDataSource(this.context);
        languages = new LanguageRegistry(database.languageDao());
        tokenStore = new TokenStore(context);
        networkMonitor = new NetworkMonitor(context);
        syncRepository = new SyncRepository(database);
        syncManager = new SyncManager(() -> new SyncRemote(grpcClient()), syncRepository, sessionStore, executors,
                clock());
        syncWork = new SyncWork(context);
        syncScheduler = new SyncScheduler(syncManager, syncRepository, sessionStore, networkMonitor, executors,
                () -> contentService().update(), syncWork);
    }

    /**
     * Dùng cho test: CSDL trong bộ nhớ, giờ cố định, không tự đồng bộ khi có mạng.
     */
    @VisibleForTesting
    public static ServiceLocator inMemory(Context context, Clock clock) {
        return new ServiceLocator(context, AppDatabase.inMemory(context), clock);
    }

    public AppExecutors executors() {
        return executors;
    }

    /**
     * Giờ của máy; đổi múi giờ khi app đang chạy thì ngày học theo múi giờ mới.
     */
    public Clock clock() {
        return fixedClock != null ? fixedClock : Clock.system(ZoneId.systemDefault());
    }

    public SessionStore sessionStore() {
        return sessionStore;
    }

    public AppDatabase database() {
        return database;
    }

    public TokenStore tokenStore() {
        return tokenStore;
    }

    public SyncRepository syncRepository() {
        return syncRepository;
    }

    public SyncManager syncManager() {
        return syncManager;
    }

    public SyncWork syncWork() {
        return syncWork;
    }

    public SyncScheduler syncScheduler() {
        return syncScheduler;
    }

    public SessionEvents sessionEvents() {
        return sessionEvents;
    }

    public NetworkMonitor networkMonitor() {
        return networkMonitor;
    }

    /**
     * Tạo ở lần gọi mạng đầu tiên; gọi trên luồng {@code io}.
     */
    public synchronized GrpcClient grpcClient() {
        if (grpcClient == null) {
            grpcClient = new GrpcClient(ServerConfig.load(context), tokenStore, networkMonitor, executors.io());
            grpcClient.setSessionListener(reason -> {
                authService().endSession(reason);
                sessionEvents.publish(reason);
            });
            grpcClient.setUnverifiedListener(() -> {
                // Không đăng xuất: chỉ ghi nhận rồi đưa người dùng tới màn nhập mã.
                if (sessionStore.isSignedIn() && sessionStore.isEmailVerified()) {
                    sessionStore.setEmailVerified(false);
                }
                sessionEvents.publishUnverified();
            });
        }
        return grpcClient;
    }

    public AccountRepository accountRepository() {
        return new AccountRepository(database);
    }

    public AuthService authService() {
        return new AuthService(() -> new AuthRemote(grpcClient(), Build.MODEL), new AccountRepository(database),
                tokenStore, sessionStore, executors, clock());
    }

    public DeckService deckService() {
        return new DeckService(database.deckDao(), database.wordDao(), database.settingsDao(),
                database.favoriteDao(), languages, sessionStore, clock());
    }

    public AssetPhoneticDataSource assetPhonetics() {
        return assetPhonetics;
    }

    public DeckRepository deckRepository() {
        return new DeckRepository(database, assetPhonetics);
    }

    public DeckEditor deckEditor() {
        return new DeckEditor(database.deckDao(), database.wordDao(), new DeckRepository(database),
                deckService(), sessionStore, clock());
    }

    public LanguageRegistry languages() {
        return languages;
    }

    public ProgressService progressService() {
        return new ProgressService(new ProgressRepository(database), database.cardProgressDao(),
                database.deckDao(), database.settingsDao(), database.userDao(), sessionStore, clock());
    }

    public StatisticsService statisticsService() {
        return new StatisticsService(database.statisticsDao(), database.cardProgressDao(),
                new ProgressRepository(database), deckService(), sessionStore, clock());
    }

    public StudyService studyService() {
        return new StudyService(database.wordDao(), database.cardProgressDao(), new StudyRepository(database),
                database.quizAttemptDao(), database.statisticsDao(), database.userDao(), deckService(),
                progressService(), xpService(), sessionStore, clock());
    }

    public XpService xpService() {
        return new XpService(database.xpDao(), sessionStore, clock());
    }

    public LeaderboardService leaderboardService() {
        return new LeaderboardService(() -> new LeaderboardRemote(grpcClient()), database.leaderboardCacheDao(),
                sessionStore, executors, clock());
    }

    public ExamService examService() {
        return new ExamService(database.examDao(), new ExamRepository(database), progressService(), xpService(),
                sessionStore, clock());
    }

    public ImportExportService importExportService() {
        return new ImportExportService(new SafFiles(context), database.deckDao(), database.wordDao(),
                new DeckRepository(database), deckService(), sessionStore, executors, clock());
    }

    public ContentService contentService() {
        return new ContentService(() -> new ContentRemote(grpcClient()), new ContentRepository(database, clock()),
                executors);
    }

    /**
     * Đổi mỗi lần cài hoặc cập nhật APK, nên seed chỉ được đọc lại khi có thể đã thay đổi.
     */
    public String installStamp() {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return String.valueOf(info.lastUpdateTime);
        } catch (PackageManager.NameNotFoundException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /**
     * Gọi trên luồng {@code dbWrite}.
     */
    public SeedLoader seedLoader() {
        return new SeedLoader(context, database, clock());
    }
}
