package com.zunari.pocketledger.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import com.zunari.pocketledger.utils.Constants;

/**
 * Unit tests verifying that the news database is isolated from the financial
 * database. News migrations or cleanup must never touch financial records.
 */
public class NewsDbIsolationTest {

    @Test
    public void newsDbNameDiffersFromFinancialDbName() {
        assertNotEquals(Constants.DB_NAME, Constants.NEWS_DB_NAME);
        assertEquals("pocket_ledger.db", Constants.DB_NAME);
        assertEquals("pocket_ledger_news.db", Constants.NEWS_DB_NAME);
    }

    @Test
    public void financialTablesAreNotNewsTables() {
        assertNotEquals(Constants.TABLE_TRANSACTIONS, Constants.TABLE_NEWS_ARTICLES);
        assertNotEquals(Constants.TABLE_CATEGORIES, Constants.TABLE_NEWS_SOURCES);
        assertNotEquals(Constants.TABLE_LOANS, Constants.TABLE_NEWS_ARTICLES);
        assertNotEquals(Constants.TABLE_USER_SETTINGS, Constants.TABLE_NEWS_ARTICLES);
    }

    @Test
    public void newsTablesHaveExpectedNames() {
        assertEquals("sources", Constants.TABLE_NEWS_SOURCES);
        assertEquals("articles", Constants.TABLE_NEWS_ARTICLES);
    }

    @Test
    public void newsDbVersionIsOne() {
        assertEquals(1, Constants.NEWS_DB_VERSION);
    }
}
