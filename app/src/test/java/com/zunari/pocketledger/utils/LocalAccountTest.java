package com.zunari.pocketledger.utils;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import com.zunari.pocketledger.models.Profile;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class LocalAccountTest {

    @Test
    public void keepsSelectedActiveProfileInsteadOfAlwaysChoosingMostRecent() {
        Profile mostRecent = profile("recent");
        Profile selected = profile("selected");
        List<Profile> profiles = Arrays.asList(mostRecent, selected);

        assertSame(selected, LocalAccount.selectActiveProfile(profiles, "selected"));
    }

    @Test
    public void fallsBackToMostRecentlyUpdatedWhenSelectionIsMissingOrStale() {
        Profile mostRecent = profile("recent");
        List<Profile> profiles = Collections.singletonList(mostRecent);

        assertSame(mostRecent, LocalAccount.selectActiveProfile(profiles, null));
        assertSame(mostRecent, LocalAccount.selectActiveProfile(profiles, "deleted"));
    }

    @Test
    public void returnsNullWhenNoProfilesAreActive() {
        assertNull(LocalAccount.selectActiveProfile(Collections.emptyList(), null));
    }

    private static Profile profile(String userId) {
        Profile profile = new Profile();
        profile.userId = userId;
        return profile;
    }
}
