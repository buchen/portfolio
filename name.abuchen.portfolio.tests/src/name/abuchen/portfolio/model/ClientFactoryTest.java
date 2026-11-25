package name.abuchen.portfolio.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import org.eclipse.core.runtime.NullProgressMonitor;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import name.abuchen.portfolio.Messages;

@SuppressWarnings("nls")
public class ClientFactoryTest
{
    @Rule
    public TemporaryFolder tempFolder = new TemporaryFolder();

    @Test
    public void testGetFlagsForZipFile() throws IOException
    {
        var zipFile = tempFolder.newFile("test.zip");
        var flags = ClientFactory.getFlags(zipFile);

        assertEquals(EnumSet.of(SaveFlag.XML, SaveFlag.COMPRESSED), flags);
    }

    @Test
    public void testGetFlagsForZipFileCaseInsensitive() throws IOException
    {
        var zipFile = tempFolder.newFile("test.ZIP");
        var flags = ClientFactory.getFlags(zipFile);

        assertEquals(EnumSet.of(SaveFlag.XML, SaveFlag.COMPRESSED), flags);
    }

    @Test
    public void testGetFlagsForEncryptedPortfolio() throws IOException
    {
        var encryptedFile = tempFolder.newFile("test.portfolio");

        // Write encrypted signature (PORTFOLIO in bytes)
        try (var out = new FileOutputStream(encryptedFile))
        {
            out.write(new byte[] { 80, 79, 82, 84, 70, 79, 76, 73, 79 });
        }

        var flags = ClientFactory.getFlags(encryptedFile);
        assertEquals(EnumSet.of(SaveFlag.ENCRYPTED), flags);
    }

    @Test
    public void testGetFlagsForCompressedPortfolio() throws IOException
    {
        var compressedFile = tempFolder.newFile("test.portfolio");

        // Write ZIP signature (PK\x03\x04)
        try (var out = new FileOutputStream(compressedFile))
        {
            out.write(new byte[] { 80, 75, 3, 4 });
        }

        var flags = ClientFactory.getFlags(compressedFile);
        assertEquals(EnumSet.of(SaveFlag.COMPRESSED), flags);
    }

    @Test
    public void testGetFlagsForAribitraryPortfolio() throws IOException
    {
        var compressedFile = tempFolder.newFile("arbitrary.portfolio");

        // Write ZIP signature (PK\x03\x04)
        try (var out = new FileOutputStream(compressedFile))
        {
            out.write(new byte[] { 44, 45, 43, 46 });
        }

        var flags = ClientFactory.getFlags(compressedFile);
        assertEquals(EnumSet.of(SaveFlag.XML), flags);
    }

    @Test
    public void testGetFlagsForXmlFileWithoutIdReferences() throws IOException
    {
        var xmlFile = tempFolder.newFile("test.xml");

        try (var out = new FileOutputStream(xmlFile))
        {
            out.write("<client><version>123</version>".getBytes(StandardCharsets.UTF_8));
        }

        var flags = ClientFactory.getFlags(xmlFile);
        assertEquals(EnumSet.of(SaveFlag.XML), flags);
    }

    @Test
    public void testGetFlagsForXmlFileWithIdReferences() throws IOException
    {
        var xmlFile = tempFolder.newFile("test.xml");

        try (var out = new FileOutputStream(xmlFile))
        {
            out.write("<client id=\"123\">".getBytes(StandardCharsets.UTF_8));
        }

        var flags = ClientFactory.getFlags(xmlFile);
        assertTrue(flags.contains(SaveFlag.XML));
        assertTrue(flags.contains(SaveFlag.ID_REFERENCES));
    }

    @Test
    public void testGetFlagsForEmptyFile() throws IOException
    {
        var emptyFile = tempFolder.newFile("empty.dat");

        var flags = ClientFactory.getFlags(emptyFile);
        assertEquals(EnumSet.of(SaveFlag.XML), flags);
    }

    @Test
    public void testGetFlagsForFileWithoutExtension() throws IOException
    {
        var file = tempFolder.newFile("noextension");

        try (var out = new FileOutputStream(file))
        {
            out.write("<client><version>123</version>".getBytes(StandardCharsets.UTF_8));
        }

        var flags = ClientFactory.getFlags(file);
        assertEquals(EnumSet.of(SaveFlag.XML), flags);
    }

    @Test
    public void testGetFlagsForEncryptedFileWithoutExtension() throws IOException
    {
        var file = tempFolder.newFile("encrypted");

        // Write encrypted signature
        try (var out = new FileOutputStream(file))
        {
            out.write(new byte[] { 80, 79, 82, 84, 70, 79, 76, 73, 79 });
        }

        var flags = ClientFactory.getFlags(file);
        assertEquals(EnumSet.of(SaveFlag.ENCRYPTED), flags);
    }

    @Test
    public void testGetFlagsForCompressedFileWithoutExtension() throws IOException
    {
        var file = tempFolder.newFile("compressed");

        // Write ZIP signature
        try (var out = new FileOutputStream(file))
        {
            out.write(new byte[] { 80, 75, 3, 4 });
        }

        var flags = ClientFactory.getFlags(file);
        assertEquals(EnumSet.of(SaveFlag.COMPRESSED), flags);
    }

    @Test
    public void testGetFlagsForUnknownFileContent() throws IOException
    {
        var file = tempFolder.newFile("unknown.dat");

        // Write some random content that doesn't match any signature
        try (var out = new FileOutputStream(file))
        {
            out.write(new byte[] { 1, 2, 3, 4, 5 });
        }

        var flags = ClientFactory.getFlags(file);
        assertEquals(EnumSet.of(SaveFlag.XML), flags);
    }

    @Test
    public void testGetFlagsForUnknownShortFileContent() throws IOException
    {
        var file = tempFolder.newFile("unknown.dat");

        // Write some random content that doesn't match any signature
        try (var out = new FileOutputStream(file))
        {
            out.write(new byte[] { 1 });
        }

        var flags = ClientFactory.getFlags(file);
        assertEquals(EnumSet.of(SaveFlag.XML), flags);
    }

    @Test
    public void testGetFlagsForXmlFileWithIdReferencesInFallback() throws IOException
    {
        var file = tempFolder.newFile("unknown.dat");

        try (var out = new FileOutputStream(file))
        {
            out.write("<client id=\"1\"><version>123</version>".getBytes(StandardCharsets.UTF_8));
        }

        var flags = ClientFactory.getFlags(file);
        assertTrue(flags.contains(SaveFlag.XML));
        assertTrue(flags.contains(SaveFlag.ID_REFERENCES));
    }

    @Test
    public void testSaveBinaryWithoutUpdatedAt() throws IOException
    {
        var client = new Client();
        var security = new Security();
        security.setName("Security");
        security.setUpdatedAt(null);
        client.addSecurity(security);

        var file = new File(tempFolder.getRoot(), "client.portfolio");
        ClientFactory.saveAs(client, file, null, EnumSet.of(SaveFlag.BINARY, SaveFlag.COMPRESSED));

        var reloaded = ClientFactory.load(file, null, new NullProgressMonitor());
        assertNull(reloaded.getSecurities().get(0).getUpdatedAt());
    }

    @Test
    public void testNewObjectsKeepUpdatedAtThroughXmlAndBinary() throws IOException
    {
        var client = new Client();
        client.addSecurity(new Security("Security", "EUR"));
        client.addAccount(new Account("Account"));
        client.addPortfolio(new Portfolio("Portfolio"));
        var expected = updatedAt(client);
        assertFalse(expected.contains(null));

        var xml = new File(tempFolder.getRoot(), "client.xml");
        ClientFactory.saveAs(client, xml, null, EnumSet.of(SaveFlag.XML));
        var fromXml = ClientFactory.load(xml, null, new NullProgressMonitor());
        assertEquals(expected, updatedAt(fromXml));

        var binary = new File(tempFolder.getRoot(), "client.portfolio");
        ClientFactory.saveAs(fromXml, binary, null, EnumSet.of(SaveFlag.BINARY, SaveFlag.COMPRESSED));
        assertEquals(expected, updatedAt(ClientFactory.load(binary, null, new NullProgressMonitor())));
    }

    @Test
    public void testRejectFileFromNewerVersion() throws IOException
    {
        var newerVersion = Client.CURRENT_VERSION + 1;
        var expected = MessageFormat.format(Messages.MsgUnsupportedVersionClientFiled, newerVersion);
        var password = "secret".toCharArray();

        var flagsList = List.of(EnumSet.of(SaveFlag.XML), //
                        EnumSet.of(SaveFlag.XML, SaveFlag.COMPRESSED), //
                        EnumSet.of(SaveFlag.BINARY, SaveFlag.COMPRESSED), //
                        EnumSet.of(SaveFlag.BINARY, SaveFlag.ENCRYPTED));

        for (var flags : flagsList)
        {
            var client = new Client();
            client.setVersion(newerVersion);

            var encrypted = flags.contains(SaveFlag.ENCRYPTED);
            var file = new File(tempFolder.getRoot(), "client-" + flags.hashCode() + ".portfolio");
            ClientFactory.saveAs(client, file, encrypted ? password : null, flags);

            var exception = assertThrows(flags.toString(), IOException.class,
                            () -> ClientFactory.load(file, encrypted ? password : null, new NullProgressMonitor()));
            assertEquals(flags.toString(), expected, exception.getMessage());
        }
    }

    private static List<Instant> updatedAt(Client client)
    {
        return Stream.of(client.getSecurities().get(0).getUpdatedAt(), client.getAccounts().get(0).getUpdatedAt(),
                        client.getPortfolios().get(0).getUpdatedAt()).toList();
    }

    @Test
    public void testMigrationAddsPartialExemptionAttribute() throws IOException
    {
        var client = loadClientWithVersion(70, "<attributeTypes/>", Locale.GERMANY);

        var attribute = client.getSettings().getOptionalPartialExemptionAttributeType();
        assertTrue("partial exemption attribute must exist for files of version 70", attribute.isPresent());
        assertTrue(attribute.get().supports(Security.class));
        assertEquals("partialExemption", attribute.get().getId());
        assertEquals(AttributeType.PercentConverter.class.getName(),
                        attribute.get().getConverter().getClass().getName());
    }

    @Test
    public void testMigrationSkipsPartialExemptionAttributeOutsideGermany() throws IOException
    {
        var client = loadClientWithVersion(70, "<attributeTypes/>", Locale.forLanguageTag("de-AT"));

        assertFalse(client.getSettings().getOptionalPartialExemptionAttributeType().isPresent());
        assertEquals(Client.CURRENT_VERSION, client.getVersion());
    }

    @Test
    public void testPartialExemptionDefaultFollowsGermanLocale()
    {
        var defaultLocale = Locale.getDefault();
        try
        {
            var expectations = Map.of(Locale.GERMANY, true, Locale.GERMAN, true, Locale.forLanguageTag("en-DE"), true,
                            Locale.forLanguageTag("de-AT"), false, Locale.US, false);
            expectations.forEach((locale, expected) -> {
                Locale.setDefault(locale);
                assertEquals(locale.toLanguageTag(), expected.booleanValue(),
                                new Client().getSettings().getOptionalPartialExemptionAttributeType().isPresent());
            });
        }
        finally
        {
            Locale.setDefault(defaultLocale);
        }
    }

    @Test
    public void testMigrationDoesNotDuplicateExistingPartialExemptionAttribute() throws IOException
    {
        var client = loadClientWithVersion(70, "<attributeTypes><attribute-type>"
                        + "<id>partialExemption</id><name>Partial Exemption</name>"
                        + "<target>name.abuchen.portfolio.model.Security</target>"
                        + "<type>java.lang.Double</type>"
                        + "<converterClass>name.abuchen.portfolio.model.AttributeType$PercentConverter</converterClass>"
                        + "</attribute-type></attributeTypes>", Locale.GERMANY);

        assertEquals(1L, countAttributes(client, ClientSettings.PARTIAL_EXEMPTION_ATTRIBUTE_ID));
    }

    private Client loadClientWithVersion(int version, String settings, Locale locale) throws IOException
    {
        var xmlFile = tempFolder.newFile("old" + version + ".portfolio");

        try (var out = new FileOutputStream(xmlFile))
        {
            out.write(("<client><version>" + version + "</version><baseCurrency>EUR</baseCurrency>"
                            + "<settings><bookmarks/>" + settings + "</settings></client>")
                                            .getBytes(StandardCharsets.UTF_8));
        }

        var defaultLocale = Locale.getDefault();
        try
        {
            Locale.setDefault(locale);
            return ClientFactory.load(xmlFile, null, new NullProgressMonitor());
        }
        finally
        {
            Locale.setDefault(defaultLocale);
        }
    }

    private long countAttributes(Client client, String id)
    {
        return client.getSettings().getAttributeTypes().filter(t -> id.equals(t.getId())).count();
    }
}
