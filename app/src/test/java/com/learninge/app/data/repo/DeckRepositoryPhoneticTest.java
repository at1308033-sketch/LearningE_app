package com.learninge.app.data.repo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

public class DeckRepositoryPhoneticTest {

    @Test
    public void lookup_prefersLocalDbBeforeAssetDictionary() {
        AssetPhoneticDataSource assetSource = assetFromString("mother\t/ˈmʌðər/\nhello\t/həˈloʊ/\n");
        AtomicInteger localCalls = new AtomicInteger();
        DeckRepository repo = new DeckRepository(term -> {
            localCalls.incrementAndGet();
            return "mother".equals(term) ? "/ˈmʌðər-local/" : null;
        }, assetSource);

        assertEquals("/ˈmʌðər-local/", repo.findEnglishPhonetic("  Mother  "));
        assertEquals(1, localCalls.get());
        // Chưa từng đọc asset nếu tìm thấy ngay ở DB cục bộ? Asset chỉ dùng fallback khi DB cục bộ không có.
        assertEquals("/həˈloʊ/", repo.findEnglishPhonetic("HELLO"));
    }

    @Test
    public void lookup_fallsBackToAssetDictionaryWhenLocalDbMissingOrFails() {
        AssetPhoneticDataSource assetSource = assetFromString(
                "bad-line-without-tab\n"
                        + "\t/empty/\n"
                        + "empty-ipa\t\n"
                        + "serendipity\t/ˌsɛɹənˈdɪpəti/\n");

        DeckRepository missingLocalRepo = new DeckRepository(term -> null, assetSource);
        assertEquals("/ˌsɛɹənˈdɪpəti/", missingLocalRepo.findEnglishPhonetic("Serendipity"));

        DeckRepository failingLocalRepo = new DeckRepository(term -> {
            throw new IllegalStateException("DB unavailable");
        }, assetSource);
        assertEquals("/ˌsɛɹənˈdɪpəti/", failingLocalRepo.findEnglishPhonetic("serendipity"));
    }

    @Test
    public void lookup_returnsNullWhenNotFoundAnywhereOrBlank() {
        AssetPhoneticDataSource assetSource = assetFromString("cat\t/kæt/\n");
        DeckRepository repo = new DeckRepository(term -> null, assetSource);

        assertNull(repo.findEnglishPhonetic(null));
        assertNull(repo.findEnglishPhonetic("   "));
        assertNull(repo.findEnglishPhonetic("nonexistentwordxyz"));
    }

    @Test
    public void assetDictionaryFile_hasAbout50kValidEntriesAndResolvesCommonWords() {
        File csv = new File("src/main/assets/ipa_dict.csv");
        assertTrue("Expected assets/ipa_dict.csv at " + csv.getAbsolutePath(), csv.isFile());

        AssetPhoneticDataSource assetSource = new AssetPhoneticDataSource(() -> new FileInputStream(csv));
        int count = assetSource.size();
        assertTrue("Expected ~50,000 entries, got " + count, count >= 45_000 && count <= 55_000);

        String helloIpa = assetSource.find("hello");
        assertNotNull(helloIpa);
        assertFalse(helloIpa.isBlank());
        assertTrue(helloIpa.startsWith("/") && helloIpa.endsWith("/"));

        String computerIpa = assetSource.find("COMPUTER");
        assertNotNull(computerIpa);
        assertTrue(computerIpa.startsWith("/") && computerIpa.endsWith("/"));
    }

    private static AssetPhoneticDataSource assetFromString(String content) {
        return new AssetPhoneticDataSource(
                () -> new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
    }
}
