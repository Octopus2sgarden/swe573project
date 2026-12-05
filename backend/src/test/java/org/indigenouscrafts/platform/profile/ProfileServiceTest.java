package org.indigenouscrafts.platform.profile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftRepository;
import org.indigenouscrafts.platform.craft.CraftService;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private CraftRepository craftRepository;
    @Mock private CraftService craftService;
    @Mock private org.indigenouscrafts.platform.storage.FileStorage storage;
    @InjectMocks private ProfileService profileService;

    @Test
    void get_showsPublicFieldsAndCraftCount() {
        AppUser seda = user();
        seda.setBio("I document paper arts.");
        when(userRepository.findByUsernameIgnoreCase("Seda")).thenReturn(Optional.of(seda));
        when(craftRepository.countByCreatedByIdAndStatus(42L, Craft.Status.PUBLISHED)).thenReturn(3L);

        ProfileResponse p = profileService.get("Seda");

        assertEquals("seda", p.username());
        assertEquals("I document paper arts.", p.bio());
        assertEquals(3, p.craftCount());
    }

    @Test
    void get_unknownUser_isNotFound() {
        when(userRepository.findByUsernameIgnoreCase("nobody")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> profileService.get("nobody"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void update_trimsText_andClearsEmptyFields() {
        AppUser seda = user();
        seda.setBio("old bio");
        when(userRepository.findById(42L)).thenReturn(Optional.of(seda));

        ProfileResponse p = profileService.update(42L, new UpdateProfileRequest("  Seda G. ", "", " Istanbul "));

        assertEquals("Seda G.", p.displayName());
        assertNull(p.bio());
        assertEquals("Istanbul", p.location());
    }

    // ---- profile photo (#63) ----

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};

    @Test
    void uploadAvatar_savesTheFile_replacesTheOldOne_andGivesANewUrl() {
        AppUser seda = user();
        seda.setProfilePictureKey("avatars/42/old.jpg");
        when(userRepository.findById(42L)).thenReturn(Optional.of(seda));

        ProfileResponse r = profileService.uploadAvatar(42L, new MockMultipartFile("file", "me.png", "image/png", PNG));

        String key = seda.getProfilePictureKey();
        assertTrue(key.startsWith("avatars/42/") && key.endsWith(".png"));
        verify(storage).save(key, PNG);
        verify(storage).delete("avatars/42/old.jpg");
        assertTrue(r.avatarUrl().startsWith("/api/users/seda/avatar?v="));
    }

    @Test
    void uploadAvatar_notAnImage_isRejected_beforeSaving() {
        MockMultipartFile fake = new MockMultipartFile("file", "virus.png", "image/png", "MZ not a png".getBytes());

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> profileService.uploadAvatar(42L, fake)).getStatusCode());
        verify(storage, never()).save(any(), any());
    }

    @Test
    void removeAvatar_deletesTheFile_andClearsTheUrl() {
        AppUser seda = user();
        seda.setProfilePictureKey("avatars/42/abc.webp");
        when(userRepository.findById(42L)).thenReturn(Optional.of(seda));

        ProfileResponse r = profileService.removeAvatar(42L);

        verify(storage).delete("avatars/42/abc.webp");
        assertNull(r.avatarUrl());
        assertNull(seda.getProfilePictureKey());
    }

    private static AppUser user() {
        AppUser u = AppUser.local("seda", "seda@example.com", "hash");
        ReflectionTestUtils.setField(u, "id", 42L);
        return u;
    }
}
