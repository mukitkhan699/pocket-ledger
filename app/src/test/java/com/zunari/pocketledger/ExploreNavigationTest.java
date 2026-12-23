package com.zunari.pocketledger;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Verifies the bottom navigation menu declares Explore as a primary destination
 * in its original position (between Transactions and Tools). Reads the menu XML
 * directly because unit tests run with the app module as the working directory.
 */
public class ExploreNavigationTest {

    private static final String MENU_XML = "src/main/res/menu/menu_bottom_nav.xml";

    @Test
    public void exploreIsBottomNavDestination() throws IOException {
        byte[] bytes = Files.readAllBytes(Path.of(MENU_XML));
        String xml = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        int transactions = xml.indexOf("android:id=\"@id/nav_transactions\"");
        int explore = xml.indexOf("android:id=\"@id/nav_explore\"");
        int tools = xml.indexOf("android:id=\"@id/nav_tools\"");
        assertTrue("nav_transactions must be declared", transactions >= 0);
        assertTrue("nav_explore must be declared", explore >= 0);
        assertTrue("nav_tools must be declared", tools >= 0);
        assertTrue("Explore must come after Transactions",
                transactions < explore);
        assertTrue("Tools must come after Explore", explore < tools);
        assertTrue("Explore must use the explore icon",
                xml.contains("android:id=\"@id/nav_explore\"")
                        && xml.contains("android:icon=\"@drawable/ic_nav_explore\""));
        assertTrue("Explore must use the explore label",
                xml.contains("android:title=\"@string/nav_explore\""));
    }
}
