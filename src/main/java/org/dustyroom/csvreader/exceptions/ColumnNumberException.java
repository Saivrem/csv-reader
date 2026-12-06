package org.dustyroom.csvreader.exceptions;

import org.dustyroom.csvreader.reader.ExceptionLog;

public class ColumnNumberException extends CsvReadingException {
    protected ColumnNumberException(ExceptionLog log) {
        super(log);
        customMessage.append(log.row()).append("\n");
    }

}
