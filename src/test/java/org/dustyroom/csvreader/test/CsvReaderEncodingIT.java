package org.dustyroom.csvreader.test;

import org.dustyroom.csvreader.exceptions.CsvReadingException;
import org.dustyroom.csvreader.test.model.NameDTO;
import org.dustyroom.csvreader.test.support.encoding.EncodingFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class CsvReaderEncodingIT extends EncodingFixture {
    @ParameterizedTest(name = "{0} with {1}")
    @CsvFileSource(resources = "/base_parser/encoding/rows.txt")
    void shouldReadDecodedRows(String input, String encoding, String result) throws IOException, CsvReadingException {
        loadAndAssertDecoded(input, encoding, result);
    }

    @ParameterizedTest(name = "{0} with {1}")
    @CsvFileSource(resources = "/base_parser/encoding/errors.txt")
    void shouldReportInvalidInput(String input, String encoding) throws IOException {
        loadAndAssertInvalid(input, encoding);
    }

    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/base_parser/encoding/invalidThirdRow.txt")
    void shouldReturnCompleteRowsBeforeDecodingError(String input, String encoding, String expected) throws IOException, CsvReadingException {
        loadAndAssertRowsBeforeError(input, encoding, expected);
    }

    @Test
    void shouldKeepReportingSourceReadFailure() throws IOException {
        loadAndAssertSourceFailure("utf8");
    }

    @Test
    void shouldKeepByteValuesWithoutCharset() {
        loadAndAssertMultiline("base_parser/encoding/legacy.json", "base_parser/encoding/legacy.csv");
    }

    @Test
    void shouldMapEncodedHeaderAndValues() {
        loadAndAssertMultipleMappings("mapping_parser/encoding/expected.json", "mapping_parser/encoding/input.csv",
                NameDTO.class, true, StandardCharsets.UTF_8);
    }
}
