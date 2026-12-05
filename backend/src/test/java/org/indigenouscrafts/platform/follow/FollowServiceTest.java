package org.indigenouscrafts.platform.follow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.indigenouscrafts.platform.craft.Craft;
import org.indigenouscrafts.platform.craft.CraftRepository;
import org.indigenouscrafts.platform.craft.CraftService;
import org.indigenouscrafts.platform.notification.Notification;
import org.indigenouscrafts.platform.notification.NotificationService;
import org.indigenouscrafts.platform.user.AppUser;
import org.indigenouscrafts.platform.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class FollowServiceTest {

    @Mock private UserFollowRepository followRepository;
    @Mock private UserRepository userRepository;
    @Mock private CraftRepository craftRepository;
    @Mock private CraftService craftService;
    @Mock private NotificationService notificationService;
    @InjectMocks private FollowService followService;

    private final AppUser seda = user(42L, "seda");
    private final AppUser mert = user(44L, "mert");
    private final AppUser ayse = user(43L, "ayse");

    @Test
    void follow_twice_savesOnce() {
        when(userRepository.findByUsernameIgnoreCase("mert")).thenReturn(Optional.of(mert));
        when(followRepository.existsById(new UserFollow.Key(42L, 44L))).thenReturn(false, true, true, true);
        when(followRepository.countFollowers(44L)).thenReturn(1L);

        followService.follow("mert", 42L);
        FollowService.Status status = followService.follow("mert", 42L);

        verify(followRepository, times(1)).save(any(UserFollow.class));
        assertTrue(status.followedByMe());
        assertEquals(1L, status.followers());
    }

    @Test
    void follow_yourself_isRejected() {
        when(userRepository.findByUsernameIgnoreCase("seda")).thenReturn(Optional.of(seda));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> followService.follow("seda", 42L)).getStatusCode());
        verify(followRepository, never()).save(any());
    }

    @Test
    void newCraft_notifiesEveryFollower_withALinkToTheCraft() {
        Craft kilim = new Craft(mert, "Kilim", "Flat-woven rug.");
        ReflectionTestUtils.setField(kilim, "id", 9L);
        when(craftRepository.findById(9L)).thenReturn(Optional.of(kilim));
        when(followRepository.findFollowerIds(44L)).thenReturn(List.of(42L, 43L));
        when(userRepository.getReferenceById(42L)).thenReturn(seda);
        when(userRepository.getReferenceById(43L)).thenReturn(ayse);

        followService.tellFollowersAboutNewCraft(9L);

        String message = "mert added a new craft: \"Kilim\".";
        verify(notificationService).send(seda, Notification.Type.NEW_CRAFT, message, 9L);
        verify(notificationService).send(ayse, Notification.Type.NEW_CRAFT, message, 9L);
    }

    private static AppUser user(Long id, String name) {
        AppUser u = AppUser.local(name, name + "@example.com", "hash");
        ReflectionTestUtils.setField(u, "id", id);
        return u;
    }
}
