package run.halo.app.infra.utils;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.apache.tika.detect.DefaultDetector;
import org.apache.tika.detect.Detector;
import org.apache.tika.io.TikaInputStream;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.apache.tika.mime.MimeTypeException;
import org.apache.tika.mime.MimeTypes;
import org.apache.tika.parser.ParseContext;
import org.springframework.util.Assert;

@UtilityClass
public class FileTypeDetectUtils {

    private static final Detector detector = new DefaultDetector();

    /**
     * Detects the media type of the given document.
     *
     * <p>The type detection is based on the content of the given document stream and the name of the document.
     *
     * @param inputStream the document stream must not be null
     * @throws IOException if the stream can not be read
     */
    public static String detectMimeType(InputStream inputStream, String name) throws IOException {
        Assert.notNull(name, "The name of the document must not be null");
        var metadata = new Metadata();
        metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, name);
        return doDetectMimeType(inputStream, metadata);
    }

    /**
     * Detect mime type.
     *
     * @param inputStream input stream will be closed after detection, must not be null
     */
    public static String detectMimeType(InputStream inputStream) throws IOException {
        return doDetectMimeType(inputStream, new Metadata());
    }

    private static String doDetectMimeType(InputStream inputStream, Metadata metadata) throws IOException {
        Assert.notNull(inputStream, "The inputStream must not be null");
        try (var stream = (!inputStream.markSupported() ? new BufferedInputStream(inputStream) : inputStream)) {
            stream.mark(MimeTypes.getDefaultMimeTypes().getMinLength());
            try {
                return detector.detect(TikaInputStream.get(stream), metadata, new ParseContext())
                        .toString();
            } finally {
                stream.reset();
            }
        }
    }

    public static String detectFileExtension(String mimeType) throws MimeTypeException {
        MimeTypes mimeTypes = MimeTypes.getDefaultMimeTypes();
        return mimeTypes.forName(mimeType).getExtension();
    }

    public static List<String> detectFileExtensions(String mimeType) throws MimeTypeException {
        MimeTypes mimeTypes = MimeTypes.getDefaultMimeTypes();
        return mimeTypes.forName(mimeType).getExtensions();
    }

    /**
     * Get file extension from file name.
     *
     * <p>The obtained file extension is in lowercase and includes the dot, such as ".jpg".
     */
    public static String getFileExtension(String fileName) {
        Assert.notNull(fileName, "The fileName must not be null");
        int lastDot = fileName.lastIndexOf(".");
        if (lastDot > 0) {
            return fileName.substring(lastDot).toLowerCase();
        }
        return "";
    }

    /**
     * Recommend to use this method to verify whether the file extension matches the file type after matching the file
     * type to avoid XSS attacks such as bypassing detection by polyglot file.
     *
     * @param mimeType file mime type,such as "image/png"
     * @param fileName file name,such as "test.png"
     * @see <a href="https://github.com/halo-dev/halo/security/advisories/GHSA-99mc-ch53-pqh9">CVE Stored XSS</a>
     * @see <a href="https://github.com/halo-dev/halo/pull/7149">gh-7149</a>
     */
    public boolean isValidExtensionForMime(String mimeType, String fileName) {
        Assert.notNull(mimeType, "The mimeType must not be null");
        Assert.notNull(fileName, "The fileName must not be null");
        String fileExtension = getFileExtension(fileName);
        try {
            List<String> detectedExtByMime = detectFileExtensions(mimeType);
            return detectedExtByMime.stream().anyMatch(ext -> ext.equalsIgnoreCase(fileExtension));
        } catch (MimeTypeException e) {
            return false;
        }
    }
}
