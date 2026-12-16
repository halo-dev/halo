package run.halo.app.extension.index;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.GZIPOutputStream;
import java.util.zip.Inflater;
import java.util.zip.ZipException;

/**
 * Binary (GZIP-compressed) codec for {@link IndicesSnapshot}. Layout:
 *
 * <pre>
 * 4B magic 'HAIS' | 4B formatVersion | string checkpoint
 * 4B indexCount | per index: string name, string fingerprint, string keyType,
 *     4B nullKeyCount + string*, 4B entryCount + per entry: 4B keyPartCount + string*, 4B pkCount + string*
 * Strings use a 4B UTF-8 byte length followed by those bytes.
 * </pre>
 *
 * @since 2.26.0
 */
final class IndexSnapshotCodec {

    private static final int MAGIC = 0x48414953; // 'HAIS'

    private static final int FORMAT_VERSION = 3;

    /** Upper bound for every count field; anything larger is treated as corruption instead of allocated. */
    private static final int MAX_COUNT = 1 << 24; // 16_777_216

    // Enough for indexed request bodies while bounding allocation for malformed files.
    private static final int MAX_STRING_BYTES = 64 * 1024 * 1024;

    private IndexSnapshotCodec() {}

    static void write(IndicesSnapshot snapshot, OutputStream out) throws IOException {
        try (var data = new DataOutputStream(new GZIPOutputStream(out))) {
            var writer = new Writer(data);
            writer.writeInt(MAGIC);
            writer.writeInt(FORMAT_VERSION);
            writer.writeString(snapshot.checkpoint());
            writer.writeInt(snapshot.indices().size());
            for (var index : snapshot.indices()) {
                writer.writeString(index.name());
                writer.writeString(index.fingerprint());
                writer.writeString(index.keyType());
                writeEntries(writer, index);
            }
        }
    }

    static void write(OutputStream out, String checkpoint, Collection<? extends Index<?, ?>> indices)
            throws IOException {
        try (var data = new DataOutputStream(new GZIPOutputStream(out))) {
            var writer = new Writer(data);
            writer.writeInt(MAGIC);
            writer.writeInt(FORMAT_VERSION);
            writer.writeString(checkpoint);
            writer.writeInt(indices.size());
            for (var index : indices) {
                writer.writeString(index.getName());
                writer.writeString(index.getFingerprint());
                if (index instanceof SnapshotIndex snapshotIndex) {
                    writer.writeString(snapshotIndex.snapshotKeyType());
                    snapshotIndex.writeSnapshot(writer);
                } else {
                    var snapshot = index.dump();
                    writer.writeString(snapshot.keyType());
                    writeEntries(writer, snapshot);
                }
            }
        }
    }

    private static void writeEntries(Writer writer, IndexSnapshot snapshot) throws IOException {
        writer.writeInt(snapshot.nullKeys().size());
        for (var nullKey : snapshot.nullKeys()) {
            writer.writeString(nullKey);
        }
        writer.writeInt(snapshot.entries().size());
        for (var entry : snapshot.entries()) {
            writer.writeInt(entry.keyParts().size());
            for (var part : entry.keyParts()) {
                writer.writeString(part);
            }
            writer.writeInt(entry.primaryKeys().size());
            for (var primaryKey : entry.primaryKeys()) {
                writer.writeString(primaryKey);
            }
        }
    }

    static IndicesSnapshot read(InputStream in) throws IndexSnapshotCorruptedException {
        try (var reader = open(in)) {
            var checkpoint = reader.checkpoint();
            var indexCount = reader.indexCount();
            // Counts are untrusted: grow with decoded data instead of allocating from the header.
            var indices = new ArrayList<IndexSnapshot>(Math.min(indexCount, 1024));
            for (var i = 0; i < indexCount; i++) {
                var name = reader.readString();
                var fingerprint = reader.readString();
                var keyType = reader.readString();
                indices.add(readIndex(reader, name, fingerprint, keyType));
            }
            reader.finish();
            return new IndicesSnapshot(checkpoint, List.copyOf(indices));
        }
    }

    static IndexSnapshot readIndex(Reader reader, String name, String fingerprint, String keyType) {
        var nullKeyCount = reader.readCount();
        var nullKeys = new ArrayList<String>(Math.min(nullKeyCount, 1024));
        for (var i = 0; i < nullKeyCount; i++) {
            nullKeys.add(reader.readString());
        }
        var entryCount = reader.readCount();
        var entries = new ArrayList<IndexSnapshot.Entry>(Math.min(entryCount, 1024));
        for (var i = 0; i < entryCount; i++) {
            var partCount = reader.readCount();
            var keyParts = new ArrayList<String>(Math.min(partCount, 1024));
            for (var j = 0; j < partCount; j++) {
                keyParts.add(reader.readString());
            }
            var primaryKeyCount = reader.readCount();
            var primaryKeys = new ArrayList<String>(Math.min(primaryKeyCount, 1024));
            for (var j = 0; j < primaryKeyCount; j++) {
                primaryKeys.add(reader.readString());
            }
            entries.add(new IndexSnapshot.Entry(List.copyOf(keyParts), List.copyOf(primaryKeys)));
        }
        return new IndexSnapshot(name, fingerprint, keyType, List.copyOf(entries), List.copyOf(nullKeys));
    }

    static Reader open(InputStream in) {
        try {
            return new Reader(in);
        } catch (IndexSnapshotCorruptedException e) {
            throw e;
        } catch (EOFException e) {
            throw new IndexSnapshotCorruptedException("Truncated snapshot", e);
        } catch (IOException e) {
            throw new IndexSnapshotCorruptedException("Corrupted snapshot: " + e.getMessage(), e);
        }
    }

    static final class Writer {

        private final DataOutputStream data;

        private final Utf8Codec utf8 = new Utf8Codec();

        Writer(DataOutputStream data) {
            this.data = data;
        }

        void writeInt(int value) throws IOException {
            data.writeInt(value);
        }

        void writeString(String value) throws IOException {
            utf8.writeString(data, value);
        }
    }

    static final class Reader implements AutoCloseable {

        private final GzipInputStream source;

        private final DataInputStream data;

        private final Utf8Codec utf8 = new Utf8Codec();

        private final String checkpoint;

        private final int indexCount;

        private Reader(InputStream in) throws IOException {
            this.source = new GzipInputStream(in);
            try {
                this.data = new DataInputStream(source);
                if (data.readInt() != MAGIC) {
                    throw new IndexSnapshotCorruptedException("Bad magic");
                }
                if (data.readInt() != FORMAT_VERSION) {
                    throw new IndexSnapshotCorruptedException("Unsupported format version");
                }
                this.checkpoint = readString();
                this.indexCount = readCount();
            } catch (IOException | RuntimeException e) {
                try {
                    source.close();
                } catch (IOException closeError) {
                    e.addSuppressed(closeError);
                }
                throw e;
            }
        }

        String checkpoint() {
            return checkpoint;
        }

        int indexCount() {
            return indexCount;
        }

        int readCount() {
            var count = readInt();
            if (count < 0 || count > MAX_COUNT) {
                throw new IndexSnapshotCorruptedException("Invalid count: " + count);
            }
            return count;
        }

        private int readInt() {
            try {
                return data.readInt();
            } catch (EOFException e) {
                throw new IndexSnapshotCorruptedException("Truncated snapshot", e);
            } catch (IOException e) {
                throw new IndexSnapshotCorruptedException("Corrupted snapshot: " + e.getMessage(), e);
            }
        }

        String readString() {
            try {
                return utf8.readString(data);
            } catch (IndexSnapshotCorruptedException e) {
                throw e;
            } catch (EOFException e) {
                throw new IndexSnapshotCorruptedException("Truncated snapshot", e);
            } catch (IOException e) {
                throw new IndexSnapshotCorruptedException("Corrupted snapshot: " + e.getMessage(), e);
            }
        }

        void finish() {
            try {
                if (data.read() != -1) {
                    throw new IndexSnapshotCorruptedException("Trailing snapshot data");
                }
                source.verifyNoTrailingData();
            } catch (IndexSnapshotCorruptedException e) {
                throw e;
            } catch (EOFException e) {
                throw new IndexSnapshotCorruptedException("Truncated snapshot", e);
            } catch (IOException e) {
                throw new IndexSnapshotCorruptedException("Corrupted snapshot: " + e.getMessage(), e);
            }
        }

        @Override
        public void close() {
            try {
                data.close();
            } catch (IOException e) {
                throw new IndexSnapshotCorruptedException("Corrupted snapshot: " + e.getMessage(), e);
            }
        }
    }

    private static final class Utf8Codec {

        private final CharsetEncoder encoder = StandardCharsets.UTF_8
                .newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);

        private final CharsetDecoder decoder = StandardCharsets.UTF_8
                .newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);

        private ByteBuffer encoded = ByteBuffer.allocate(256);

        private CharBuffer decoded = CharBuffer.allocate(256);

        private byte[] readBuffer = new byte[256];

        private ByteBuffer readInput = ByteBuffer.wrap(readBuffer);

        void writeString(DataOutputStream data, String value) throws IOException {
            Objects.requireNonNull(value, "value");
            var chars = CharBuffer.wrap(value);
            encoder.reset();
            encoded.clear();
            while (true) {
                var result = encoder.encode(chars, encoded, true);
                if (result.isUnderflow()) {
                    break;
                }
                if (result.isOverflow()) {
                    growEncoded();
                } else {
                    result.throwException();
                }
            }
            while (true) {
                var result = encoder.flush(encoded);
                if (result.isUnderflow()) {
                    break;
                }
                if (result.isOverflow()) {
                    growEncoded();
                } else {
                    result.throwException();
                }
            }
            var length = encoded.position();
            if (length > MAX_STRING_BYTES) {
                throw new IOException("Snapshot string exceeds " + MAX_STRING_BYTES + " bytes");
            }
            data.writeInt(length);
            data.write(encoded.array(), 0, length);
        }

        private void growEncoded() throws IOException {
            if (encoded.capacity() >= MAX_STRING_BYTES + 4) {
                throw new IOException("Snapshot string exceeds " + MAX_STRING_BYTES + " bytes");
            }
            var capacity = (int) Math.min((long) encoded.capacity() * 2, (long) MAX_STRING_BYTES + 4);
            var larger = ByteBuffer.allocate(capacity);
            encoded.flip();
            larger.put(encoded);
            encoded = larger;
        }

        String readString(DataInputStream data) throws IOException {
            var length = data.readInt();
            if (length < 0 || length > MAX_STRING_BYTES) {
                throw new IndexSnapshotCorruptedException("Invalid string length: " + length);
            }
            if (length == 0) {
                return "";
            }
            if (readBuffer.length < length) {
                readBuffer = new byte[length];
                readInput = ByteBuffer.wrap(readBuffer);
            }
            data.readFully(readBuffer, 0, length);
            readInput.clear().limit(length);
            decoder.reset();
            decoded.clear();
            decode(length);
            flush(length);
            return new String(decoded.array(), 0, decoded.position());
        }

        private void decode(int maxCharacters) throws IOException {
            while (true) {
                var result = decoder.decode(readInput, decoded, true);
                if (result.isUnderflow()) {
                    return;
                }
                if (result.isOverflow()) {
                    growDecoded(maxCharacters);
                } else {
                    result.throwException();
                }
            }
        }

        private void flush(int maxCharacters) throws IOException {
            while (true) {
                var result = decoder.flush(decoded);
                if (result.isUnderflow()) {
                    return;
                }
                if (result.isOverflow()) {
                    growDecoded(maxCharacters);
                } else {
                    result.throwException();
                }
            }
        }

        private void growDecoded(int maxCharacters) {
            var capacity = Math.clamp((long) decoded.capacity() * 2, 1, Math.max(maxCharacters, 1));
            if (capacity <= decoded.capacity()) {
                capacity = decoded.capacity() + 1;
            }
            var larger = CharBuffer.allocate(capacity);
            decoded.flip();
            larger.put(decoded);
            decoded = larger;
        }
    }

    /** Strict single-member GZIP reader that validates the trailer and rejects trailing bytes. */
    private static final class GzipInputStream extends InputStream {

        private final InputStream in;

        private final Inflater inflater = new Inflater(true);

        private final CRC32 crc = new CRC32();

        private final byte[] input = new byte[8192];

        private final byte[] single = new byte[1];

        private int inputLength;

        private int pendingPosition;

        private int pendingLimit;

        private boolean finished;

        private boolean closed;

        GzipInputStream(InputStream in) throws IOException {
            this.in = in;
            try {
                readHeader();
            } catch (IOException | RuntimeException e) {
                try {
                    inflater.end();
                } catch (RuntimeException closeError) {
                    e.addSuppressed(closeError);
                }
                throw e;
            }
        }

        private void readHeader() throws IOException {
            if (readHeaderByte() != 0x1f || readHeaderByte() != 0x8b) {
                throw new ZipException("Not in GZIP format");
            }
            if (readHeaderByte() != 8) {
                throw new ZipException("Unsupported compression method");
            }
            var flags = readHeaderByte();
            skipHeaderBytes(6);
            if ((flags & 0x04) != 0) {
                var extraLength = readHeaderByte() | (readHeaderByte() << 8);
                skipHeaderBytes(extraLength);
            }
            if ((flags & 0x08) != 0) {
                while (readHeaderByte() != 0) {
                    // Skip the original file name.
                }
            }
            if ((flags & 0x10) != 0) {
                while (readHeaderByte() != 0) {
                    // Skip the file comment.
                }
            }
            if ((flags & 0x02) != 0) {
                skipHeaderBytes(2);
            }
        }

        private int readHeaderByte() throws IOException {
            var value = in.read();
            if (value == -1) {
                throw new EOFException("Unexpected end of GZIP header");
            }
            return value;
        }

        private void skipHeaderBytes(int count) throws IOException {
            for (var i = 0; i < count; i++) {
                readHeaderByte();
            }
        }

        @Override
        public int read() throws IOException {
            var count = read(single, 0, 1);
            return count == -1 ? -1 : single[0] & 0xff;
        }

        @Override
        public int read(byte[] destination, int offset, int length) throws IOException {
            Objects.checkFromIndexSize(offset, length, destination.length);
            if (length == 0) {
                return 0;
            }
            if (finished) {
                return -1;
            }
            try {
                while (true) {
                    if (inflater.finished()) {
                        finishMember();
                        return -1;
                    }
                    if (inflater.needsInput()) {
                        fillInput();
                        continue;
                    }
                    var count = inflater.inflate(destination, offset, length);
                    if (count > 0) {
                        crc.update(destination, offset, count);
                        return count;
                    }
                    if (inflater.finished()) {
                        finishMember();
                        return -1;
                    }
                    ensureProgress();
                }
            } catch (DataFormatException e) {
                throw new ZipException("Invalid GZIP data: " + e.getMessage());
            }
        }

        private void fillInput() throws IOException {
            var read = in.read(input);
            if (read == -1) {
                throw new EOFException("Unexpected end of GZIP stream");
            }
            inputLength = read;
            inflater.setInput(input, 0, read);
        }

        private void ensureProgress() throws ZipException {
            if (inflater.needsDictionary()) {
                throw new ZipException("Unsupported preset dictionary");
            }
            if (!inflater.needsInput()) {
                throw new ZipException("Unable to inflate GZIP stream");
            }
        }

        private void finishMember() throws IOException {
            var remaining = inflater.getRemaining();
            pendingPosition = inputLength - remaining;
            pendingLimit = inputLength;
            var expectedCrc = readTrailerInt();
            var expectedSize = readTrailerInt();
            if (expectedCrc != crc.getValue()) {
                throw new ZipException("Corrupt GZIP trailer");
            }
            if (expectedSize != (inflater.getBytesWritten() & 0xffffffffL)) {
                throw new ZipException("Corrupt GZIP trailer");
            }
            finished = true;
        }

        private int readTrailerByte() throws IOException {
            if (pendingPosition < pendingLimit) {
                return input[pendingPosition++] & 0xff;
            }
            var value = in.read();
            if (value == -1) {
                throw new EOFException("Unexpected end of GZIP trailer");
            }
            return value;
        }

        private long readTrailerInt() throws IOException {
            long value = readTrailerByte();
            value |= (long) readTrailerByte() << 8;
            value |= (long) readTrailerByte() << 16;
            value |= (long) readTrailerByte() << 24;
            return value;
        }

        void verifyNoTrailingData() throws IOException {
            if (!finished) {
                throw new ZipException("GZIP stream is not complete");
            }
            if (pendingPosition < pendingLimit || in.read() != -1) {
                throw new IndexSnapshotCorruptedException("Trailing snapshot data");
            }
        }

        @Override
        public void close() throws IOException {
            if (closed) {
                return;
            }
            closed = true;
            try {
                inflater.end();
            } finally {
                in.close();
            }
        }
    }
}

/** Thrown when an index snapshot file is corrupted or has an unsupported format. */
class IndexSnapshotCorruptedException extends RuntimeException {

    IndexSnapshotCorruptedException(String message) {
        super(message);
    }

    IndexSnapshotCorruptedException(String message, Throwable cause) {
        super(message, cause);
    }
}
