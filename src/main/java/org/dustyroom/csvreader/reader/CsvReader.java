package org.dustyroom.csvreader.reader;

import org.dustyroom.csvreader.exceptions.CsvReadingException;
import org.dustyroom.csvreader.exceptions.CsvReadingExceptionFactory;
import org.dustyroom.csvreader.exceptions.LineIsTooLongException;
import org.dustyroom.csvreader.helpers.Cause;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.dustyroom.csvreader.helpers.Constants.CR;
import static org.dustyroom.csvreader.helpers.Constants.LF;

public class CsvReader implements AutoCloseable {

    private final CsvReadingExceptionFactory EXCEPTION_FACTORY = CsvReadingExceptionFactory.getInstance();
    private final InputStream input;
    private final Reader decodedInput;
    private boolean skipInitialBom;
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

    /** Reads each input byte as a character with the same numeric value. */
    public CsvReader(InputStream input, Character delimiter, Character enclosure, Character escape) {
        this(input, null, delimiter, enclosure, escape);
    }

    /**
     * Reads CSV using the supplied charset. A null charset selects byte-wise reading.
     * Malformed and unmappable input raises an IOException during reading.
     */
    public CsvReader(InputStream input, Charset charset, Character delimiter, Character enclosure, Character escape) {
        this.input = input;
        this.decodedInput = charset == null ? null : new BufferedReader(new InputStreamReader(input, charset.newDecoder()));
        // The UTF-16 decoder itself consumes its byte-order mark.
        this.skipInitialBom = StandardCharsets.UTF_8.equals(charset)
                || StandardCharsets.UTF_16LE.equals(charset) || StandardCharsets.UTF_16BE.equals(charset);
        this.DELIMITER = delimiter;
        this.ENCLOSURE = enclosure;
        this.ESCAPE = escape;
        this.SAME_ENC_ESC = matches(enclosure, escape);
    }

    private int readCharacter() throws IOException {
        if (decodedInput == null) {
            return input.read();
        }

        int value = decodedInput.read();
        if (skipInitialBom) {
            skipInitialBom = false;
            if (value == 0xFEFF) {
                return decodedInput.read();
            }
        }
        return value;
    }

    private static boolean matches(Character character, Character symbol) {
        return symbol != null && symbol.equals(character);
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
            int read = readCharacter();
            isEOF = read == -1;

            nextCharacter = isEOF ? null : (char) read;

            if (notEnclosedCRLF()) {
                // Saves next char that is already read into buffer so it won't be nullified in next iteration
                bufferedCharacter = nextCharacter;
                break;
            }

            if (isCR(currentCharacter)) {
                // CR Symbol is skipped if not in enclosed field
                charStep();
                if (isEOF) {
                    break;
                }
                continue;
            }

            routeCurrentChar();
            overflowValidation();
            charStep();

            if (isLF(currentCharacter) || isEOF) {

                // State change in case it is internal LF
                if (matches(previousCharacter, ENCLOSURE) && isLF(currentCharacter)) {
                    enclosedField = false;
                }
                if (matches(currentCharacter, ENCLOSURE) && enclosedField) {
                    enclosedField = false;
                }

                // Pure EOF or LF
                break;
            }
        }

        if (!isEOF && enclosedField && !matches(currentCharacter, ENCLOSURE)) {
            cell.append(currentCharacter);
            charStep();
            readRow();
        }

        if (matches(previousCharacter, DELIMITER) || !cell.isEmpty()) {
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
        return CR.equals(character);
    }

    private boolean isLF(Character character) {
        return LF.equals(character);
    }

    private void routeCurrentChar() throws CsvReadingException {
        if (matches(currentCharacter, DELIMITER)) {
            processDelimiter();
        } else if (matches(currentCharacter, ENCLOSURE)) {
            processEnclosureSymbol();
        } else if (matches(currentCharacter, ESCAPE)) {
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
            } else if (matches(nextCharacter, DELIMITER) || isLF(nextCharacter) || isCR(nextCharacter)) {
                enclosedField = false;
            } else if (isEOF) {
                appendCell();
            } else {
                throw EXCEPTION_FACTORY.getException(Cause.ENCLOSURE, getLog());
            }
        } else {
            if (previousCharacter == null || matches(previousCharacter, DELIMITER)) {
                enclosedField = true;
            } else {
                throw EXCEPTION_FACTORY.getException(Cause.ENCLOSURE, getLog());
            }
        }
    }

    private void processEscapeSymbol() {
        if (!escapeActive && (matches(nextCharacter, ESCAPE) || matches(nextCharacter, ENCLOSURE))) {
            escapeActive = true;
        } else if (matches(previousCharacter, ESCAPE) && escapeActive) {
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
        return escapeActive = (matches(nextCharacter, ESCAPE) && matches(currentCharacter, ESCAPE));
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

        int read = readCharacter();
        if (read == -1) {
            isEOF = true;
            return false;
        }
        bufferedCharacter = (char) read;
        return true;
    }

    @Override
    public void close() throws IOException {
        if (decodedInput == null) {
            input.close();
        } else {
            decodedInput.close();
        }
    }
}
