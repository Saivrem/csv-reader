package org.dustyroom.csvreader.test.support.encoding;

import org.dustyroom.csvreader.exceptions.CsvReadingException;
import org.dustyroom.csvreader.reader.CsvReader;
import org.dustyroom.csvreader.test.BaseIT;
import org.junit.jupiter.api.Assertions;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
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

    protected void loadAndAssertRowsBeforeError(String input, String encoding, String result) throws IOException, CsvReadingException {
        List<List<String>> expected = loadListOfExpectedResults(DIRECTORY + result + ".json");
        try (FileInputStream stream = new FileInputStream(resolvePath(DIRECTORY + input + ".csv"));
             CsvReader reader = new CsvReader(stream, Charset.forName(encoding), ',', '"', null)) {
            for (List<String> row : expected) {
                Assertions.assertTrue(reader.hasNext());
                Assertions.assertEquals(row, reader.readRow());
            }
            Assertions.assertThrows(IOException.class, reader::readRow);
        }
    }

    protected void loadAndAssertSourceFailure(String input) throws IOException {
        try (FailOnceInputStream stream = new FailOnceInputStream(resolvePath(DIRECTORY + input + ".csv"));
             CsvReader reader = new CsvReader(stream, StandardCharsets.UTF_8, ',', '"', null)) {
            IOException failure = Assertions.assertThrows(IOException.class, reader::hasNext);
            Assertions.assertSame(failure, Assertions.assertThrows(IOException.class, reader::readRow));
            Assertions.assertSame(failure, Assertions.assertThrows(IOException.class, reader::hasNext));
        }
    }

    private CsvReader open(String input, String encoding) throws IOException {
        Charset charset = Charset.forName(encoding);
        return new CsvReader(new SingleByteInputStream(resolvePath(DIRECTORY + input + ".csv")),
                charset, '；', '《', '※');
    }
}
