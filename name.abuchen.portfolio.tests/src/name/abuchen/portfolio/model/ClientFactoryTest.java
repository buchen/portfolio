package name.abuchen.portfolio.model;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Stream;

import org.eclipse.core.runtime.NullProgressMonitor;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.money.CurrencyUnit;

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
    public void testInvalidMultiplierInXmlIsResetToOne() throws IOException
    {
        var client = new Client();

        var zero = new Security("Zero", CurrencyUnit.EUR);
        zero.setMultiplier(new BigDecimal("7.25"));
        client.addSecurity(zero);

        var negative = new Security("Negative", CurrencyUnit.EUR);
        negative.setMultiplier(new BigDecimal("8.25"));
        client.addSecurity(negative);

        var xml = ClientTestUtilities.toString(client);
        assertTrue(xml.contains("<multiplier>7.25</multiplier>"));
        assertTrue(xml.contains("<multiplier>8.25</multiplier>"));

        xml = xml.replace("<multiplier>7.25</multiplier>", "<multiplier>0</multiplier>")
                        .replace("<multiplier>8.25</multiplier>", "<multiplier>-2</multiplier>");

        var loaded = ClientFactory.load(new StringReader(xml));

        assertEquals(BigDecimal.ONE, loaded.getSecurities().get(0).getMultiplier());
        assertEquals(BigDecimal.ONE, loaded.getSecurities().get(1).getMultiplier());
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
}
