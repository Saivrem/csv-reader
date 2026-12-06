package org.dustyroom.csvreader.test.support.encoding;

import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;

class SingleByteInputStream extends FileInputStream {
    SingleByteInputStream(String path) throws FileNotFoundException {
        super(path);
    }

    @Override
    public int read(byte[] bytes, int offset, int length) throws IOException {
        return super.read(bytes, offset, Math.min(length, 1));
    }
}
