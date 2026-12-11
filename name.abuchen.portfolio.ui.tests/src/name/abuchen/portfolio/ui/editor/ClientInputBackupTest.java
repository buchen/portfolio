package name.abuchen.portfolio.ui.editor;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.util.Optional;

import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import name.abuchen.portfolio.ui.UIConstants;
import name.abuchen.portfolio.ui.preferences.BackupMode;

@SuppressWarnings("nls")
public class ClientInputBackupTest
{
    private static final long OLDER = 1_700_000_000_000L;
    private static final long NEWER = OLDER + 60_000L;
    private static final long NEWEST = NEWER + 60_000L;

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    private IEclipsePreferences preferences;
    private File dataFile;

    @Before
    public void setUp() throws IOException
    {
        preferences = mock(IEclipsePreferences.class);
        // a plain mock returns null instead of the default value
        when(preferences.get(anyString(), any())).thenAnswer(invocation -> invocation.getArgument(1));

        dataFile = folder.newFile("client.xml");
    }

    @Test
    public void testNoBackup() throws Exception
    {
        assertThat(findLatestBackup(dataFile), is(Optional.empty()));
    }

    @Test
    public void testNoFile() throws Exception
    {
        assertThat(findLatestBackup(null), is(Optional.empty()));
    }

    @Test
    public void testNewestBackupAcrossRelativeFolderAndSibling() throws Exception
    {
        useMode(BackupMode.RELATIVE_FOLDER);

        var backups = folder.newFolder(ClientInput.DEFAULT_RELATIVE_BACKUP_FOLDER);
        var inFolder = backup(new File(backups, "client.backup.xml"), NEWER);
        var sibling = backup(sibling("client.backup-after-open.xml"), OLDER);

        assertThat(findLatestBackup(dataFile), is(Optional.of(inFolder)));

        assertThat(sibling.setLastModified(NEWEST), is(true));

        assertThat(findLatestBackup(dataFile), is(Optional.of(sibling)));
    }

    @Test
    public void testAutosave() throws Exception
    {
        backup(sibling("client.backup.xml"), OLDER);
        var autosave = backup(sibling("client.autosave.xml"), NEWER);

        assertThat(findLatestBackup(dataFile), is(Optional.of(autosave)));
    }

    @Test
    public void testDirectoryIsNoBackup() throws Exception
    {
        var directory = folder.newFolder("client.backup.xml");
        assertThat(directory.setLastModified(NEWEST), is(true));

        var backup = backup(sibling("client.backup-after-open.xml"), OLDER);

        assertThat(findLatestBackup(dataFile), is(Optional.of(backup)));
    }

    @Test
    public void testMissingRelativeFolderIsNotCreated() throws Exception
    {
        useMode(BackupMode.RELATIVE_FOLDER);

        var backup = backup(sibling("client.backup.xml"), OLDER);

        assertThat(findLatestBackup(dataFile), is(Optional.of(backup)));
        assertThat(sibling(ClientInput.DEFAULT_RELATIVE_BACKUP_FOLDER).exists(), is(false));
    }

    @Test
    public void testBackupInAbsoluteFolder() throws Exception
    {
        useMode(BackupMode.ABSOLUTE_FOLDER);

        var backups = folder.newFolder("absolute");
        when(preferences.get(eq(UIConstants.Preferences.BACKUP_FOLDER_ABSOLUTE), any()))
                        .thenReturn(backups.getAbsolutePath());

        var inFolder = backup(new File(backups, "client.backup.xml"), NEWER);
        backup(sibling("client.backup-after-open.xml"), OLDER);

        assertThat(findLatestBackup(dataFile), is(Optional.of(inFolder)));
    }

    private void useMode(BackupMode mode)
    {
        when(preferences.get(eq(UIConstants.Preferences.BACKUP_MODE), any())).thenReturn(mode.name());
    }

    private File sibling(String name)
    {
        return new File(dataFile.getParentFile(), name);
    }

    private File backup(File file, long lastModified) throws IOException
    {
        assertThat(file.createNewFile(), is(true));
        assertThat(file.setLastModified(lastModified), is(true));
        return file;
    }

    private Optional<File> findLatestBackup(File file) throws ReflectiveOperationException
    {
        var input = new ClientInput("label", file);

        // the application injects the preferences via the Eclipse context
        var field = ClientInput.class.getDeclaredField("preferences");
        field.setAccessible(true);
        field.set(input, preferences);

        return input.findLatestBackup();
    }
}
