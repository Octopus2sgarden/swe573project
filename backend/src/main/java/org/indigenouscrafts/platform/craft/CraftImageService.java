package org.indigenouscrafts.platform.craft;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.UUID;

import org.indigenouscrafts.platform.craft.dto.ImageResponse;
import org.indigenouscrafts.platform.storage.FileStorage;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** Uploads, serves (#35) and deletes (#34) craft photos. */
@Service
public class CraftImageService {

    static final int MAX_BYTES = 5 * 1024 * 1024;   // NFR-2.5
    static final int MAX_IMAGES_PER_CRAFT = 20;

    /** A photo file ready to send to the browser. */
    public record StoredImage(byte[] bytes, String contentType) {
    }

    private final CraftRepository craftRepository;
    private final CraftImageRepository imageRepository;
    private final FileStorage storage;

    public CraftImageService(CraftRepository craftRepository, CraftImageRepository imageRepository,
                             FileStorage storage) {
        this.craftRepository = craftRepository;
        this.imageRepository = imageRepository;
        this.storage = storage;
    }

    /**
     * Adds a photo to a craft. Only the craft's owner may add photos.
     * The first photo becomes the cover.
     */
    @Transactional
    public ImageResponse upload(Long craftId, MultipartFile file, String caption, String credit, Long userId) {
        Craft craft = craftRepository.findByIdAndStatus(craftId, Craft.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Craft not found."));
        if (!craft.isOwnedBy(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the person who added the craft can add photos.");
        }
        if (file == null || file.isEmpty()) {
            throw new InvalidCraftException("file", "Choose a photo.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new InvalidCraftException("file", "The photo is larger than 5 MB.");
        }
        if (caption != null && caption.length() > 200 || credit != null && credit.length() > 200) {
            throw new InvalidCraftException("caption", "Caption and credit can have at most 200 characters.");
        }

        byte[] bytes = readBytes(file);
        // We look at the first bytes of the file instead of trusting the file name or the
        // type the browser sends: a renamed .exe would still be rejected.
        String type = detectType(bytes);
        if (type == null) {
            throw new InvalidCraftException("file", "Only JPEG, PNG and WebP photos are allowed.");
        }

        long count = imageRepository.countByCraftId(craftId);
        if (count >= MAX_IMAGES_PER_CRAFT) {
            throw new InvalidCraftException("file", "A craft can have at most " + MAX_IMAGES_PER_CRAFT + " photos.");
        }

        // A random name: two photos called "plate.jpg" never overwrite each other.
        String key = "crafts/" + craftId + "/" + UUID.randomUUID() + extension(type);
        storage.save(key, bytes);

        CraftImage image = new CraftImage(craft, userId, key, type, bytes.length,
                trimToNull(caption), trimToNull(credit), count == 0, (int) count + 1);
        return ImageResponse.from(imageRepository.save(image));
    }

    /**
     * Deletes a photo of a craft (edit page, #34). Only the craft's owner may do it.
     * If it was the cover, the next photo becomes the cover, so the card never loses its picture.
     */
    @Transactional
    public void delete(Long imageId, Long userId) {
        CraftImage image = imageRepository.findById(imageId)
                .filter(i -> i.getCraft().getStatus() == Craft.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Photo not found."));
        if (!image.getCraft().isOwnedBy(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the person who added the craft can remove its photos.");
        }
        Long craftId = image.getCraft().getId();
        imageRepository.delete(image);
        // flush = run the DELETE now. Otherwise JPA would run the UPDATE below first, and for a
        // moment the craft would have two covers, which the database index does not allow.
        imageRepository.flush();
        if (image.isCover()) {
            imageRepository.findByCraftIdOrderBySortOrderAscIdAsc(craftId).stream()
                    .findFirst()
                    .ifPresent(next -> next.setCover(true));
        }
        storage.delete(image.getFileKey());
    }

    /** The photo file for GET /api/images/{id}. Photos of removed crafts are not shown. */
    @Transactional(readOnly = true)
    public StoredImage load(Long imageId) {
        CraftImage image = imageRepository.findById(imageId)
                .filter(i -> i.getCraft().getStatus() == Craft.Status.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Photo not found."));
        return new StoredImage(storage.read(image.getFileKey()), image.getContentType());
    }

    /** JPEG, PNG and WebP files start with known bytes ("magic numbers"). Anything else: null. */
    public static String detectType(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return "image/png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        return null;
    }

    private static String extension(String type) {
        return switch (type) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
