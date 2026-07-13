package kr.or.dev.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.io.ByteArrayInputStream;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class StorageService {

    private static final Set<String> UNSAFE_EXTENSIONS = Set.of("html", "htm", "xhtml", "svg");
    private static final Set<String> UNSAFE_CONTENT_TYPES = Set.of(
            "text/html",
            "application/xhtml+xml",
            "image/svg+xml"
    );
    private static final long MAX_RASTER_PIXELS = 16_000_000L;

    private final Path uploadRoot;
    private final Path profileImageRoot;

    public StorageService(
            @Value("${uploadFile.path:}") String uploadRoot,
            @Value("${profileImg.path:}") String profileImageRoot
    ) {
        this.uploadRoot = normalizedRoot(uploadRoot, "uploadFile.path");
        this.profileImageRoot = normalizedRoot(profileImageRoot, "profileImg.path");
    }

    public void store(String storedName, MultipartFile multipartFile, boolean inlineImage) {
        store(uploadRoot, storedName, multipartFile, inlineImage);
    }

    public void storeProfileImage(String storedName, MultipartFile multipartFile) {
        store(profileImageRoot, storedName, multipartFile, true);
    }

    public byte[] read(String storedName) {
        return read(uploadRoot, storedName);
    }

    public byte[] readProfileImage(String storedName) {
        return read(profileImageRoot, storedName);
    }

    public void delete(String storedName) {
        delete(uploadRoot, storedName);
    }

    public void deleteProfileImage(String storedName) {
        delete(profileImageRoot, storedName);
    }

    public void validateUpload(MultipartFile multipartFile, boolean inlineImage) {
        if (multipartFile == null || multipartFile.isEmpty()) {
            throw new IllegalArgumentException("A non-empty file is required");
        }
        validateOriginalName(multipartFile.getOriginalFilename());
        if (unsafeContentType(multipartFile.getContentType())
                || UNSAFE_EXTENSIONS.contains(extensionOf(multipartFile.getOriginalFilename()))) {
            throw new IllegalArgumentException("Unsafe file type");
        }
        if (inlineImage && rasterContentType(uploadBytes(multipartFile)).isEmpty()) {
            throw new IllegalArgumentException("Inline images must contain raster image bytes");
        }
    }

    public Optional<String> rasterContentType(byte[] bytes) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) {
                return Optional.empty();
            }
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return Optional.empty();
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                Optional<String> contentType = switch (format) {
                    case "png" -> Optional.of("image/png");
                    case "jpeg", "jpg" -> Optional.of("image/jpeg");
                    case "gif" -> Optional.of("image/gif");
                    default -> Optional.empty();
                };
                if (contentType.isEmpty()) {
                    return Optional.empty();
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_RASTER_PIXELS) {
                    return Optional.empty();
                }
                BufferedImage image = reader.read(0);
                return image != null && image.getWidth() > 0 && image.getHeight() > 0
                        ? contentType
                        : Optional.empty();
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException exception) {
            return Optional.empty();
        }
    }

    public String safeDownloadName(String originalName) {
        if (originalName == null || originalName.isBlank()
                || containsControlCharacter(originalName)
                || originalName.contains("/")
                || originalName.contains("\\")) {
            return "download";
        }
        return originalName.replace('"', '_');
    }

    public boolean hasCanonicalStoredName(String storedName) {
        try {
            return canonicalUuid(storedName).equals(storedName);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private void store(Path root, String storedName, MultipartFile multipartFile, boolean inlineImage) {
        validateUpload(multipartFile, inlineImage);
        byte[] content = uploadBytes(multipartFile);
        Path storedFile = resolve(root, storedName);
        try (SeekableByteChannel channel = Files.newByteChannel(
                storedFile,
                Set.<OpenOption>of(StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS)
        )) {
            ByteBuffer buffer = ByteBuffer.wrap(content);
            while (buffer.hasRemaining()) {
                channel.write(buffer);
            }
        } catch (IOException exception) {
            deleteCreatedFile(storedFile);
            throw new UncheckedIOException("Unable to store uploaded file", exception);
        }
    }

    private byte[] read(Path root, String storedName) {
        Path storedFile = resolve(root, storedName);
        try (SeekableByteChannel channel = Files.newByteChannel(
                storedFile,
                Set.<OpenOption>of(StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS)
        ); InputStream input = Channels.newInputStream(channel)) {
            return input.readAllBytes();
        } catch (IOException exception) {
            throw new IllegalArgumentException("Stored file is unavailable", exception);
        }
    }

    private void delete(Path root, String storedName) {
        Path storedFile = resolve(root, storedName);
        try {
            Files.deleteIfExists(storedFile);
        } catch (IOException exception) {
            throw new UncheckedIOException("Unable to delete stored file", exception);
        }
    }

    private Path resolve(Path configuredRoot, String storedName) {
        String canonicalStoredName = canonicalUuid(storedName);
        Path root = existingRoot(configuredRoot);
        Path storedFile = root.resolve(canonicalStoredName).normalize();
        if (!storedFile.getParent().equals(root) || !storedFile.startsWith(root)) {
            throw new IllegalArgumentException("Stored file escaped the configured root");
        }
        if (Files.isSymbolicLink(storedFile)) {
            throw new IllegalArgumentException("Stored file must not be a symbolic link");
        }
        return storedFile;
    }

    private Path existingRoot(Path configuredRoot) {
        try {
            Files.createDirectories(configuredRoot);
            if (Files.isSymbolicLink(configuredRoot)) {
                throw new IllegalArgumentException("Configured storage root must not be a symbolic link");
            }
            return configuredRoot.toRealPath(LinkOption.NOFOLLOW_LINKS);
        } catch (IOException exception) {
            throw new UncheckedIOException("Unable to initialize storage root", exception);
        }
    }

    private Path normalizedRoot(String configuredRoot, String propertyName) {
        if (configuredRoot == null || configuredRoot.isBlank()) {
            throw new IllegalStateException(propertyName + " must configure a storage root");
        }
        return Path.of(configuredRoot).toAbsolutePath().normalize();
    }

    private String canonicalUuid(String storedName) {
        if (storedName == null) {
            throw new IllegalArgumentException("Stored file name is required");
        }
        UUID uuid;
        try {
            uuid = UUID.fromString(storedName);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Stored file name must be a UUID", exception);
        }
        if (!uuid.toString().equals(storedName)) {
            throw new IllegalArgumentException("Stored file name must use a canonical UUID");
        }
        return storedName;
    }

    private void validateOriginalName(String originalName) {
        if (originalName == null || originalName.isBlank()
                || containsControlCharacter(originalName)
                || originalName.contains("/")
                || originalName.contains("\\")
                || originalName.contains("..")
                || Path.of(originalName).isAbsolute()) {
            throw new IllegalArgumentException("Unsafe original file name");
        }
    }

    private boolean unsafeContentType(String contentType) {
        if (contentType == null) {
            return false;
        }
        String normalized = contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT);
        return UNSAFE_CONTENT_TYPES.contains(normalized);
    }

    private String extensionOf(String originalName) {
        int extensionSeparator = originalName.lastIndexOf('.');
        if (extensionSeparator < 0 || extensionSeparator == originalName.length() - 1) {
            return "";
        }
        return originalName.substring(extensionSeparator + 1).toLowerCase(Locale.ROOT);
    }

    private boolean containsControlCharacter(String value) {
        return value.chars().anyMatch(character -> Character.isISOControl(character));
    }

    private byte[] uploadBytes(MultipartFile multipartFile) {
        try {
            return multipartFile.getBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException("Unable to read uploaded file", exception);
        }
    }

    private void deleteCreatedFile(Path storedFile) {
        try {
            Files.deleteIfExists(storedFile);
        } catch (IOException ignored) {
        }
    }
}
