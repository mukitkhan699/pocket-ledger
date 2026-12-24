package com.zunari.pocketledger.backup;

import static org.junit.Assert.assertThrows;

import org.junit.Test;

import java.util.Arrays;

public class BackupSizeTest {

    @Test
    public void acceptsExactlyTheRestoreLimit() {
        BackupManager.validateBackupSize(textOfSize(BackupManager.MAX_BACKUP_BYTES));
    }

    @Test
    public void rejectsOneByteOverTheRestoreLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> BackupManager.validateBackupSize(
                        textOfSize(BackupManager.MAX_BACKUP_BYTES + 1)));
    }

    @Test
    public void measuresUtf8BytesRatherThanCharacterCount() {
        String value = textOfSize(BackupManager.MAX_BACKUP_BYTES - 2) + "৳";
        assertThrows(IllegalArgumentException.class,
                () -> BackupManager.validateBackupSize(value));
    }

    private static String textOfSize(int size) {
        char[] chars = new char[size];
        Arrays.fill(chars, 'a');
        return new String(chars);
    }
}
