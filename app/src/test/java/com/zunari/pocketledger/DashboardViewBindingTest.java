package com.zunari.pocketledger;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Guards DashboardFragment view binding against XML/Java type mismatches and
 * verifies the Phase 8C loading overlay remains wired to its layout views.
 */
public class DashboardViewBindingTest {

    private static final String FRAGMENT_JAVA =
            "src/main/java/com/zunari/pocketledger/fragments/DashboardFragment.java";
    private static final String LAYOUT_XML =
            "src/main/res/layout/fragment_dashboard.xml";

    @Test
    public void savingsProgressFieldMatchesXmlViewType() throws IOException {
        String java = read(FRAGMENT_JAVA);
        String xml = read(LAYOUT_XML);

        int idIndex = xml.indexOf("android:id=\"@+id/savingsProgress\"");
        assertTrue("savingsProgress must exist in fragment_dashboard.xml", idIndex >= 0);
        int tagStart = xml.lastIndexOf('<', idIndex);
        int tagNameEnd = tagStart + 1;
        while (tagNameEnd < xml.length()
                && !Character.isWhitespace(xml.charAt(tagNameEnd))
                && xml.charAt(tagNameEnd) != '>') {
            tagNameEnd++;
        }
        String tag = xml.substring(tagStart + 1, tagNameEnd);
        assertTrue("savingsProgress XML tag should be a plain View, was " + tag,
                "View".equals(tag));

        assertTrue("savingsProgress field must be declared as View",
                java.contains("private View savingsProgress;"));
        assertFalse("savingsProgress must not be declared as FrameLayout",
                java.contains("private FrameLayout savingsProgress;"));
        assertFalse("savingsProgress must not cast layout params to FrameLayout.LayoutParams",
                java.contains("FrameLayout.LayoutParams"));
        assertTrue("savingsProgress layout params should be LinearLayout.LayoutParams",
                java.contains("LinearLayout.LayoutParams"));
    }

    @Test
    public void dashboardLoadingOverlayAndViewIdsRemainWired() throws IOException {
        String java = read(FRAGMENT_JAVA);
        String xml = read(LAYOUT_XML);

        assertTrue("Dashboard root must remain a FrameLayout for the loading overlay",
                xml.contains("<FrameLayout"));
        assertTrue(xml.contains("android:id=\"@+id/dashboardContent\""));
        assertTrue(xml.contains("android:id=\"@+id/dashboardLoading\""));
        assertTrue(xml.contains("layout=\"@layout/loading_state\""));
        assertTrue(java.contains("new LoadingStateHelper("));
        assertTrue(java.contains("view.findViewById(R.id.dashboardContent)"));
        assertTrue(java.contains("view.findViewById(R.id.dashboardLoading)"));

        Set<String> referencedIds = new HashSet<>();
        Matcher matcher = Pattern.compile("R\\.id\\.([A-Za-z0-9_]+)").matcher(java);
        while (matcher.find()) {
            referencedIds.add(matcher.group(1));
        }
        for (String id : referencedIds) {
            assertTrue("DashboardFragment references missing layout id: " + id,
                    xml.contains("android:id=\"@+id/" + id + "\""));
        }
    }

    private static String read(String relativePath) throws IOException {
        return new String(Files.readAllBytes(Path.of(relativePath)),
                StandardCharsets.UTF_8);
    }
}
