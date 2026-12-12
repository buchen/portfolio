package name.abuchen.portfolio.ui.update;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import name.abuchen.portfolio.ui.PortfolioPlugin;

/**
 * Sets the DisplayVersion of the Windows uninstall key after an in-app update,
 * which bypasses the installer (#3658). Uses reg.exe because Java has no
 * registry API.
 */
@SuppressWarnings("nls")
final class WindowsUninstallRegistry
{
    // the installer writes to HKCU; until the end of 2025 it wrote to HKLM
    private static final String[] UNINSTALL_KEYS = { //
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Portfolio Performance",
                    "HKLM\\Software\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Portfolio Performance",
                    "HKLM\\Software\\WOW6432Node\\Microsoft\\Windows\\CurrentVersion\\Uninstall\\Portfolio Performance" };

    private static final String DISPLAY_VERSION = "DisplayVersion";
    private static final String INSTALL_LOCATION = "InstallLocation";

    // the bundled Java runtime is updated too, with its own numbering (21.0.5)
    private static final String APPLICATION_NAMESPACE = "name.abuchen.portfolio";

    // "name"="data" with backslash escapes; dword and hex values do not match
    private static final Pattern STRING_VALUE = Pattern
                    .compile("^\"(?<name>(?:[^\"\\\\]|\\\\.)*)\"=\"(?<data>(?:[^\"\\\\]|\\\\.)*)\"$");

    private static final Pattern RELEASE = Pattern.compile("(?<release>\\d+\\.\\d+\\.\\d+)([.\\-].*)?");

    private static final int TIMEOUT_SECONDS = 60;

    private static final int READER_TIMEOUT_SECONDS = 5;

    private WindowsUninstallRegistry()
    {
    }

    /**
     * Never throws; failures are logged. Changes only the keys whose
     * InstallLocation is this installation.
     */
    static void updateInstalledVersion(String version, File installLocation)
    {
        if (!isWindows() || installLocation == null)
            return;

        String release = releaseOf(version);

        if (release == null)
        {
            PortfolioPlugin.info("Not updating the version of the Windows program list: no release in " + version);
            return;
        }

        List<String> notRead = new ArrayList<>();
        boolean foundAKey = false;

        for (String key : UNINSTALL_KEYS)
        {
            try
            {
                foundAKey |= updateKey(key, release, installLocation, notRead);
            }
            catch (IOException e)
            {
                PortfolioPlugin.log("Could not run the Windows registry utility for " + key, e);
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                PortfolioPlugin.log(e);
                return;
            }
        }

        if (!foundAKey)
        {
            PortfolioPlugin.info("Not updating the version of the Windows program list: no entry for "
                            + installLocation.getAbsolutePath() + ". " + String.join(" ", notRead));
        }
    }

    /**
     * @return whether the key exists and could be read
     */
    private static boolean updateKey(String key, String release, File installLocation, List<String> notRead)
                    throws IOException, InterruptedException
    {
        Map<String, String> values = readKey(key, notRead);
        if (values == null)
            return false;

        String location = values.get(INSTALL_LOCATION);

        if (location == null)
        {
            PortfolioPlugin.info("Not updating the version of the Windows program list: " + key
                            + " does not say where it was installed");
            return true;
        }

        if (!samePath(location, installLocation.getAbsolutePath()))
        {
            PortfolioPlugin.info("Not updating the version of the Windows program list: " + key + " is for "
                            + location + ", not for " + installLocation.getAbsolutePath());
            return true;
        }

        update(key, release);
        return true;
    }

    /**
     * Uses "reg export" (UTF-16) because "reg query" answers in the console
     * codepage, which mangles non-ASCII paths.
     *
     * @return the values, or null if the key does not exist or may not be read
     */
    private static Map<String, String> readKey(String key, List<String> notRead)
                    throws IOException, InterruptedException
    {
        Path file = Files.createTempFile("portfolio-uninstall-", ".reg");

        try
        {
            RegResult export = run("export", key, file.toString(), "/y");
            if (!export.succeeded())
            {
                notRead.add(key + ": " + export.output());
                return null;
            }

            return parseExport(decodeExport(Files.readAllBytes(file)));
        }
        finally
        {
            Files.deleteIfExists(file);
        }
    }

    /**
     * @return the release such as 0.90.1, or null if the version is not one
     */
    /* package */ static String releaseOf(String version)
    {
        if (version == null)
            return null;

        Matcher matcher = RELEASE.matcher(version.trim());
        return matcher.matches() ? matcher.group("release") : null;
    }

    /* package */ static boolean belongsToApplication(String unitId)
    {
        return unitId != null
                        && (unitId.equals(APPLICATION_NAMESPACE) || unitId.startsWith(APPLICATION_NAMESPACE + "."));
    }

    private static void update(String key, String release) throws IOException, InterruptedException
    {
        RegResult result = run("add", key, "/v", DISPLAY_VERSION, "/t", "REG_SZ", "/d", release, "/f");

        if (result.succeeded())
        {
            PortfolioPlugin.info("Version of the Windows program list set to " + release + " (" + key + ")");
            return;
        }

        // e.g. a machine-wide key while not running elevated
        PortfolioPlugin.log("Could not set the version of the Windows program list (" + key + "): " + result.output());
    }

    // "reg export" writes UTF-16LE with a byte order mark
    /* package */ static String decodeExport(byte[] bytes)
    {
        int offset = bytes.length >= 2 && bytes[0] == (byte) 0xFF && bytes[1] == (byte) 0xFE ? 2 : 0;
        return new String(bytes, offset, bytes.length - offset, StandardCharsets.UTF_16LE);
    }

    /* package */ static Map<String, String> parseExport(String content)
    {
        Map<String, String> values = new LinkedHashMap<>();
        boolean inKey = false;

        for (String line : content.split("\\r?\\n"))
        {
            if (line.startsWith("["))
            {
                // the first section is the key, every further one a subkey
                if (inKey)
                    break;

                inKey = true;
                continue;
            }

            if (!inKey)
                continue;

            Matcher matcher = STRING_VALUE.matcher(line);
            if (matcher.matches())
                values.put(unescape(matcher.group("name")), unescape(matcher.group("data")));
        }

        return values;
    }

    private static String unescape(String text)
    {
        var result = new StringBuilder(text.length());

        for (int i = 0; i < text.length(); i++)
        {
            char c = text.charAt(i);
            if (c == '\\' && i + 1 < text.length())
                c = text.charAt(++i);
            result.append(c);
        }

        return result.toString();
    }

    /* package */ static boolean samePath(String left, String right)
    {
        return normalizePath(left).equals(normalizePath(right));
    }

    /* package */ static String normalizePath(String path)
    {
        String p = path.trim();

        // the installer writes the path with quotes around it
        if (p.length() >= 2 && p.charAt(0) == '"' && p.charAt(p.length() - 1) == '"')
            p = p.substring(1, p.length() - 1).trim();

        p = p.replace('/', '\\');

        while (p.endsWith("\\"))
            p = p.substring(0, p.length() - 1);

        return p.toLowerCase(Locale.ROOT);
    }

    private static RegResult run(String... arguments) throws IOException, InterruptedException
    {
        var command = new ArrayList<String>();
        command.add(regUtility());
        command.addAll(Arrays.asList(arguments));

        var builder = new ProcessBuilder(command);
        builder.redirectErrorStream(true);

        var process = builder.start();

        // drain in parallel: a full pipe blocks reg.exe and defeats the timeout
        var output = new ByteArrayOutputStream();
        var reader = new Thread(() -> drain(process, output), "registry utility output");
        reader.setDaemon(true);
        reader.start();

        try
        {
            if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS))
            {
                process.destroyForcibly();
                throw new IOException("registry utility did not finish");
            }
        }
        catch (InterruptedException e)
        {
            process.destroyForcibly();
            throw e;
        }

        // bounded: a child process of reg.exe may keep the pipe open
        reader.join(TimeUnit.SECONDS.toMillis(READER_TIMEOUT_SECONDS));

        if (reader.isAlive())
            process.getInputStream().close();

        // for the log only; the values come from the exported file
        return new RegResult(process.exitValue(),
                        new String(output.toByteArray(), Charset.defaultCharset()).trim());
    }

    private static void drain(Process process, ByteArrayOutputStream output)
    {
        try (var in = process.getInputStream())
        {
            in.transferTo(output);
        }
        catch (IOException e)
        {
            // keep what was read until then
        }
    }

    // an absolute path, independent of the PATH of whoever started us
    private static String regUtility()
    {
        String systemRoot = System.getenv("SystemRoot");
        if (systemRoot != null)
        {
            File file = new File(systemRoot, "System32\\reg.exe");
            if (file.isFile())
                return file.getAbsolutePath();
        }

        return "reg.exe";
    }

    private static boolean isWindows()
    {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows");
    }

    private record RegResult(int exitCode, String output)
    {
        public boolean succeeded()
        {
            return exitCode == 0;
        }
    }
}
