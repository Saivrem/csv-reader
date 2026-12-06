package org.dustyroom.csvreader.reader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CoderResult;

/** Delivers decoded characters before reporting an error later in the same input buffer. */
final class DecodedInput {
    private final InputStream input;
    private final CharsetDecoder decoder;
    private final ByteBuffer bytes = ByteBuffer.allocate(8192);
    private final CharBuffer characters = CharBuffer.allocate(8192);

    private CoderResult result = CoderResult.UNDERFLOW;
    private IOException sourceFailure;
    private boolean endOfInput;
    private boolean flushing;
    private boolean finished;

    DecodedInput(InputStream input, Charset charset) {
        this.input = input;
        decoder = charset.newDecoder();
        bytes.flip();
        characters.flip();
    }

    int read() throws IOException {
        while (!characters.hasRemaining()) {
            if (result.isError()) {
                result.throwException();
            }
            if (finished) {
                return -1;
            }

            if (!endOfInput && result.isUnderflow()) {
                if (sourceFailure != null) {
                    throw sourceFailure;
                }
                try {
                    refillBytes();
                } catch (IOException e) {
                    sourceFailure = e;
                    throw e;
                }
            }

            characters.clear();
            if (flushing) {
                result = decoder.flush(characters);
                finished = result.isUnderflow();
            } else {
                result = decoder.decode(bytes, characters, endOfInput);
                flushing = endOfInput && result.isUnderflow();
            }
            characters.flip();
        }
        return characters.get();
    }

    private void refillBytes() throws IOException {
        bytes.compact();
        int count = input.read(bytes.array(), bytes.position(), bytes.remaining());
        if (count == -1) {
            endOfInput = true;
        } else {
            bytes.position(bytes.position() + count);
        }
        bytes.flip();
    }
}
