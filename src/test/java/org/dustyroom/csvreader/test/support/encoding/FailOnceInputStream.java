package org.dustyroom.csvreader.test.support.encoding;

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;

final class FailOnceInputStream extends FileInputStream {
    private boolean failed;

    FailOnceInputStream(String path) throws FileNotFoundException {
        super(path);
    }

    @Override
    public int read(byte[] bytes, int offset, int length) throws IOException {
        if (!failed) {
            failed = true;
            throw new IOException("Interrupted source read");
        }
        return super.read(bytes, offset, length);
    }
}
