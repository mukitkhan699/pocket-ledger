package com.zunari.pocketledger;

import static org.junit.Assert.assertEquals;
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
    private static final String DASHBOARD_REPOSITORY =
            "src/main/java/com/zunari/pocketledger/repositories/DashboardRepository.java";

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

    @Test
    public void dashboardMoneyCardsDoNotCoverContentWithForegroundDrawables() throws IOException {
        String xml = read(LAYOUT_XML);

        assertFalse("Dashboard cards must not draw opaque foreground drawables over their content",
                xml.contains("android:foreground="));
        assertEquals("Income gradient should be applied as a background",
                1, countOccurrences(xml,
                        "android:background=\"@drawable/bg_pl_money_income\""));
        assertEquals("Expense gradient should be applied as a background",
                1, countOccurrences(xml,
                        "android:background=\"@drawable/bg_pl_money_expense\""));
        assertEquals("Savings gradient should remain a background",
                1, countOccurrences(xml,
                        "android:background=\"@drawable/bg_pl_savings\""));
        assertTrue(xml.contains("android:id=\"@+id/incomeAmount\""));
        assertTrue(xml.contains("android:id=\"@+id/expenseAmount\""));
        assertTrue(xml.contains("android:id=\"@+id/savedAmount\""));
    }

    @Test
    public void dashboardCardsUseMonthlyTotalsAndKeepAllTimeTotals() throws IOException {
        String java = read(FRAGMENT_JAVA);
        String repository = read(DASHBOARD_REPOSITORY);

        assertTrue(java.contains("private String currentDateFilter = \"This month\";"));
        assertTrue(java.contains(
                "incomeAmount.setText(Money.format(summary.monthIncomeMinor));"));
        assertTrue(java.contains(
                "expenseAmount.setText(Money.format(summary.monthExpenseMinor));"));
        assertFalse("Income card must not display the all-time total under a This month label",
                java.contains("incomeAmount.setText(Money.format(summary.incomeMinor));"));
        assertFalse("Expense card must not display the all-time total under a This month label",
                java.contains("expenseAmount.setText(Money.format(summary.expenseMinor));"));
        assertTrue("All-time income calculation must still be populated",
                repository.contains("summary.incomeMinor = transactionDao.totalIncome(userId);"));
        assertTrue("All-time expense calculation must still be populated",
                repository.contains("summary.expenseMinor = transactionDao.totalExpense(userId);"));
    }

    @Test
    public void dashboardRefreshHandlesFailuresAndAlwaysHidesLoading() throws IOException {
        String java = read(FRAGMENT_JAVA);

        int refreshStart = java.indexOf("private void refreshData()");
        int recentStart = java.indexOf("private void loadRecentTransactions(");
        int savingsStart = java.indexOf("private void updateSavingsSummary(");
        assertTrue(refreshStart >= 0);
        assertTrue(recentStart > refreshStart);
        assertTrue(savingsStart > recentStart);

        String refreshData = java.substring(refreshStart, recentStart);
        String recentTransactions = java.substring(recentStart, savingsStart);

        assertTrue("Summary failures must hide the loading overlay",
                refreshData.contains("hideLoadingAfterFailure(generation);"));
        assertTrue("Summary bind failures must hide the loading overlay",
                refreshData.contains("loadingHelper.hideLoading();"));
        assertTrue("Recent transaction failures must hide the loading overlay",
                recentTransactions.contains("hideLoadingAfterFailure(generation);"));
        assertTrue("Recent transaction binding must always complete loading",
                recentTransactions.contains("finally {"));
        assertTrue(recentTransactions.contains("loadingHelper.hideLoading();"));
    }

    private static int countOccurrences(String text, String needle) {
        int count = 0;
        int index = 0;
        while ((index = text.indexOf(needle, index)) >= 0) {
            count++;
            index += needle.length();
        }
        return count;
    }

    private static String read(String relativePath) throws IOException {
        return new String(Files.readAllBytes(Path.of(relativePath)),
                StandardCharsets.UTF_8);
    }
}
