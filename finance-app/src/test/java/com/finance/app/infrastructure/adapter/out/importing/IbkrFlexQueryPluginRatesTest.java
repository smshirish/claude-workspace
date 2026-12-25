package com.finance.app.infrastructure.adapter.out.importing;

import com.finance.app.application.service.ImportApplicationService;
import com.finance.app.application.service.ImportPluginRegistry;
import com.finance.app.domain.exception.InvalidFxPairConfigException;
import com.finance.app.domain.model.CurrencyPair;
import com.finance.app.domain.model.IbkrFxRate;
import com.finance.app.domain.model.importing.ImportDataType;
import com.finance.app.domain.model.importing.ImportError;
import com.finance.app.domain.model.importing.ParseResult;
import com.finance.app.domain.port.out.FxPairConfigRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.finance.app.testsupport.ImportDateFormatsFixture.dateFormats;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class IbkrFlexQueryPluginRatesTest {

    private static final String POSITIONS =
            "HEADER,POST,Symbol,Description,AssetClass,CurrencyPrimary,Quantity,CostBasisMoney,MarkPrice,PositionValue,FifoPnlUnrealized,ReportDate\n"
            + "DATA,POST,A,Desc,STK,USD,1,1,1,1,1,04/12/2026\n";
    private static final String RATE_HEADER = "HEADER,RATE,Date/Time,FromCurrency,ToCurrency,Rate\n";

    private final FxPairConfigRepository pairs = mock(FxPairConfigRepository.class);
    private IbkrFlexQueryPlugin sut;

    @BeforeEach
    void setUp() {
        given(pairs.load()).willReturn(List.of(new CurrencyPair("USD", "CHF"), new CurrencyPair("EUR", "CHF")));
        sut = new IbkrFlexQueryPlugin(dateFormats(), pairs);
    }

    private static String file(String... rateRows) {
        StringBuilder content = new StringBuilder(POSITIONS).append(RATE_HEADER);
        for (String row : rateRows) content.append("DATA,RATE,").append(row).append('\n');
        return content.toString();
    }

    private List<IbkrFxRate> rates(String content) {
        ParseResult parsed = sut.parse(content);
        assertThat(parsed.errors()).isEmpty();
        return sut.map(parsed).fxRates();
    }

    private static IbkrFxRate rate(String from, int day, String value) {
        return new IbkrFxRate(from, "CHF", LocalDate.of(2026, 12, day), new BigDecimal(value));
    }

    // T.RATE1
    @Test
    void parse_severalDatesOutOfOrder_keepsLatestDate() {
        assertThat(rates(file("02/12/2026,USD,CHF,0.81", "04/12/2026,USD,CHF,0.85", "03/12/2026,USD,CHF,0.83")))
                .containsExactly(rate("USD", 4, "0.85"));
    }

    // T.RATE1b
    @Test
    void parse_isoDates_keepsLatestDate() {
        assertThat(rates(file("2026-12-04,USD,CHF,0.85", "2026-12-02,USD,CHF,0.81")))
                .containsExactly(rate("USD", 4, "0.85"));
    }

    // T.RATE2
    @Test
    void parse_sameLatestDateTwice_laterRowWins() {
        assertThat(rates(file("04/12/2026,USD,CHF,0.81", "04/12/2026,USD,CHF,0.85")))
                .containsExactly(rate("USD", 4, "0.85"));
    }

    // T.RATE3
    @Test
    void parse_unlistedPairWithInvalidValues_ignoredWithoutError() {
        assertThat(rates(file("not-a-date,MXN,CHF,-1", "04/12/2026,MXN,CHF,abc", "04/12/2026,EUR,CHF,0.92")))
                .containsExactly(rate("EUR", 4, "0.92"));
    }

    // T.RATE4
    @Test
    void parse_invertedPair_doesNotSetConfiguredPair() {
        assertThat(rates(file("04/12/2026,CHF,USD,1.17"))).isEmpty();
    }

    // T.RATE5
    @Test
    void parse_noRateSection_noRatesNoErrorsPositionsKept() {
        ParseResult parsed = sut.parse(POSITIONS);

        assertThat(parsed.errors()).isEmpty();
        assertThat(parsed.rows()).hasSize(1);
        assertThat(sut.map(parsed).fxRates()).isEmpty();
    }

    // T.RATE6
    @ParameterizedTest
    @ValueSource(strings = {"Date/Time", "FromCurrency", "ToCurrency", "Rate"})
    void parse_rateHeaderMissingColumn_errorNamesColumn(String missing) {
        List<String> columns = new ArrayList<>(Arrays.asList("Date/Time", "FromCurrency", "ToCurrency", "Rate"));
        columns.remove(missing);

        ParseResult parsed = sut.parse(POSITIONS + "HEADER,RATE," + String.join(",", columns) + "\n");

        assertThat(parsed.errors()).extracting(ImportError::rowNumber, ImportError::column)
                .containsExactly(tuple(3, missing));
    }

    // T.RATE7
    @Test
    void parse_rateDataWithoutHeader_error() {
        ParseResult parsed = sut.parse(POSITIONS + "DATA,RATE,04/12/2026,USD,CHF,0.85\n");

        assertThat(parsed.errors()).extracting(ImportError::rowNumber, ImportError::column)
                .containsExactly(tuple(3, "RATE"));
    }

    // T.RATE8
    @ParameterizedTest
    @CsvSource({
            "2026/12/04,0.85,Date/Time",
            "31/02/2026,0.85,Date/Time",
            "04/12/2026,abc,Rate",
            "04/12/2026,0,Rate",
            "04/12/2026,-0.5,Rate"
    })
    void preview_invalidRowOfConfiguredPair_oneErrorAndNoPayload(String date, String value, String column) {
        var service = new ImportApplicationService(new ImportPluginRegistry(List.of(sut)), List.of());

        var pending = service.preview(ImportDataType.PORTFOLIO, file(date + ",USD,CHF," + value));

        assertThat(pending.preview().errors()).extracting(ImportError::rowNumber, ImportError::column)
                .containsExactly(tuple(4, column));
        assertThat(pending.domainPayload()).isNull();
    }

    // T.RATE9
    @Test
    void parse_extraEmptyTrailingColumns_accepted() {
        String content = POSITIONS
                + "HEADER,RATE,Date/Time,FromCurrency,ToCurrency,Rate,,,\n"
                + "DATA,RATE,04/12/2026,USD,CHF,0.85,,,\n";

        assertThat(rates(content)).containsExactly(rate("USD", 4, "0.85"));
    }

    // T.RATE10
    @Test
    void parse_noConfiguredPairs_noRatesButBrokenHeaderStillRejected() {
        given(pairs.load()).willReturn(List.of());

        assertThat(rates(file("bad,USD,CHF,abc"))).isEmpty();
        assertThat(sut.parse(POSITIONS + "HEADER,RATE,Date/Time,FromCurrency,ToCurrency\n").errors())
                .extracting(ImportError::column).containsExactly("Rate");
    }

    // T.RATE11
    @Test
    void parse_invalidPairConfig_fxRatesYamlError() {
        given(pairs.load()).willThrow(new InvalidFxPairConfigException("Invalid pair 'USD-CHF'"));

        ParseResult parsed = sut.parse(file("04/12/2026,USD,CHF,0.85"));

        assertThat(parsed.errors()).singleElement().satisfies(e -> {
            assertThat(e.rowNumber()).isZero();
            assertThat(e.column()).isEqualTo("FxRates.yaml");
            assertThat(e.message()).contains("USD-CHF");
        });
    }

    // T.RATE12
    @Test
    void parse_sampleFile_latestUsdAndEurRatesNoErrors() throws Exception {
        String sample = Files.readString(Path.of("e2e/sample_data/OpenPositionsFlexMyFInAppv1_sanitised.csv"));

        assertThat(rates(sample)).containsExactlyInAnyOrder(rate("USD", 4, "0.85257"), rate("EUR", 4, "0.92312"));
    }

    // T.RATE13
    @Test
    void parse_noArgPlugin_takesNoRates() {
        var noPairs = new IbkrFlexQueryPlugin(dateFormats());

        ParseResult parsed = noPairs.parse(file("04/12/2026,USD,CHF,0.85"));

        assertThat(parsed.errors()).isEmpty();
        assertThat(noPairs.map(parsed).fxRates()).isEmpty();
    }

    // T.RATE14
    @Test
    void constructor_acceptsPairRepository() {
        assertThat(new IbkrFlexQueryPlugin(dateFormats(), null)).isNotNull();
    }
}
