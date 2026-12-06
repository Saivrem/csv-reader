package org.dustyroom.csvreader.exceptions;

import org.dustyroom.csvreader.helpers.Cause;
import org.dustyroom.csvreader.reader.ExceptionLog;

public class CsvReadingExceptionFactory {

    private static CsvReadingExceptionFactory instance;

    private CsvReadingExceptionFactory() {
    }

    public static CsvReadingExceptionFactory getInstance() {
        if (instance == null) {
            instance = new CsvReadingExceptionFactory();
        }
        return instance;
    }

    public CsvReadingException getException(Cause cause, ExceptionLog log) {
        return switch (cause) {
            case ENCLOSURE -> new EnclosureCharacterException(log);
            case COLUMNS -> new ColumnNumberException(log);
            case LARGE_LINE -> new LineIsTooLongException(log);
        };
    }
}
