package org.dustyroom.csvreader.exceptions;

import org.dustyroom.csvreader.reader.ExceptionLog;

public class EnclosureCharacterException extends CsvReadingException {
    protected EnclosureCharacterException(ExceptionLog log) {
        super(log);
    }
}
