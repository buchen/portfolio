package name.abuchen.portfolio.snapshot.trades;

import java.time.LocalDate;

/* package */interface FundTransferCarriedTransaction
{
    LocalDate getAcquisitionDate();

    String getSourceTransactionUUID();
}
