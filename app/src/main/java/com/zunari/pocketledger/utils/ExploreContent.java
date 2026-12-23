package com.zunari.pocketledger.utils;

import android.content.Context;

import com.zunari.pocketledger.R;
import com.zunari.pocketledger.models.ExploreItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Provides locally-bundled Explore content. Pocket Ledger is fully offline, so
 * every insight below is stored on the device; no network request is made to
 * populate or refresh this list.
 */
public final class ExploreContent {

    private static final String CAT_FOR_YOU = "for_you";
    private static final String CAT_BUDGETING = "budgeting";
    private static final String CAT_SAVING = "saving";
    private static final String CAT_LOANS = "loans";
    private static final String CAT_FOOD = "food";
    private static final String CAT_REPORTS = "reports";

    private ExploreContent() {
    }

    public static List<ExploreItem> allItems() {
        List<ExploreItem> items = new ArrayList<>();
        items.add(new ExploreItem("e1", "Build a starter emergency fund",
                "Aim to set aside a small, fixed amount each payday until you cover "
                        + "roughly one month of essential expenses. Keep it separate from "
                        + "your daily spending so it is there when you need it.",
                CAT_SAVING, R.drawable.ic_savings, R.color.income));
        items.add(new ExploreItem("e2", "Track every expense for one week",
                "Writing down each purchase—even small ones—reveals spending patterns "
                        + "you would otherwise miss. Use the Transactions screen to log them.",
                CAT_BUDGETING, R.drawable.ic_history, R.color.text_secondary));
        items.add(new ExploreItem("e3", "Use the 50/30/20 rule as a starting point",
                "Aim for about 50% of income on needs, 30% on wants, and 20% on savings "
                        + "or debt repayment. Adjust the ratios to fit your situation.",
                CAT_BUDGETING, R.drawable.ic_home, R.color.accent));
        items.add(new ExploreItem("e4", "Prioritize high-interest debt first",
                "When repaying loans, focus extra payments on the highest-interest loan "
                        + "while keeping minimum payments on the rest. This reduces total interest.",
                CAT_LOANS, R.drawable.ic_loan, R.color.expense));
        items.add(new ExploreItem("e5", "Spot food-spending leaks",
                "Small daily purchases add up quickly. Review your Food category total in "
                        + "Reports and set a weekly cap you can stick to.",
                CAT_FOOD, R.drawable.ic_food, R.color.income));
        items.add(new ExploreItem("e6", "Review your monthly report",
                "Open Reports at the end of each month to compare income against expenses "
                        + "and see which categories drove your spending.",
                CAT_REPORTS, R.drawable.ic_trending_up, R.color.text_secondary));
        items.add(new ExploreItem("e7", "Separate needs from wants",
                "Before a non-essential purchase, wait 24 hours. This cooling-off period "
                        + "reduces impulse spending and protects your budget.",
                CAT_BUDGETING, R.drawable.ic_info, R.color.accent));
        items.add(new ExploreItem("e8", "Automate your savings",
                "Set aside your savings amount right after income arrives, rather than "
                        + "saving whatever is left at the end of the month.",
                CAT_SAVING, R.drawable.ic_savings, R.color.income));
        items.add(new ExploreItem("e9", "Understand borrowed vs lent",
                "Money you borrowed reduces your available balance; money you lent is "
                        + "an asset you can track in the Loans screen.",
                CAT_LOANS, R.drawable.ic_handshake, R.color.text_secondary));
        items.add(new ExploreItem("e10", "Plan for irregular expenses",
                "Annual or quarterly bills (fees, subscriptions, maintenance) are easy to "
                        + "forget. Divide their yearly cost by 12 and set that aside monthly.",
                CAT_BUDGETING, R.drawable.ic_calendar, R.color.accent));
        items.add(new ExploreItem("e11", "Compare this month to last",
                "Use Reports to see whether your spending is trending up or down, and which "
                        + "category changed the most.",
                CAT_REPORTS, R.drawable.ic_trending_up, R.color.text_secondary));
        items.add(new ExploreItem("e12", "Keep loan repayments on schedule",
                "Record each repayment in the Loans screen so your outstanding balance "
                        + "and net worth stay accurate.",
                CAT_LOANS, R.drawable.ic_loan, R.color.expense));
        return items;
    }

    public static List<ExploreItem> itemsByCategory(String category) {
        List<ExploreItem> result = new ArrayList<>();
        for (ExploreItem item : allItems()) {
            if (CAT_FOR_YOU.equals(category) || item.category.equals(category)) {
                result.add(item);
            }
        }
        return result;
    }

    public static List<ExploreItem> search(String query) {
        if (query == null || query.trim().isEmpty()) {
            return new ArrayList<>();
        }
        String q = query.toLowerCase().trim();
        List<ExploreItem> result = new ArrayList<>();
        for (ExploreItem item : allItems()) {
            if (item.title.toLowerCase().contains(q)
                    || item.body.toLowerCase().contains(q)
                    || item.category.toLowerCase().contains(q)) {
                result.add(item);
            }
        }
        return result;
    }

    public static List<String> categories() {
        List<String> cats = new ArrayList<>();
        cats.add(CAT_FOR_YOU);
        cats.add(CAT_BUDGETING);
        cats.add(CAT_SAVING);
        cats.add(CAT_LOANS);
        cats.add(CAT_FOOD);
        cats.add(CAT_REPORTS);
        return cats;
    }
}
