package com.zunari.pocketledger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Verifies the application ID, namespace, SDK configuration and manifest
 * settings required for the local-only {@code com.zunari.pocketledger} build.
 */
public class AppIdManifestTest {

    // Unit tests run with the app module as the working directory.
    private static final String BUILD_GRADLE = "build.gradle";
    private static final String MANIFEST = "src/main/AndroidManifest.xml";

    @Test
    public void applicationIdAndNamespaceAreComZunariPocketledger() throws IOException {
        String gradle = readFile(BUILD_GRADLE);
        assertTrue("namespace missing", contains(gradle, "namespace 'com.zunari.pocketledger'"));
        assertTrue("applicationId missing",
                contains(gradle, "applicationId \"com.zunari.pocketledger\""));
        assertTrue("debug applicationId suffix missing",
                contains(gradle, "applicationIdSuffix \".debug\""));
        assertEquals("26", firstGroup(gradle, "minSdk\\s+(\\d+)"));
        assertEquals("34", firstGroup(gradle, "targetSdk\\s+(\\d+)"));
        assertTrue("database version must be 3", com.zunari.pocketledger.utils.Constants.DB_VERSION == 3);
    }

    @Test
    public void manifestHasNetworkPermissionForNewsOnly() throws IOException {
        String manifest = readFile(MANIFEST);
        // INTERNET is required for user-enabled news feed fetching.
        assertTrue("INTERNET permission required for news",
                manifest.contains("android.permission.INTERNET"));
        // ACCESS_NETWORK_STATE is not required (ConnectivityManager#getActiveNetwork
        // works without it on modern Android).
        assertFalse("ACCESS_NETWORK_STATE permission must be removed",
                manifest.contains("android.permission.ACCESS_NETWORK_STATE"));
    }

    @Test
    public void manifestDeclaresCurrentPackageComponents() throws IOException {
        String manifest = readFile(MANIFEST);
        assertTrue("SplashActivity missing", manifest.contains(".activities.SplashActivity"));
        assertTrue("MainActivity missing", manifest.contains(".activities.MainActivity"));
        assertTrue("ArticleDetailActivity missing",
                manifest.contains(".activities.ArticleDetailActivity"));
        assertFalse("AuthActivity must be removed",
                manifest.contains(".activities.AuthActivity"));
        assertFalse("obsolete package name in manifest",
                manifest.contains("com.pocketledger"));
    }

    private static String readFile(String relative) throws IOException {
        return new String(Files.readAllBytes(Path.of(relative)), java.nio.charset.StandardCharsets.UTF_8);
    }

    private static boolean contains(String text, String snippet) {
        return text.contains(snippet);
    }

    private static String firstGroup(String text, String regex) {
        Matcher matcher = Pattern.compile(regex).matcher(text);
        assertTrue("pattern not found: " + regex, matcher.find());
        return matcher.group(1);
    }
}
