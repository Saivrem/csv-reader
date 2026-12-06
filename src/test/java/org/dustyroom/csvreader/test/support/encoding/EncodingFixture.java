package org.dustyroom.csvreader.test.support.encoding;

import org.dustyroom.csvreader.exceptions.CsvReadingException;
import org.dustyroom.csvreader.reader.CsvReader;
import org.dustyroom.csvreader.test.BaseIT;
import org.junit.jupiter.api.Assertions;

import java.io.IOException;
import java.nio.charset.Charset;
import java.util.List;

public class EncodingFixture extends BaseIT {
    private static final String DIRECTORY = "base_parser/encoding/";

    protected void loadAndAssertDecoded(String input, String encoding, String result) throws IOException, CsvReadingException {
        List<List<String>> expected = loadListOfExpectedResults(DIRECTORY + result + ".json");
        try (CsvReader reader = open(input, encoding)) {
            Assertions.assertEquals(expected, readAllRows(reader));
            Assertions.assertEquals(List.of(), reader.readRow());
        }
    }

    protected void loadAndAssertInvalid(String input, String encoding) throws IOException {
        try (CsvReader reader = open(input, encoding)) {
            Assertions.assertThrows(IOException.class, () -> readAllRows(reader));
        }
    }

    private CsvReader open(String input, String encoding) throws IOException {
        Charset charset = Charset.forName(encoding);
        return new CsvReader(new SingleByteInputStream(resolvePath(DIRECTORY + input + ".csv")),
                charset, '；', '《', '※');
    }
}
