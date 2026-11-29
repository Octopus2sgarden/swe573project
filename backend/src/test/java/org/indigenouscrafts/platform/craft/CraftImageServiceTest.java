package org.indigenouscrafts.platform.craft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.indigenouscrafts.platform.craft.dto.ImageResponse;
import org.indigenouscrafts.platform.storage.FileStorage;
import org.indigenouscrafts.platform.user.AppUser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class CraftImageServiceTest {

    // The first bytes of real image files ("magic numbers").
    private static final byte[] JPEG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10 };
    private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0 };

    @Mock private CraftRepository craftRepository;
    @Mock private CraftImageRepository imageRepository;
    @Mock private FileStorage storage;

    @InjectMocks
    private CraftImageService imageService;

    @Test
    void upload_firstPhoto_isStoredAndBecomesCover() {
        Craft ebru = craftOwnedBy(42L);
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(ebru));
        when(imageRepository.countByCraftId(7L)).thenReturn(0L);
        when(imageRepository.save(any(CraftImage.class))).thenAnswer(call -> {
            CraftImage image = call.getArgument(0);
            ReflectionTestUtils.setField(image, "id", 100L);
            return image;
        });

        MockMultipartFile file = new MockMultipartFile("file", "plate.jpg", "image/jpeg", JPEG);
        ImageResponse response = imageService.upload(7L, file, " A marbled sheet ", null, 42L);

        assertEquals("/api/images/100", response.url());
        assertTrue(response.cover());
        assertEquals("A marbled sheet", response.caption());
        // The file is saved under a random name in the craft's folder, with the right extension.
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(storage).save(key.capture(), eq(JPEG));
        assertTrue(key.getValue().startsWith("crafts/7/") && key.getValue().endsWith(".jpg"));
    }

    @Test
    void upload_byAnotherUser_isForbidden() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(craftOwnedBy(42L)));

        MockMultipartFile file = new MockMultipartFile("file", "plate.jpg", "image/jpeg", JPEG);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> imageService.upload(7L, file, null, null, 99L));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(storage, never()).save(anyString(), any());
    }

    @Test
    void upload_fileThatIsNotAnImage_isRejected_evenWithAnImageName() {
        when(craftRepository.findByIdAndStatus(7L, Craft.Status.PUBLISHED)).thenReturn(Optional.of(craftOwnedBy(42L)));

        // Named .jpg and sent as image/jpeg, but the content is text.
        MockMultipartFile file = new MockMultipartFile("file", "plate.jpg", "image/jpeg", "hello".getBytes());
        InvalidCraftException ex = assertThrows(InvalidCraftException.class,
                () -> imageService.upload(7L, file, null, null, 42L));

        assertEquals("file", ex.getField());
        verify(storage, never()).save(anyString(), any());
    }

    @Test
    void detectType_knowsJpegPngWebp() {
        assertEquals("image/jpeg", CraftImageService.detectType(JPEG));
        assertEquals("image/png", CraftImageService.detectType(PNG));
        assertEquals("image/webp", CraftImageService.detectType("RIFF1234WEBPVP8 ".getBytes()));
        assertNull(CraftImageService.detectType("GIF89a".getBytes()));
    }

    // ---- delete (#34) ----

    @Test
    void delete_cover_nextPhotoBecomesCover_andFileIsDeleted() {
        Craft ebru = craftOwnedBy(42L);
        ReflectionTestUtils.setField(ebru, "id", 7L);
        CraftImage cover = new CraftImage(ebru, 42L, "crafts/7/a.jpg", "image/jpeg", 10, null, null, true, 1);
        CraftImage second = new CraftImage(ebru, 42L, "crafts/7/b.jpg", "image/jpeg", 10, null, null, false, 2);
        when(imageRepository.findById(100L)).thenReturn(Optional.of(cover));
        when(imageRepository.findByCraftIdOrderBySortOrderAscIdAsc(7L)).thenReturn(List.of(second));

        imageService.delete(100L, 42L);

        verify(imageRepository).delete(cover);
        assertTrue(second.isCover());
        verify(storage).delete("crafts/7/a.jpg");
    }

    @Test
    void delete_byAnotherUser_isForbidden() {
        Craft ebru = craftOwnedBy(42L);
        CraftImage image = new CraftImage(ebru, 42L, "crafts/7/a.jpg", "image/jpeg", 10, null, null, true, 1);
        when(imageRepository.findById(100L)).thenReturn(Optional.of(image));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> imageService.delete(100L, 99L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(imageRepository, never()).delete(any());
        assertTrue(image.isCover());                               // nothing changed
    }

    private static Craft craftOwnedBy(Long userId) {
        AppUser owner = AppUser.local("seda", "seda@example.com", "hash");
        ReflectionTestUtils.setField(owner, "id", userId);
        return new Craft(owner, "Ebru", "Marbled paper.");
    }
}
