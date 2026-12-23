package com.zunari.pocketledger.models;

/**
 * A single locally-bundled Explore insight. Pocket Ledger is fully offline, so
 * all Explore content is stored on the device and no network request is ever
 * made to populate this list.
 */
public class ExploreItem {

    public final String id;
    public final String title;
    public final String body;
    public final String category;
    public final int iconRes;
    public final int colorRes;

    public ExploreItem(String id, String title, String body, String category,
                       int iconRes, int colorRes) {
        this.id = id;
        this.title = title;
        this.body = body;
        this.category = category;
        this.iconRes = iconRes;
        this.colorRes = colorRes;
    }
}
