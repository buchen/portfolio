package name.abuchen.portfolio.datatransfer.pdf;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import org.eclipse.core.runtime.IProgressMonitor;

import name.abuchen.portfolio.Messages;
import name.abuchen.portfolio.PortfolioLog;
import name.abuchen.portfolio.datatransfer.DuplicatesWithinImport;
import name.abuchen.portfolio.datatransfer.Extractor;
import name.abuchen.portfolio.datatransfer.Extractor.Item;
import name.abuchen.portfolio.datatransfer.SecurityCache;
import name.abuchen.portfolio.model.Client;

public class PDFImportAssistant
{
    private final Client client;
    private final List<File> files;
    private final List<Extractor> extractors = new ArrayList<>();
    private final Map<File, PDFInputFile> failedInputFiles = new HashMap<>();
    private final Map<String, Extractor> labeledExtractors = new HashMap<>();

    public PDFImportAssistant(Client client, List<File> files)
    {
        this.client = client;
        this.files = distinctFiles(files);

        extractors.add(new ABNAMROGroupPDFExtractor(client));
        extractors.add(new AdvanziaBankPDFExtractor(client));
        extractors.add(new AJBellSecuritiesLimitedPDFExtractor(client));
        extractors.add(new AkfBankPDFExtractor(client));
        extractors.add(new ArkeaDirectBankPDFExtractor(client));
        extractors.add(new AudiBankPDFExtractor(client));
        extractors.add(new AustrianAnadiBankPDFExtractor(client));
        extractors.add(new AlpacCapitalPDFExtractor(client));
        extractors.add(new AlpianPDFExtractor(client));
        extractors.add(new ApoBankPDFExtractor(client));
        extractors.add(new AvivaPLCPDFExtractor(client));
        extractors.add(new AyvensBankPDFExtractor(client));
        extractors.add(new BaaderBankPDFExtractor(client));
        extractors.add(new Bank11PDFExtractor(client));
        extractors.add(new Bank99PDFExtractor(client));
        extractors.add(new BancoBilbaoVizcayaArgentariaPDFExtractor(client));
        extractors.add(new BankSLMPDFExtractor(client));
        extractors.add(new BarclaysBankIrelandPLCPDFExtractor(client));
        extractors.add(new BasellandschaftlicheKantonalbankPDFExtractor(client));
        extractors.add(new BawagAGPDFExtractor(client));
        extractors.add(new BigbankPDFExtractor(client));
        extractors.add(new BisonPDFExtractor(client));
        extractors.add(new BondoraCapitalPDFExtractor(client));
        extractors.add(new BourseDirectPDFExtractor(client));
        extractors.add(new BoursoBankPDFExtractor(client));
        extractors.add(new BSDEXPDFExtractor(client));
        extractors.add(new BundesschatzPDFExtractor(client));
        extractors.add(new C24BankGmbHPDFExtractor(client));
        extractors.add(new CetesDirectoPDFExtractor(client));
        extractors.add(new ChasePDFExtractor(client));
        extractors.add(new ComdirectPDFExtractor(client));
        extractors.add(new CommerzbankPDFExtractor(client));
        extractors.add(new CommSecPDFExtractor(client));
        extractors.add(new ComputersharePDFExtractor(client));
        extractors.add(new ConsorsbankPDFExtractor(client));
        extractors.add(new CreditMutuelAllianceFederalePDFExtractor(client));
        extractors.add(new CreditSuisseAGPDFExtractor(client));
        extractors.add(new CrowdestorPDFExtractor(client));
        extractors.add(new DABPDFExtractor(client));
        extractors.add(new DADATBankenhausPDFExtractor(client));
        extractors.add(new DebitumInvestmentsPDFExtractor(client));
        extractors.add(new DegiroPDFExtractor(client));
        extractors.add(new DekaBankPDFExtractor(client));
        extractors.add(new DeutscheBankPDFExtractor(client));
        extractors.add(new DirectaSimPDFExtractor(client));
        extractors.add(new Direkt1822BankPDFExtractor(client));
        extractors.add(new DkbPDFExtractor(client));
        extractors.add(new DreiBankenEDVPDFExtractor(client));
        extractors.add(new DZBankGruppePDFExtractor(client));
        extractors.add(new EasyBankAGPDFExtractor(client));
        extractors.add(new EbasePDFExtractor(client));
        extractors.add(new ErsteBankPDFExtractor(client));
        extractors.add(new EstateGuruPDFExtractor(client));
        extractors.add(new ETradePDFExtractor(client));
        extractors.add(new FidelityInternationalPDFExtractor(client));
        extractors.add(new FILFondbankPDFExtractor(client));
        extractors.add(new FindependentAGPDFExtractor(client));
        extractors.add(new FinecoBankPDFExtractor(client));
        extractors.add(new FinTechGroupBankPDFExtractor(client));
        extractors.add(new FirstradeSecuritiesIncPDFExtractor(client));
        extractors.add(new FondsdepotBankPDFExtractor(client));
        extractors.add(new FordMoneyPDFExtractor(client));
        extractors.add(new FreiburgerKantonalbankPDFExtractor(client));
        extractors.add(new GenoBrokerPDFExtractor(client));
        extractors.add(new GinmonPDFExtractor(client));
        extractors.add(new GladbacherBankAGPDFExtractor(client));
        extractors.add(new HargreavesLansdownPlcExtractor(client));
        extractors.add(new HelloBankPDFExtractor(client));
        extractors.add(new HypothekarbankLenzburgAGPDFExtractor(client));
        extractors.add(new INGDiBaPDFExtractor(client));
        extractors.add(new JTDirektbankPDFExtractor(client));
        extractors.add(new KBCGroupNVPDFExtractor(client));
        extractors.add(new KeytradeBankPDFExtractor(client));
        extractors.add(new KFintechPDFExtractor(client));
        extractors.add(new MerkurPrivatBankPDFExtractor(client));
        extractors.add(new MeDirectBankPlcPDFExtractor(client));
        extractors.add(new MLPBankingAGPDFExtractor(client));
        extractors.add(new ModenaEstoniaPDFExtractor(client));
        extractors.add(new MorganStanleyPDFExtractor(client));
        extractors.add(new N26BankAGPDFExtractor(client));
        extractors.add(new NeonSwitzerlandAGPDFExtractor(client));
        extractors.add(new NIBCBankPDFExtractor(client));
        extractors.add(new NordaxBankABPDFExtractor(client));
        extractors.add(new NorddeutscheLandesbankPDFExtractor(client));
        extractors.add(new OldenburgischeLandesbankAGPDFExtractor(client));
        extractors.add(new LGTBankPDFExtractor(client));
        extractors.add(new LibertyVorsorgeAGPDFExtractor(client));
        extractors.add(new LiechtensteinischeLBPDFExtractor(client));
        extractors.add(new LimeTradingCorpPDFExtractor(client));
        extractors.add(new OnvistaPDFExtractor(client));
        extractors.add(new OpenBankSAPDFExtractor(client));
        extractors.add(new OrangeBankPDFExtractor(client));
        extractors.add(new PictetCieGruppeSAPDFExtractor(client));
        extractors.add(new PostbankPDFExtractor(client));
        extractors.add(new PostfinancePDFExtractor(client));
        extractors.add(new QuestradeGroupPDFExtractor(client));
        extractors.add(new QuirinBankAGPDFExtractor(client));
        extractors.add(new RaiffeisenBankgruppePDFExtractor(client));
        extractors.add(new RaisinBankAGPDFExtractor(client));
        extractors.add(new RelaiPDFExtractor(client));
        extractors.add(new RenaultBankDirektPDFExtractor(client));
        extractors.add(new RevolutLtdPDFExtractor(client));
        extractors.add(new RobinhoodPDFExtractor(client));
        extractors.add(new SantanderConsumerBankPDFExtractor(client));
        extractors.add(new SaxoBankPDFExtractor(client));
        extractors.add(new SberbankEuropeAGPDFExtractor(client));
        extractors.add(new SBrokerPDFExtractor(client));
        extractors.add(new ScalableCapitalPDFExtractor(client));
        extractors.add(new SchelhammerCapitalBankAG(client));
        extractors.add(new SchwabPDFExtractor(client));
        extractors.add(new ScorePriorityIncPDFExtractor(client));
        extractors.add(new ScotiaCapitalIncPDFExtractor(client));
        extractors.add(new SelfWealthPDFExtractor(client));
        extractors.add(new SimpelPDFExtractor(client));
        extractors.add(new SolarisbankAGPDFExtractor(client));
        extractors.add(new StakeshopPtyLtdPDFExtractor(client));
        extractors.add(new StGallerKantonalbankPDFExtractor(client));
        extractors.add(new SunrisePDFExtractor(client));
        extractors.add(new SuresseDirektBankPDFExtractor(client));
        extractors.add(new SutorBankGmbHPDFExtractor(client));
        extractors.add(new SwisscardAECSPDFExtractor(client));
        extractors.add(new SwissquotePDFExtractor(client));
        extractors.add(new SydbankASPDFExtractor(client));
        extractors.add(new TargobankPDFExtractor(client));
        extractors.add(new ThurgauerKantonalbankPDFExtractor(client));
        extractors.add(new TigerBrokersPteLtdPDFExtractor(client));
        extractors.add(new TradegateAGPDFExtractor(client));
        extractors.add(new TradeRepublicPDFExtractor(client));
        extractors.add(new Trading212PDFExtractor(client));
        extractors.add(new TwinoPDFExtractor(client));
        extractors.add(new UBSAGBankingAGPDFExtractor(client));
        extractors.add(new UmweltbankAGPDFExtractor(client));
        extractors.add(new UnicreditPDFExtractor(client));
        extractors.add(new UpvestPDFExtractor(client));
        extractors.add(new VanguardGroupEuropePDFExtractor(client));
        extractors.add(new VBankAGPDFExtractor(client));
        extractors.add(new VDKBankNVPDFExtractor(client));
        extractors.add(new VolksbankWienPDFExtractor(client));
        extractors.add(new VolkswagenBankPDFExtractor(client));
        extractors.add(new VZVermoegenszentrumAGPDFExtractor(client));
        extractors.add(new WealthsimpleInvestmentsIncPDFExtractor(client));
        extractors.add(new WirBankPDFExtractor(client));
        extractors.add(new WitheBoxGmbHPDFExtractor(client));
        extractors.add(new WeberbankPDFExtractor(client));
        extractors.add(new ZuercherKantonalbankPDFExtractor(client));
    }

    public Map<Extractor, List<Item>> run(IProgressMonitor monitor, Map<File, List<Exception>> errors)
    {
        monitor.beginTask(Messages.PDFMsgExtracingFiles, files.size());

        Map<Extractor, List<Item>> itemsByExtractor = new HashMap<>();

        var securityCache = new SecurityCache(client);

        for (File file : files)
        {
            monitor.setTaskName(file.getName());

            try
            {
                // text files hold the text previously extracted from a PDF
                // document (used to debug the extractors without the original
                // document); they skip the PDF conversion and the fallbacks
                var isTextFile = PDFInputFile.isTextFile(file);

                var inputFile = isTextFile ? PDFInputFile.fromTextFile(file) : new PDFInputFile(file);

                if (!isTextFile)
                    inputFile.convertPDFtoText();

                var extracted = false;

                List<Exception> warnings = new ArrayList<>();
                for (Extractor extractor : extractors)
                {
                    var items = extractor.extract(securityCache, inputFile, warnings);

                    if (!items.isEmpty())
                    {
                        extracted = true;
                        markSourceKey(items, inputFile);
                        var key = lookupExtractor(extractor, inputFile);
                        itemsByExtractor.computeIfAbsent(key, e -> new ArrayList<Item>()).addAll(items);
                        break;
                    }
                }

                if (!extracted && !isTextFile)
                {
                    try
                    {
                        inputFile.convertLegacyPDFtoText();
                        for (Extractor extractor : extractors)
                        {
                            var items = extractor.extract(securityCache, inputFile, warnings);

                            if (!items.isEmpty())
                            {
                                extracted = true;
                                markSourceKey(items, inputFile);
                                var key = lookupExtractor(extractor, inputFile);
                                itemsByExtractor.computeIfAbsent(key, e -> new ArrayList<Item>()).addAll(items);
                                break;
                            }
                        }

                        if (extracted)
                        {
                            PortfolioLog.info("PDF successfully imported with PDFBox 1.8.x " + inputFile.getName()); //$NON-NLS-1$
                        }
                    }
                    catch (IOException ignore)
                    {
                        // ignore if the file cannot be read by PDFBox Version 1
                        PortfolioLog.error(ignore);
                    }
                }

                if (!extracted)
                {
                    Predicate<? super Exception> isNotUnsupportedOperation = e -> !(e instanceof UnsupportedOperationException);
                    var meaningfulExceptions = warnings.stream().filter(isNotUnsupportedOperation).toList();

                    errors.put(inputFile.getFile(), meaningfulExceptions.isEmpty() ? warnings : meaningfulExceptions);

                    // the legacy PDFBox 1 fallback above may have overwritten
                    // the text with the version 1 conversion; restore the
                    // PDFBox 3 text so the manual entry view (and any test
                    // cases derived from it) use the latest conversion
                    if (!isTextFile)
                        inputFile.convertPDFtoText();

                    if (inputFile.getText() != null)
                        failedInputFiles.put(inputFile.getFile(), inputFile);
                }
            }
            catch (IOException e)
            {
                errors.computeIfAbsent(file, f -> new ArrayList<>()).add(e);
            }

            monitor.worked(1);
        }

        // post processing
        itemsByExtractor.entrySet().forEach(e -> e.getKey().postProcessing(e.getValue()));

        securityCache.addMissingSecurityItems(itemsByExtractor);

        return itemsByExtractor;
    }

    /**
     * Marks the items with the absolute path of the input file. The source of
     * the transactions only contains the file name which is not unique if
     * files with the same name from different folders or ZIP archives are
     * imported. The path is used to detect duplicates between the files.
     */
    /* testing */ static void markSourceKey(List<Item> items, PDFInputFile inputFile)
    {
        var sourceKey = inputFile.getFile().getAbsolutePath();
        items.forEach(item -> item.setData(DuplicatesWithinImport.SOURCE_KEY, sourceKey));
    }

    /**
     * Removes repeated input files (same absolute path, e.g. a file selected
     * twice). Otherwise the transactions of both copies carry the same source
     * key, are considered to stem from one document and are not detected as
     * duplicates between the files.
     */
    /* testing */ static List<File> distinctFiles(List<File> files)
    {
        Set<Path> paths = new HashSet<>();
        return files.stream().filter(file -> paths.add(file.getAbsoluteFile().toPath().normalize())).toList();
    }

    public Map<File, PDFInputFile> getFailedInputFiles()
    {
        return failedInputFiles;
    }

    /**
     * Returns the extractor under which the extracted items are grouped. If
     * the extractor returns a document specific label (see
     * {@link AbstractPDFExtractor#getLabel(PDFInputFile)}), the items
     * are grouped per label. The import wizard creates one page per group and
     * remembers the target portfolio and account per label.
     */
    private Extractor lookupExtractor(Extractor extractor, PDFInputFile inputFile)
    {
        if (!(extractor instanceof AbstractPDFExtractor pdfExtractor))
            return extractor;

        var label = pdfExtractor.getLabel(inputFile);

        if (label == null || label.equals(extractor.getLabel()))
            return extractor;

        return labeledExtractors.computeIfAbsent(label, l -> new LabeledExtractor(extractor, l));
    }

    /**
     * Delegates to the original extractor but returns a document specific
     * label.
     */
    private static final class LabeledExtractor implements Extractor
    {
        private final Extractor delegate;
        private final String label;

        private LabeledExtractor(Extractor delegate, String label)
        {
            this.delegate = delegate;
            this.label = label;
        }

        @Override
        public String getLabel()
        {
            return label;
        }

        @Override
        public List<Item> extract(SecurityCache securityCache, InputFile file, List<Exception> errors)
        {
            return delegate.extract(securityCache, file, errors);
        }

        @Override
        public List<Item> extract(List<InputFile> files, List<Exception> errors)
        {
            return delegate.extract(files, errors);
        }

        @Override
        public void postProcessing(List<Item> items)
        {
            delegate.postProcessing(items);
        }
    }
}
