package name.abuchen.portfolio.ui.editor;

import java.beans.PropertyChangeListener;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import jakarta.inject.Inject;

import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.IEclipsePreferences.IPreferenceChangeListener;
import org.eclipse.e4.core.contexts.ContextInjectionFactory;
import org.eclipse.e4.core.contexts.EclipseContextFactory;
import org.eclipse.e4.core.contexts.IEclipseContext;
import org.eclipse.e4.core.di.annotations.Optional;
import org.eclipse.e4.core.di.extensions.Preference;
import org.eclipse.e4.core.services.events.IEventBroker;
import org.eclipse.e4.ui.di.UIEventTopic;
import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.ErrorDialog;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.preference.PreferenceStore;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.BusyIndicator;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Shell;

import name.abuchen.portfolio.model.Client;
import name.abuchen.portfolio.model.ClientFactory;
import name.abuchen.portfolio.model.SaveFlag;
import name.abuchen.portfolio.money.CurrencyConverterImpl;
import name.abuchen.portfolio.money.ExchangeRateProviderFactory;
import name.abuchen.portfolio.ui.Messages;
import name.abuchen.portfolio.ui.PortfolioPlugin;
import name.abuchen.portfolio.ui.UIConstants;
import name.abuchen.portfolio.ui.dialogs.PasswordDialog;
import name.abuchen.portfolio.ui.dialogs.PickFileFormatDialog;
import name.abuchen.portfolio.ui.jobs.AutoSaveJob;
import name.abuchen.portfolio.ui.jobs.CreateInvestmentPlanTxJob;
import name.abuchen.portfolio.ui.jobs.UpdateDividendsJob;
import name.abuchen.portfolio.ui.jobs.priceupdate.PeriodicUpdatePricesJob;
import name.abuchen.portfolio.ui.jobs.priceupdate.PriceUpdateConfig;
import name.abuchen.portfolio.ui.jobs.priceupdate.UpdatePricesJob;
import name.abuchen.portfolio.ui.preferences.BackupMode;
import name.abuchen.portfolio.ui.wizards.client.ClientMigrationDialog;

public class ClientInput
{

    public static final String DEFAULT_RELATIVE_BACKUP_FOLDER = "backups"; //$NON-NLS-1$

    private static final String SUFFIX_BACKUP = "backup"; //$NON-NLS-1$
    private static final String SUFFIX_BACKUP_AFTER_OPEN = "backup-after-open"; //$NON-NLS-1$
    private static final String SUFFIX_AUTOSAVE = "autosave"; //$NON-NLS-1$

    private String label;
    private File clientFile;
    private Client client;

    private Navigation navigation;

    private PreferenceStore preferenceStore = new PreferenceStore();
    private ExchangeRateProviderFactory exchangeRateProviderFacory;
    private ReportingPeriods reportingPeriods;

    private boolean isDirty = false;
    private List<Job> regularJobs = new ArrayList<>();
    private List<Runnable> disposeJobs = new ArrayList<>();
    private List<ClientInputListener> listeners = new ArrayList<>();

    private final Object pendingLock = new Object();
    private boolean pendingDirty;
    private boolean pendingRecalculate;

    @Inject
    private IEventBroker broker;

    @Inject
    private IEclipseContext context;

    @Inject
    @Preference
    private IEclipsePreferences preferences;

    /* protected */ ClientInput(String label, File clientFile)
    {
        this.label = label;
        this.clientFile = clientFile;
    }

    /**
     * Called when the last editor for a given ClientInput is closed
     */
    public void dispose()
    {
        // list of listeners might be modified during onDisposed callback
        new ArrayList<>(this.listeners).forEach(ClientInputListener::onDisposed);

        for (Job job : regularJobs)
            job.cancel();

        for (Runnable runnable : disposeJobs)
            runnable.run();

        this.client = null;
        this.clientFile = null;
    }

    public void addListener(ClientInputListener listener)
    {
        this.listeners.add(listener);
    }

    public void removeListener(ClientInputListener listener)
    {
        this.listeners.remove(listener);
    }

    public boolean isDirty()
    {
        return isDirty;
    }

    /**
     * See {@link Client#markDirty}.
     */
    public void markDirty()
    {
        setDirty(true, true);
    }

    /**
     * See {@link Client#touch}.
     */
    public void touch()
    {
        setDirty(true, false);
    }

    private void scheduleDirty(boolean recalculate)
    {
        if (Display.getDefault().getThread() == Thread.currentThread())
        {
            setDirty(true, recalculate);
            return;
        }
        synchronized (pendingLock)
        {
            pendingRecalculate |= recalculate;
            if (pendingDirty)
                return; // asyncExec already queued; it will pick up the merged state
            pendingDirty = true;
        }
        Display.getDefault().asyncExec(this::applyPendingDirty);
    }

    private void applyPendingDirty()
    {
        boolean recalculate;
        synchronized (pendingLock)
        {
            if (!pendingDirty)
                return; // consumed by a save() that ran before we fired
            recalculate = pendingRecalculate;
            pendingDirty = false;
            pendingRecalculate = false;
        }
        setDirty(true, recalculate);
    }

    private void setDirty(boolean isDirty, boolean recalculate)
    {
        this.isDirty = isDirty;
        this.listeners.forEach(l -> l.onDirty(this.isDirty));

        if (isDirty && recalculate)
            this.listeners.forEach(ClientInputListener::onRecalculationNeeded);
    }

    public String getLabel()
    {
        return label;
    }

    public Client getClient()
    {
        return client;
    }

    public File getFile()
    {
        return clientFile;
    }

    public Navigation getNavigation()
    {
        return navigation;
    }

    public ExchangeRateProviderFactory getExchangeRateProviderFacory()
    {
        return exchangeRateProviderFacory;
    }

    /**
     * Returns the preferences store per data file.
     */
    public PreferenceStore getPreferenceStore()
    {
        return preferenceStore;
    }

    /**
     * Returns the eclipse preferences which exist per installation.
     */
    public IEclipsePreferences getEclipsePreferences()
    {
        return preferences;
    }

    public void savePreferences()
    {
        storePreferences(false);
    }

    public void save(Shell shell)
    {
        if (clientFile == null)
        {
            PickFileFormatDialog dialog = new PickFileFormatDialog(shell);
            ContextInjectionFactory.inject(dialog, context);

            if (dialog.open() != Window.OK)
                return;

            var type = dialog.getSelectedType();

            doSaveAs(shell, type.getExtension(), type.getFlags());

            return;
        }

        BusyIndicator.showWhile(shell.getDisplay(), () -> {
            try
            {
                if (preferences.getBoolean(UIConstants.Preferences.CREATE_BACKUP_BEFORE_SAVING, true))
                    createBackup(clientFile, SUFFIX_BACKUP);

                ClientFactory.save(client, clientFile);
                storePreferences(false);

                broker.post(UIConstants.Event.File.SAVED, clientFile.getAbsolutePath());

                // Cancel any pending asyncExec dirty notification. If a background
                // modification arrived during the save the on-disk file may not reflect
                // it, so we conservatively remain dirty in that case.
                boolean hadPendingModification;
                boolean hadPendingRecalculate;
                synchronized (pendingLock)
                {
                    hadPendingModification = pendingDirty;
                    hadPendingRecalculate = pendingRecalculate;
                    pendingDirty = false;
                    pendingRecalculate = false;
                }
                setDirty(hadPendingModification, hadPendingRecalculate);

                listeners.forEach(ClientInputListener::onSaved);
            }
            catch (IOException e)
            {
                ErrorDialog.openError(shell, Messages.LabelError, e.getMessage(),
                                new Status(IStatus.ERROR, PortfolioPlugin.PLUGIN_ID, e.getMessage(), e));
            }
        });
    }

    public void doSaveAs(Shell shell, String extension, Set<SaveFlag> flags) // NOSONAR
    {
        String fileNameProposal = clientFile != null ? clientFile.getName() : getLabel();
        File localFile = pickFile(shell, extension, fileNameProposal);
        if (localFile == null)
            return;

        char[] password = null;

        if (flags.contains(SaveFlag.ENCRYPTED))
        {
            PasswordDialog pwdDialog = new PasswordDialog(shell);
            if (pwdDialog.open() != Window.OK)
                return;
            password = pwdDialog.getPassword().toCharArray();
        }

        clientFile = localFile;
        label = localFile.getName();
        char[] pwd = password;

        BusyIndicator.showWhile(shell.getDisplay(), () -> {
            try
            {
                ClientFactory.saveAs(client, clientFile, pwd, flags);
                storePreferences(true);

                broker.post(UIConstants.Event.File.SAVED, clientFile.getAbsolutePath());

                boolean hadPendingModification;
                boolean hadPendingRecalculate;
                synchronized (pendingLock)
                {
                    hadPendingModification = pendingDirty;
                    hadPendingRecalculate = pendingRecalculate;
                    pendingDirty = false;
                    pendingRecalculate = false;
                }
                setDirty(hadPendingModification, hadPendingRecalculate);

                listeners.forEach(ClientInputListener::onSaved);
            }
            catch (IOException e)
            {
                PortfolioPlugin.log(e);
                ErrorDialog.openError(shell, Messages.LabelError, e.getMessage(),
                                new Status(IStatus.ERROR, PortfolioPlugin.PLUGIN_ID, e.getMessage(), e));
            }
        });
    }

    /**
     * Exports the current data into a new file without changing any of the
     * editor settings.
     */
    public void doExportAs(Shell shell, String extension, Set<SaveFlag> flags)
    {
        if (flags.contains(SaveFlag.ENCRYPTED))
            throw new IllegalArgumentException("encrypted not supported"); //$NON-NLS-1$

        String fileNameProposal = clientFile != null ? clientFile.getName() : getLabel();
        if (!fileNameProposal.endsWith('.' + extension))
            fileNameProposal += '.' + extension;
        File localFile = pickFile(shell, extension, fileNameProposal);
        if (localFile == null)
            return;

        BusyIndicator.showWhile(shell.getDisplay(), () -> {
            try
            {
                ClientFactory.exportAs(client, localFile, null, flags);
            }
            catch (IOException e)
            {
                PortfolioPlugin.log(e);
                ErrorDialog.openError(shell, Messages.LabelError, e.getMessage(),
                                new Status(IStatus.ERROR, PortfolioPlugin.PLUGIN_ID, e.getMessage(), e));
            }
        });
    }

    private File pickFile(Shell shell, String extension, String fileNameProposal)
    {
        FileDialog dialog = new FileDialog(shell, SWT.SAVE);
        dialog.setText(Messages.LabelSaveDialogTitle);
        dialog.setOverwrite(true);

        // set filter names and extension to make sure the file name keeps the
        // right extension.
        dialog.setFilterNames(new String[] { Messages.LabelPortfolioPerformanceFile });
        dialog.setFilterExtensions(new String[] { "*." + extension }); //$NON-NLS-1$

        // if an extension is given, make sure the file name proposal has the
        // right extension in the save as dialog
        if (extension != null && !fileNameProposal.endsWith('.' + extension))
        {
            int p = fileNameProposal.lastIndexOf('.');
            fileNameProposal = (p > 0 ? fileNameProposal.substring(0, p + 1) : fileNameProposal + '.') + extension;
        }

        dialog.setFileName(fileNameProposal);

        // On macOS, the save as dialog does not seem to accept the existing
        // directory path. However, when using the user home directory, it
        // works. Something to do with the sandbox? Or requires a newer version
        // of SWT?

        if (Platform.OS_MACOSX.equals(Platform.getOS()))
            dialog.setFilterPath(System.getProperty("user.home")); //$NON-NLS-1$
        else
            dialog.setFilterPath(clientFile != null ? clientFile.getAbsoluteFile().getParent()
                            : System.getProperty("user.home")); //$NON-NLS-1$

        String path = dialog.open();
        if (path == null)
            return null;

        // again make sure the extension is correct as the user might have
        // changed it in the save dialog
        if (extension != null && !path.endsWith('.' + extension))
            path += '.' + extension;

        return new File(path);
    }

    /**
     * autoSave is called from AutoSaveJob and uses the file generated during
     * startup, if set in preferences
     */
    public void autoSave()
    {
        if (clientFile != null)
        {
            // generate the same name used when creating the initial autosave
            // file
            // see @scheduleAutoSaveJob

            String backupName = constructFilename(clientFile, SUFFIX_AUTOSAVE);
            File autosaveFile = clientFile.toPath().resolveSibling(backupName).toFile();

            try
            {
                ClientFactory.save(client, autosaveFile);
            }
            catch (IOException e)
            {
                PortfolioPlugin.log(e);
            }
        }
    }

    private long getAutoSavePrefs()
    {
        int delay = preferences.getInt(UIConstants.Preferences.AUTO_SAVE_FILE, 0);
        return delay > 0 ? 1000 * 60 * delay : 0;
    }

    public void createBackupAfterOpen()
    {
        if (clientFile != null && preferences.getBoolean(UIConstants.Preferences.CREATE_BACKUP_BEFORE_SAVING, true))
            createBackup(clientFile, SUFFIX_BACKUP_AFTER_OPEN);
    }

    private void createBackup(File file, String suffix)
    {
        try
        {
            // keep original extension in order to be able to open the backup
            // file directly from within PP
            String backupName = constructFilename(file, suffix);
            Path sourceFile = file.toPath();
            Path backupFile = getBackupFilePath(sourceFile, backupName, true);

            Files.copy(sourceFile, backupFile, StandardCopyOption.REPLACE_EXISTING);
        }
        catch (IOException e)
        {
            PortfolioPlugin.log(e);
            Display.getDefault().asyncExec(() -> MessageDialog.openError(Display.getDefault().getActiveShell(),
                            Messages.LabelError, e.getMessage()));
        }
    }

    /**
     * Returns the most recent backup of the data file - created before saving,
     * after opening, or by the auto save - if there is one. Backups are
     * searched in the configured backup location and next to the data file,
     * where they are written if the configured location is not available.
     */
    public java.util.Optional<File> findLatestBackup()
    {
        if (clientFile == null)
            return java.util.Optional.empty();

        Path sourceFile = clientFile.toPath();
        List<Path> candidates = new ArrayList<>();

        for (String suffix : List.of(SUFFIX_BACKUP, SUFFIX_BACKUP_AFTER_OPEN))
        {
            String backupName = constructFilename(clientFile, suffix);
            candidates.add(getBackupFilePath(sourceFile, backupName, false));
            candidates.add(sourceFile.resolveSibling(backupName));
        }

        candidates.add(sourceFile.resolveSibling(constructFilename(clientFile, SUFFIX_AUTOSAVE)));

        return candidates.stream() //
                        .distinct() //
                        .filter(Files::isRegularFile) //
                        .map(Path::toFile) //
                        .max(Comparator.comparingLong(File::lastModified));
    }

    private Path getBackupFilePath(Path sourceFile, String backupName, boolean createFolder)
    {
        BackupMode mode = BackupMode.getDefault();

        try
        {
            mode = BackupMode.valueOf(preferences.get(UIConstants.Preferences.BACKUP_MODE, mode.name()));
        }
        catch (IllegalArgumentException ignore)
        {
            // use the standard backup mode instead
        }

        if (mode == BackupMode.ABSOLUTE_FOLDER)
        {
            String folder = preferences.get(UIConstants.Preferences.BACKUP_FOLDER_ABSOLUTE, null);

            if (folder != null && !folder.isBlank())
            {
                Path path = Path.of(folder);
                if (Files.exists(path) && Files.isDirectory(path))
                    return path.resolve(backupName);
            }
        }
        else if (mode == BackupMode.RELATIVE_FOLDER)
        {
            String folderName = preferences.get(UIConstants.Preferences.BACKUP_FOLDER_RELATIVE,
                            DEFAULT_RELATIVE_BACKUP_FOLDER);

            Path folder = sourceFile.resolveSibling(folderName).normalize();

            if (Files.exists(folder))
            {
                if (Files.isDirectory(folder))
                    return folder.resolve(backupName);
            }
            else if (createFolder)
            {
                try
                {
                    return Files.createDirectories(folder).resolve(backupName);
                }
                catch (IOException | SecurityException e)
                {
                    PortfolioPlugin.log(e);

                    // in case of error, we continue and write backup as a
                    // sibling (default mode)
                }
            }
        }

        return sourceFile.resolveSibling(backupName);
    }

    private String constructFilename(File file, String suffix)
    {
        String filename = file.getName();
        int l = filename.lastIndexOf('.');
        return l > 0 ? filename.substring(0, l) + '.' + suffix + filename.substring(l) : filename + '.' + suffix;
    }

    private void storePreferences(boolean forceWrite)
    {
        if (clientFile == null)
            return;

        if (!forceWrite && !preferenceStore.needsSaving())
            return;

        try
        {
            preferenceStore.setFilename(getPreferenceStoreFile(clientFile).getAbsolutePath());
            preferenceStore.save();
        }
        catch (IOException ignore)
        {
            PortfolioPlugin.log(ignore);
        }
    }

    private void loadPreferences()
    {
        if (clientFile == null)
            return;

        try
        {
            File preferenceFile = getPreferenceStoreFile(clientFile);
            preferenceStore.setFilename(preferenceFile.getAbsolutePath());
            if (preferenceFile.exists())
            {
                preferenceStore.load();
            }
        }
        catch (IOException ignore)
        {
            PortfolioPlugin.log(ignore);
        }
    }

    private File getPreferenceStoreFile(File file) throws IOException
    {
        boolean storeNextToFile = preferences.getBoolean(UIConstants.Preferences.STORE_SETTINGS_NEXT_TO_FILE, false);

        if (storeNextToFile)
        {
            String filename = file.getName();
            int last = filename.lastIndexOf('.');
            if (last > 0)
                filename = filename.substring(0, last);

            return new File(file.getParentFile(), filename + ".settings"); //$NON-NLS-1$
        }
        else
        {
            try
            {
                byte[] digest = MessageDigest.getInstance("MD5").digest(file.getAbsolutePath().getBytes()); //$NON-NLS-1$

                StringBuilder filename = new StringBuilder();
                filename.append("prf_"); //$NON-NLS-1$
                for (int i = 0; i < digest.length; i++)
                    filename.append(Integer.toString((digest[i] & 0xff) + 0x100, 16).substring(1));
                filename.append(".txt"); //$NON-NLS-1$

                return new File(PortfolioPlugin.getDefault().getStateLocation().toFile(), filename.toString());
            }
            catch (NoSuchAlgorithmException e)
            {
                throw new IOException(e);
            }
        }
    }

    public ReportingPeriods getReportingPeriods()
    {
        if (reportingPeriods != null)
            return reportingPeriods;

        reportingPeriods = new ReportingPeriods(this);
        return reportingPeriods;
    }

    @Inject
    @Optional
    public void onExchangeRatesLoaded(@UIEventTopic(UIConstants.Event.ExchangeRates.LOADED) Object obj)
    {
        if (exchangeRateProviderFacory != null)
        {
            exchangeRateProviderFacory.clearCache();
            listeners.forEach(ClientInputListener::onRecalculationNeeded);
        }
    }

    @Inject
    @Optional
    public void onDiscreedModeChanged(@UIEventTopic(UIConstants.Event.Global.DISCREET_MODE) Object obj)
    {
        listeners.forEach(ClientInputListener::onRecalculationNeeded);
    }

    private void scheduleOnlineUpdateJobs()
    {
        if (preferences.getBoolean(UIConstants.Preferences.UPDATE_QUOTES_AFTER_FILE_OPEN, true))
        {
            var config = PriceUpdateConfig
                            .fromCode(getPreferenceStore().getString(UIConstants.Preferences.UPDATE_QUOTES_STRATEGY));
            var converter = new CurrencyConverterImpl(getExchangeRateProviderFacory(), client.getBaseCurrency());
            var predicate = config.getPredicate(converter, client);

            Job initialQuoteUpdate = new UpdatePricesJob(client, predicate,
                            EnumSet.of(UpdatePricesJob.Target.LATEST, UpdatePricesJob.Target.HISTORIC));
            initialQuoteUpdate.schedule(1000);

            var checkInvestmentPlans = new CreateInvestmentPlanTxJob(client, exchangeRateProviderFacory);
            checkInvestmentPlans.startAfter(initialQuoteUpdate);
            checkInvestmentPlans.schedule(1100);

            // always schedule the period jobs. The job will check the
            // preferences and skip the run if not enabled.
            var job = new PeriodicUpdatePricesJob(this, UpdatePricesJob.Target.LATEST, Duration.ofMinutes(30));
            job.schedule(job.getInterval().toMillis());
            regularJobs.add(job);

            job = new PeriodicUpdatePricesJob(this, UpdatePricesJob.Target.HISTORIC, Duration.ofHours(6));
            job.schedule(job.getInterval().toMillis());
            regularJobs.add(job);

            new UpdateDividendsJob(getClient(), predicate).schedule(7000);
        }
    }

    private void scheduleAutoSaveJob()
    {
        IPreferenceChangeListener listener = event -> {
            if (event.getKey().contentEquals(UIConstants.Preferences.AUTO_SAVE_FILE))
            {
                for (Job j : regularJobs)
                {
                    if (j instanceof AutoSaveJob job)
                    {
                        job.setDelay(getAutoSavePrefs());
                        job.schedule(getAutoSavePrefs());
                        job.wakeUp(getAutoSavePrefs());
                    }
                }
            }
        };
        preferences.addPreferenceChangeListener(listener);
        this.disposeJobs.add(() -> preferences.removePreferenceChangeListener(listener));

        long delay = getAutoSavePrefs();

        Job job = new AutoSaveJob(this, delay);
        regularJobs.add(job);
        if (delay > 0)
            job.schedule(delay);
    }

    /* package */ void setErrorMessage(String message)
    {
        this.listeners.forEach(l -> l.onError(message));
    }

    /* package */ void setClient(Client client)
    {
        if (this.client != null)
            throw new IllegalArgumentException("client is already set"); //$NON-NLS-1$

        this.client = client;

        IEclipseContext c2 = EclipseContextFactory.create();
        c2.set(Client.class, client);
        this.exchangeRateProviderFacory = ContextInjectionFactory //
                        .make(ExchangeRateProviderFactory.class, this.context, c2);

        this.navigation = ContextInjectionFactory.make(Navigation.class, this.context, c2);

        PropertyChangeListener listener = event -> {
            boolean recalculate = !"touch".equals(event.getPropertyName()); //$NON-NLS-1$

            // convenience: Client#markDirty can be called on any thread, but
            // ClientInputListener#onDirty will always be called on the UI
            // thread
            scheduleDirty(recalculate);
        };
        client.addPropertyChangeListener(listener);
        disposeJobs.add(() -> client.removePropertyChangeListener(listener));

        loadPreferences();

        upgradePreferences(preferenceStore, client);

        scheduleOnlineUpdateJobs();

        scheduleAutoSaveJob();

        this.listeners.forEach(ClientInputListener::onLoaded);

        if (client.getFileVersionAfterRead() < Client.VERSION_WITH_CURRENCY_SUPPORT)
        {
            Display.getDefault().asyncExec(() -> {
                Dialog dialog = new ClientMigrationDialog(Display.getDefault().getActiveShell(), client);
                dialog.open();
            });
        }
    }

    private static void upgradePreferences(PreferenceStore preferenceStore, Client client)
    {
        if (client.shouldDoFilterMigration())
        {
            new ClientFilterMigration(preferenceStore, client).migrateClientFilter();
        }
    }

    /* package */ void notifyListeners(Consumer<ClientInputListener> consumer)
    {
        this.listeners.forEach(consumer::accept);
    }

}
