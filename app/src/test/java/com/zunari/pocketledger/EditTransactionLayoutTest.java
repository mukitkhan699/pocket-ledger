package com.zunari.pocketledger;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Guards the Add Transaction description field against duplicate hints, which
 * render the floating label and placeholder on top of each other.
 */
public class EditTransactionLayoutTest {

    private static final String LAYOUT_XML =
            "src/main/res/layout/activity_edit_transaction.xml";

    @Test
    public void descriptionUsesLabelAndSinglePlaceholderSource() throws IOException {
        String xml = read(LAYOUT_XML);
        String labelTag = openingTag(xml, "descriptionLayout");
        String inputTag = openingTag(xml, "descriptionInput");

        assertTrue("Description label must stay on the TextInputLayout",
                labelTag.contains("android:hint=\"@string/description\""));
        assertTrue("Description placeholder must be set on the TextInputLayout",
                labelTag.contains("app:placeholderText=\"@string/description_hint\""));
        assertFalse("Description input must not define a second hint",
                inputTag.contains("android:hint="));
        assertFalse("Description input must not define a second placeholder",
                inputTag.contains("placeholderText="));
    }

    private static String openingTag(String xml, String id) {
        Pattern pattern = Pattern.compile(
                "<[A-Za-z0-9_.]+[^>]*android:id=\"@\\+id/" + Pattern.quote(id) + "\"[^>]*>",
                Pattern.DOTALL);
        Matcher matcher = pattern.matcher(xml);
        assertTrue("Missing view id: " + id, matcher.find());
        return matcher.group();
    }

    private static String read(String relativePath) throws IOException {
        return new String(Files.readAllBytes(Path.of(relativePath)),
                StandardCharsets.UTF_8);
    }
}
