package org.dustyroom.csvreader.reader;

import org.dustyroom.csvreader.exceptions.CsvReadingException;
import org.dustyroom.csvreader.exceptions.CsvReadingExceptionFactory;
import org.dustyroom.csvreader.exceptions.LineIsTooLongException;
import org.dustyroom.csvreader.helpers.Cause;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import static org.dustyroom.csvreader.helpers.Constants.CR;
import static org.dustyroom.csvreader.helpers.Constants.LF;

public class CsvReader implements AutoCloseable {

    private final CsvReadingExceptionFactory EXCEPTION_FACTORY = CsvReadingExceptionFactory.getInstance();
    private final InputStream READER;
    private final Character DELIMITER;
    private final Character ESCAPE;
    private final Character ENCLOSURE;

    private final boolean SAME_ENC_ESC;

    protected int rowsProcessed = 1;
    private int overflowProtection = 0;
    private int symmetryCheck = 0;
    private Character bufferedCharacter;
    private Character previousCharacter;
    private Character currentCharacter;
    private Character nextCharacter;
    private StringBuilder cell;
    private List<String> row;


    private boolean enclosedField = false;
    private boolean escapeActive = false;
    private boolean isEOF = false;

    /**
     * Constructor
     *
     * @param READER    InputStream object of text to read
     * @param delimiter delimiting character
     * @param enclosure text enclosure, could be null
     * @param escape    escape char, could be null
     */
    public CsvReader(InputStream READER, Character delimiter, Character enclosure, Character escape) {
        this.DELIMITER = delimiter;
        this.READER = READER;
        this.ENCLOSURE = enclosure;
        this.ESCAPE = escape;
        this.SAME_ENC_ESC = enclosure == escape;
    }

    public List<String> readRow() throws CsvReadingException, IOException {
        if (!hasNext()) {
            return List.of();
        }

        if (!enclosedField) {
            prepareFields();
        }

        currentCharacter = bufferedCharacter;
        bufferedCharacter = null;

        while (true) {
            int read = READER.read();
            isEOF = read == -1;

            nextCharacter = (char) read;

            if (notEnclosedCRLF()) {
                // Saves next char that is already read into buffer so it won't be nullified in next iteration
                bufferedCharacter = nextCharacter;
                break;
            }

            if (isCR(currentCharacter)) {
                // CR Symbol is skipped if not in enclosed field
                charStep();
                continue;
            }

            routeCurrentChar();
            overflowValidation();
            charStep();

            if (isLF(currentCharacter) || isEOF) {

                // State change in case it is internal LF
                if (previousCharacter == ENCLOSURE && isLF(currentCharacter)) {
                    enclosedField = false;
                }
                if (currentCharacter == ENCLOSURE && enclosedField) {
                    enclosedField = false;
                }

                // Pure EOF or LF
                break;
            }
        }

        if (!isEOF && enclosedField && currentCharacter != ENCLOSURE) {
            cell.append(currentCharacter);
            charStep();
            readRow();
        }

        if (previousCharacter == DELIMITER || !cell.isEmpty()) {
            appendCell();
        }

        try {
            validateStructure();
        } catch (CsvReadingException e) {
            e.getCustomMessage();
        }

        return row;
    }

    private boolean notEnclosedCRLF() {
        return isCR(previousCharacter) && isLF(currentCharacter) && !enclosedField;
    }

    private boolean isCR(Character character) {
        return CR == character;
    }

    private boolean isLF(Character character) {
        return LF == character;
    }

    private void routeCurrentChar() throws CsvReadingException {
        if (currentCharacter == DELIMITER) {
            processDelimiter();
        } else if (currentCharacter == ENCLOSURE) {
            processEnclosureSymbol();
        } else if (currentCharacter == ESCAPE) {
            processEscapeSymbol();
        } else {
            cell.append(currentCharacter);
        }
    }

    private void processDelimiter() {
        if (!enclosedField) {
            appendCell();
        } else {
            cell.append(currentCharacter);
        }
    }

    private void processEnclosureSymbol() throws CsvReadingException {
        if (enclosedField) {
            if (SAME_ENC_ESC && !escapeActive && checkEscape()) {
                return;
            }
            if (escapeActive) {
                processEscapeSymbol();
            } else if (nextCharacter == DELIMITER || nextCharacter == LF || nextCharacter == CR) {
                enclosedField = false;
            } else if (isEOF) {
                appendCell();
            } else {
                throw EXCEPTION_FACTORY.getException(Cause.ENCLOSURE, getLog());
            }
        } else {
            if (previousCharacter == null || previousCharacter == DELIMITER) {
                enclosedField = true;
            } else {
                throw EXCEPTION_FACTORY.getException(Cause.ENCLOSURE, getLog());
            }
        }
    }

    private void processEscapeSymbol() {
        if (!escapeActive && (nextCharacter == ESCAPE || nextCharacter == ENCLOSURE)) {
            escapeActive = true;
        } else if (previousCharacter == ESCAPE && escapeActive) {
            escapeActive = false;
            cell.append(currentCharacter);
        }
    }

    private void overflowValidation() throws CsvReadingException {
        if (overflowProtection <= LineIsTooLongException.LINE_LIMIT_SIZE) {
            overflowProtection++;
        } else {
            throw EXCEPTION_FACTORY.getException(Cause.LARGE_LINE, getLog());
        }
    }

    private void validateStructure() throws CsvReadingException {
        int rowSize = row.size();
        if (symmetryCheck == 0) {
            symmetryCheck = rowSize;
        } else if (symmetryCheck != rowSize) {
            throw EXCEPTION_FACTORY.getException(Cause.COLUMNS, getLog());
        }
        rowsProcessed++;
    }

    private boolean checkEscape() {
        return escapeActive = (nextCharacter == ESCAPE && currentCharacter == ESCAPE);
    }

    private void charStep() {
        previousCharacter = currentCharacter;
        currentCharacter = nextCharacter;
    }

    private void appendCell() {
        row.add(cell.toString());
        cell = new StringBuilder();
    }

    private void prepareFields() {
        overflowProtection = 0;
        row = new ArrayList<>();
        cell = new StringBuilder();
        currentCharacter = null;
        previousCharacter = null;
        nextCharacter = null;
    }

    private ExceptionLog getLog() {
        return new ExceptionLog(rowsProcessed, overflowProtection, row);
    }

    /**
     * Checks whether more input remains to be parsed.
     *
     * <p>Repeated calls do not skip data. This method may block while reading
     * from the input stream.
     *
     * @return {@code true} if input remains, or {@code false} at end of stream
     * @throws IOException if reading from the input stream fails
     */
    public boolean hasNext() throws IOException {
        if (isEOF) {
            return false;
        }
        if (bufferedCharacter != null) {
            return true;
        }

        int read = READER.read();
        if (read == -1) {
            isEOF = true;
            return false;
        }
        bufferedCharacter = (char) read;
        return true;
    }

    @Override
    public void close() throws IOException {
        READER.close();
    }
}
